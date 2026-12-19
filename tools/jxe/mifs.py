#!/usr/bin/env python3
"""Get lsd.jxe and other files out of a MIB2 firmware update package.

The MMX boot image of an update, MMX2/mifs-stage2/<variant>/default/mifs-stage2.img,
is an LZOZ container: a header with the block size and a table of compressed block
sizes, the image version at 0x400, and from 0x800 on the blocks, each LZO1Z-compressed
and starting on a 512 byte boundary. The blocks share one LZO window. Inside is a QNX
image filesystem (imagefs) with lsd.jxe at ifs/lsd.jxe.

Usage:
  mifs.py list <image>
  mifs.py extract <image> <path in the image> <output file>
  mifs.py unpack <image> <output file>

<image> is a mifs-stage2.img or a file that unpack wrote. Standard library only.
See docs/TOOLS.md.
"""

import argparse
import struct
import sys

MAGIC = b"LZOZ"
BLOCKS_START = 0x800
# LZO1Z, unlike LZO1X, puts M2 matches up to 0x700 back
M2_MAX_OFFSET = 0x700


def lzo1z_decompress(src, out):
    """Appends the LZO1Z decompression of src to the bytearray out.

    Follows lzo1x_d.ch with LZO1Z defined. Matches may reach back into what earlier
    blocks appended to out.
    """
    last = 0

    def copy(off, n):
        m = len(out) - off
        if off <= 0 or m < 0:
            raise ValueError("bad match offset %d" % off)
        if off >= n:
            out.extend(out[m:m + n])
        else:
            for i in range(n):
                out.append(out[m + i])

    def extend(ip, t, add):
        start = ip
        while src[ip] == 0:
            ip += 1
        return ip + 1, t + (ip - start) * 255 + add + src[ip]

    ip = 0
    t = src[0]
    if t > 17:
        t -= 17
        ip = 1
        out.extend(src[ip:ip + t])
        ip += t
        if t < 4:
            t = src[ip]
            ip += 1
            mode = "match"
        else:
            mode = "first_lit"
    else:
        mode = "loop"
    while True:
        if mode == "loop":
            t = src[ip]
            ip += 1
            if t >= 16:
                mode = "match"
                continue
            if t == 0:
                ip, t = extend(ip, t, 15)
            t += 3
            out.extend(src[ip:ip + t])
            ip += t
            mode = "first_lit"
            continue
        if mode == "first_lit":
            t = src[ip]
            ip += 1
            if t >= 16:
                mode = "match"
                continue
            off = (1 + M2_MAX_OFFSET) + (t << 6) + (src[ip] >> 2)
            ip += 1
            last = off
            copy(off, 3)
        else:
            if t >= 64:
                off = t & 0x1F
                if off >= 0x1C:
                    off = last
                else:
                    off = 1 + (off << 6) + (src[ip] >> 2)
                    ip += 1
                    last = off
                copy(off, (t >> 5) + 1)
            elif t >= 32:
                t &= 31
                if t == 0:
                    ip, t = extend(ip, t, 31)
                off = 1 + (src[ip] << 6) + (src[ip + 1] >> 2)
                ip += 2
                last = off
                copy(off, t + 2)
            elif t >= 16:
                hi = (t & 8) << 11
                t &= 7
                if t == 0:
                    ip, t = extend(ip, t, 7)
                off = hi + (src[ip] << 6) + (src[ip + 1] >> 2)
                ip += 2
                if off == 0:
                    return ip
                off += 0x4000
                last = off
                copy(off, t + 2)
            else:
                off = 1 + (t << 6) + (src[ip] >> 2)
                ip += 1
                last = off
                copy(off, 2)
        # The low bits of the last byte read are the literals that follow the match
        t = src[ip - 1] & 3
        if t == 0:
            mode = "loop"
            continue
        out.extend(src[ip:ip + t])
        ip += t
        t = src[ip]
        ip += 1
        mode = "match"


def unpack(data):
    """The image inside an LZOZ container."""
    block = struct.unpack_from("<I", data, 4)[0]
    sizes = []
    pos = 8
    while True:
        size = struct.unpack_from("<I", data, pos)[0]
        if size == 0:
            break
        sizes.append(size)
        pos += 4
    out = bytearray()
    offset = BLOCKS_START
    for i, size in enumerate(sizes):
        chunk = data[offset:offset + size]
        # A block that didn't get smaller is stored as is
        if size == block:
            out.extend(chunk)
        else:
            lzo1z_decompress(chunk, out)
        offset = (offset + size + 0x1FF) & ~0x1FF
        if sys.stderr.isatty():
            print("\runpacking block %d of %d" % (i + 1, len(sizes)), end="", file=sys.stderr)
    if sys.stderr.isatty():
        print(file=sys.stderr)
    return bytes(out)


def load(path):
    """The imagefs of a mifs-stage2.img, or of a file unpack wrote."""
    with open(path, "rb") as f:
        data = f.read()
    return unpack(data) if data[:4] == MAGIC else data


def entries(img):
    """(name, kind, offset, size) for each entry of the imagefs."""
    hdr = img.find(b"imagefs")
    if hdr < 0:
        raise SystemExit("no QNX imagefs found")
    pos = hdr + struct.unpack_from("<I", img, hdr + 16)[0]
    while True:
        size, _ext, _ino, mode = struct.unpack_from("<HHII", img, pos)
        if size == 0:
            break
        body = pos + 24
        kind = mode & 0xF000
        if kind == 0x8000:
            off, fsize = struct.unpack_from("<II", img, body)
            name = img[body + 8:pos + size].split(b"\0")[0].decode("latin-1")
            yield name, "file", hdr + off, fsize
        elif kind == 0x4000:
            name = img[body:pos + size].split(b"\0")[0].decode("latin-1")
            yield name, "dir", 0, 0
        elif kind == 0xA000:
            # The target follows the name, sym_offset bytes into the path
            soff, ssize = struct.unpack_from("<HH", img, body)
            path = body + 4
            name = img[path:pos + size].split(b"\0")[0].decode("latin-1")
            target = img[path + soff:path + soff + ssize].split(b"\0")[0].decode("latin-1")
            yield name + " -> " + target, "link", 0, 0
        else:
            yield "?", "mode %o" % mode, 0, 0
        pos += size


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="cmd")
    sub.required = True
    p = sub.add_parser("list", help="list the files in the image")
    p.add_argument("image")
    p = sub.add_parser("extract", help="copy one file out of the image")
    p.add_argument("image")
    p.add_argument("name", help="path in the image, e.g. ifs/lsd.jxe")
    p.add_argument("output")
    p = sub.add_parser("unpack", help="write the whole imagefs, to list or extract from faster later")
    p.add_argument("image")
    p.add_argument("output")
    args = parser.parse_args()

    img = load(args.image)
    if args.cmd == "unpack":
        with open(args.output, "wb") as f:
            f.write(img)
        print("wrote %s, %d bytes" % (args.output, len(img)))
    elif args.cmd == "list":
        for name, kind, _off, size in entries(img):
            print("%-4s %10d %s" % (kind, size, name))
    else:
        for name, kind, off, size in entries(img):
            if name == args.name and kind == "file":
                with open(args.output, "wb") as f:
                    f.write(img[off:off + size])
                print("extracted %s, %d bytes" % (name, size))
                return
        raise SystemExit("not found: " + args.name)


if __name__ == "__main__":
    main()
