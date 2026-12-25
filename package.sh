#!/usr/bin/env bash
# Builds the core jars and packages the mib2-patcher folder as a zip that goes on the SD card as is:
# mib2-patcher/ and mod/command.sh (the M.I.B. hook for installing without SSH).
# Needs a JDK 8 (see build.sh), everything committed, and each train's lsd.jxe in build/fw/<train>/ to check its jar.
# --unchecked packages without the lsd.jxe files, for test builds only.
#
# Usage: ./package.sh [--unchecked] [name], e.g. ./package.sh MIB2-Patcher-v1.2.1
# Writes build/sdcard (the card layout) and build/<name>.zip, by default MIB2-Patcher-v<patcher version>
set -euo pipefail

cd "$(dirname "$0")"

REQUIRE_JXE=1
if [ "${1:-}" = --unchecked ]; then
    REQUIRE_JXE=0
    shift
fi
export REQUIRE_JXE

# The jars are built from the working tree and the rest comes from HEAD, so they have to be the same
if [ -n "$(git status --porcelain -- source/MIB2PATCHER/core mib2-patcher)" ]; then
    echo "error: commit or remove the changes in source/MIB2PATCHER/core and mib2-patcher first" >&2
    exit 1
fi

VERSION=$(git show HEAD:mib2-patcher/patcher.sh | sed -n 's/^VERSION="\(.*\)"$/\1/p' | head -n 1)
[ -n "$VERSION" ] || { echo "error: no VERSION in mib2-patcher/patcher.sh" >&2; exit 1; }
NAME="${1:-MIB2-Patcher-v$VERSION}"
STAGE="build/sdcard"
ZIP="build/$NAME.zip"

rm -rf "$STAGE" "$ZIP"
bash build.sh
mkdir -p "$STAGE/mod"
# git archive applies .gitattributes, so the scripts keep their LF line endings
git archive --format=tar HEAD mib2-patcher | tar -x -C "$STAGE"
git show HEAD:mib2-patcher/command.sh > "$STAGE/mod/command.sh"
for train in "$STAGE"/mib2-patcher/trains/*/; do
    cp "${train#$STAGE/}"MIB2PATCHER.jar* "$train"
done

# The installer refuses a jar that doesn't match its .sha1, and a train without its lsd.jxe.id.
# The .commit lets update tell two builds of the same version apart
for train in "$STAGE"/mib2-patcher/trains/*/; do
    for f in MIB2PATCHER.jar MIB2PATCHER.jar.sha1 MIB2PATCHER.jar.commit lsd.jxe.id; do
        [ -f "$train$f" ] || { echo "error: ${train#$STAGE/}$f is missing" >&2; exit 1; }
    done
done
for sha in "$STAGE"/mib2-patcher/trains/*/*.jar.sha1; do
    jar="${sha%.sha1}"
    if [ "$(sha1sum "$jar" | cut -d ' ' -f 1)" != "$(cat "$sha")" ]; then
        echo "error: ${jar#$STAGE/} does not match its .sha1, rebuild it with build.sh" >&2
        exit 1
    fi
done

# The MMI's sh can't run scripts with CRLF line endings
if grep -rlI $'\r' "$STAGE"; then
    echo "error: the files above have CRLF line endings" >&2
    exit 1
fi

PYTHON="$(command -v python3 || command -v python)"
"$PYTHON" - "$STAGE" "$ZIP" <<'EOF'
import os
import sys
import zipfile

stage, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for root, dirs, files in os.walk(stage):
        dirs.sort()
        for name in sorted(files):
            path = os.path.join(root, name)
            z.write(path, os.path.relpath(path, stage).replace(os.sep, "/"))
EOF

echo "packaged $ZIP (MIB2-Patcher $VERSION, $(git rev-parse --short HEAD))"
