# Development

How MIB2-Patcher is built, packaged and extended. For installing and using it, see the [main README](../README.md).

## patcher.sh

```sh
on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh <command>
```

| Command | Does |
|---|---|
| `update` | Copy MIB2-Patcher from the card to the unit if the card has a newer patcher or patch and nothing older, add the GEM screens and reinstall the installed patches |
| `update-force` | The same, also when nothing on the card is newer or something is older |
| `train` | Show the train the patcher picked |
| `status` | Show the train and the status of every patch |
| `install` | Install every patch on the unit (the ones `config.txt` turns on) |
| `uninstall` | Uninstall every patch and remove MIB2-Patcher from the unit |
| `gem-on`, `gem-off` | Add or remove the MIB2_Patcher screen and the screens of every patch |
| `logs` | Copy the logs to `mib2-patcher/logs` on the SD card |
| `<PATCH> <command>` | Run one patch's installer, e.g. `patcher.sh JOKERBTN set info next` |

Several commands can follow each other, e.g. `patcher.sh update install`. `-force` before the command passes `-force` to the patch installers,
and uses the only train folder when the firmware matches none.

The first `update` picks the train by comparing the firmware id with `lsd.jxe.id` in each train folder.
The id is the sha1 of the first 64 bytes of `/ifs/lsd.jxe`. They hold the CRC-32 and size of its classes, so the check is instant.
The unit copy remembers it. `patcher.sh` on the card only runs `update` itself and passes every other command on to the copy on the unit.

## Repository layout

| Path | Contents |
|---|---|
| `mib2-patcher/` | The folder that goes on the SD card: `patcher.sh`, the `command.sh` hook and the MIB2_Patcher GEM screen. `update` copies it to the unit |
| `mib2-patcher/config.txt` | Picks the patches `update` copies to the unit |
| `mib2-patcher/patches/<train>/` | `lsd.jxe.id` of the train, and one folder per patch with its jar, installer and GEM screens |
| `source/<train>/<patch>/` | Java source of the patch (`src/`) and compile-only firmware stubs (`stubs/`) |
| `docs/<patch>/` | README and firmware findings of each patch |
| `docs/DEVELOPMENT.md` | This guide |
| `docs/CARPLAY2KOMBI/` | Findings on showing CarPlay in the cluster (experimental, not one of the patches) |
| `source/<train>/CARPLAY2KOMBI/native/` | Experimental C hook that streams CarPlay to the cluster, installed by hand (see its findings) |
| `source/<train>/TOUCHCURSOR/diag/` | Experimental touchpad diagnostic jar (TOUCHDIAG) and its installer, installed by hand (see the TOUCHCURSOR findings) |
| `source/<train>/MIB2PATCHER/core/` | MIB2-Patcher v2 core jar (MIB2PATCHER): menu, settings, module registry, kill switch, the Button Remapper, Touchpad Cursor, Keep MMI Navigation and Readiness Sound modules, the CarPlay proxy, and a development installer |
| `source/<train>/MIB2PATCHER/diag/` | Experimental v2 menu diagnostic jar (MENUDIAG) and its installer, installed by hand (see the v2 findings) |
| `docs/V2/` | Plan and findings for MIB2-Patcher v2 (settings menu, modules) |
| `tools/jxe/` | Python tools for reading the firmware, see [TOOLS.md](TOOLS.md) |
| `build.sh` | Builds a patch jar |
| `package.sh` | Packages the SD card zip |
| `.github/workflows/build.yml` | Builds the SD card zip on every push and publishes it on `v*` tags |

## Build from source

Needs a JDK 8, because newer JDKs can't produce the old class format the MMI's J9 VM uses.

```bash
JAVA_HOME="/path/to/jdk8" ./build.sh MHI2_ER_AU57x_K3663_1 TEL2ACP
```

This rebuilds `mib2-patcher/patches/<train>/<patch>/<patch>.jar` and its `.sha1` from `source/<train>/<patch>/`.
The classes in `stubs/` only stand in for firmware types at compile time and are not included in the jar.
Set `JXE` to your `lsd.jxe` to also check the jar against the firmware (see [TOOLS.md](TOOLS.md#checkrefspy)).

## Packaging and releases

```bash
./package.sh
```

This packages the committed `mib2-patcher` folder and `mod/command.sh` as `build/MIB2-Patcher-v<version>.zip`, ready to unzip to the root of the SD card.
It checks every jar against its `.sha1` and that no script has CRLF line endings.

GitHub Actions runs it on every push and from **Run workflow**, and uploads the card layout as an artifact named `MIB2-Patcher-v<version>-<commit>`.
To publish a release, bump `VERSION` in `patcher.sh` and push a matching tag:

```bash
git tag v1.2.1
git push origin v1.2.1
```

The workflow stops if the tag doesn't match `VERSION`.

## Adding a train

1. Make a folder `mib2-patcher/patches/<train>` with the train name M.I.B. shows, e.g. `MHI2_ER_AU57x_K3663_1`.
2. Put the firmware id of that firmware's `lsd.jxe` in `lsd.jxe.id` in it: `head -c 64 lsd.jxe | sha1sum`. [`compat.py`](TOOLS.md#compatpy) prints it too.
3. For each patch, check it against the firmware with [`checkrefs.py`](TOOLS.md#checkrefspy) (and [`compat.py`](TOOLS.md#compatpy) for TEL2ACP).
   Copy the patch folder, or put adapted source in `source/<train>/<patch>` and build it.
4. In the copied folder, set `SUPPORTED_JXE_ID` in the installer and change the train name in the paths in `esd/*.esd`.

## Adding a patch

A patch is a folder in `mib2-patcher/patches/<train>/` with one installer `.sh` file. The patcher calls it with
`install`, `uninstall`, `status`, `gem-on` and `gem-off`, and passes anything else on from `patcher.sh <PATCH> ...`.

- It sets `VERSION="..."` in its installer. Bump it with every change to the patch, so **Update from SD card** sees it.
- It marks its `lsd.sh` lines with `#<PATCH>`, which is how `update` sees that it is installed.
- It writes its log to `$PATCHER_LOGS/<PATCH>` and its backups to `$PATCHER_DATA/<PATCH>` when the patcher sets them,
  because its own folder on the unit is read-only.
- Its main GEM screen uses `MIB2_Patcher` as parent and is linked into `/eso/hmi/engdefs` as `z_0mib2patcher_<PATCH>.esd`,
  so it sorts after the MIB2_Patcher screen and before M.I.B.'s link to the SD card.
- Its GEM entries run `patcher.sh <PATCH> <command>` from `/net/mmx/mnt/app/eso/mib2-patcher`.
- Bump `VERSION` in `patcher.sh` only when the patcher itself changes.

Give it a `docs/<PATCH>/README.md` that covers only what is specific to the patch (what it does, its settings, how to test it, how it works),
and a `FINDINGS.md` with the firmware analysis. Install, uninstall, the boot guard and the logs are described once in the main README.
