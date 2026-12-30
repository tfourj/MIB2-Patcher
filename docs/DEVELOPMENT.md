# Development

How MIB2-Patcher is installed over SSH, built, packaged and extended. For installing it with M.I.B. and using it, see the [main README](../README.md).

## Installing over SSH

### Setting up SSH

No cable is needed if the car has a Wi-Fi hotspot (the A6 C7 these were built on does).

1. Turn on the car's Wi-Fi hotspot in the MMI settings and connect your laptop to it.
2. Turn on SSH with M.I.B. (its `sshd` mod). The [M.I.B. guide on MIB Vault](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) has the menu entry and the login details.
3. Connect with `ssh root@10.173.189.1` (the MMI's hotspot address on the MU1425 unit).
   If the laptop refuses the MMI's old key type, add `-o HostKeyAlgorithms=+ssh-rsa`.

Without a hotspot, a USB-to-Ethernet adapter in the car's USB port works too. Check the [M.I.B. guide](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) for supported adapters.

### Installing

1. Copy the `mib2-patcher` folder to the root of an SD card and put it in SD1. `mod/command.sh` isn't needed.
2. Run `on -f rcc /net/mmx/fs/sda0/mib2-patcher/patcher.sh update`. It ends with `done, reboot the MMI to activate`.
3. Reboot the MMI.

`update` copies MIB2-Patcher to `/mnt/app/eso/mib2-patcher` on the unit and installs it from there.
To uninstall: `on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh uninstall`. The other commands are below.

### Copying the firmware files

To add a firmware, copy its `lsd.jxe` and `lsd.sh` to the SD card in SD1:

```sh
mount -uw /net/mmx/fs/sda0
cp /net/mmx/ifs/lsd.jxe /net/mmx/mnt/app/eso/hmi/lsd/lsd.sh /net/mmx/fs/sda0/
```

## patcher.sh

```sh
on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh <command>
```

| Command | Does |
|---|---|
| `update` | Copy MIB2-Patcher from the card to the unit if the card has a newer version, then `install` |
| `update-force` | The same, also when the card has the same or an older version |
| `install` | Remove the v1 patches and take over their settings, copy the jar to `/eso/hmi/lsd/jars` and add the `#MIB2PATCHER` block to `lsd.sh` |
| `uninstall` | Remove the jar, the `lsd.sh` block, the settings and the copy on the unit |
| `status` | Show the version, the firmware, the jar and what the `lsd.sh` block did at the last start |
| `logs` | Copy the logs to `mib2-patcher/logs` on the SD card |
| `train` | Show the train the patcher picked |

Several commands can follow each other, e.g. `patcher.sh update status`. `-force` before the command installs even if the firmware or the jar checksum can't be checked,
and uses the only train folder when the firmware matches none.

The first `update` picks the train by comparing the firmware id with `lsd.jxe.id` in each train folder.
The id is the sha1 of the first 64 bytes of `/ifs/lsd.jxe`. They hold the CRC-32 and size of its classes, so the check is instant.
The unit copy remembers it. `patcher.sh` on the card only runs `update` itself and passes every other command on to the copy on the unit.
The menu's **Update / Uninstall** screen runs the same commands.

`install` finds the v1 patches by their `#<PATCH>` lines in `lsd.sh`. It turns on their modules and copies their settings into `settings.conf`,
but never over a value the menu has set. It then removes their lines, jars, boot guard flags, settings files, GEM screens, `lsd.sh` backups and logs.
The first install backs up `lsd.sh` to `/mnt/persist/mib2-patcher/backup/lsd.sh`.

`tools/test-patcher.sh` runs `update`, the v1 import, `uninstall` and the refusals against a fake unit on the computer. Pass a shell to try it with, e.g. `/bin/ksh`.

## Repository layout

| Path | Contents |
|---|---|
| `mib2-patcher/` | The folder that goes on the SD card: `patcher.sh`, the `command.sh` hook and `install.conf` ([install options](INSTALL-OPTIONS.md)). `update` copies it to the unit, without `install.conf` |
| `mib2-patcher/trains/<train>/` | `lsd.jxe.id` of the train. `build.sh` puts the core jar `MIB2PATCHER.jar` here with its `.sha1` and the `.commit` it was built from, which are not in git |
| `docs/<patch>/` | README and firmware findings of each v1 patch |
| `docs/DEVELOPMENT.md` | This guide |
| `docs/MIGRATION.md` | Moving from 1.4.0 to 2.0.0 |
| `docs/INSTALL-OPTIONS.md` | Picking modules and hiding the menu with `install.conf` |
| `docs/images/` | The icon and screenshots of the MMI menu for the README |
| `docs/CARPLAY2KOMBI/` | Findings on showing CarPlay in the cluster (experimental, not one of the patches) |
| `source/MIB2PATCHER/core/` | MIB2-Patcher v2 core jar (MIB2PATCHER), shared by every train: menu, settings, module registry, kill switch, the Button Remapper, Touchpad Cursor, Keep MMI Navigation and Cluster Song Title modules, the CarPlay hook, and a development installer |
| `source/MIB2PATCHER/core/trains/<train>/src/` | The firmware classes of the core that differ between trains, and fixes only that train needs (K3341: sound settings during CarPlay) |
| `source/MIB2PATCHER/diag/` | Experimental v2 menu diagnostic jar (MENUDIAG) and its installer, installed by hand (see the v2 findings) |
| `docs/V2/` | Plan and findings for MIB2-Patcher v2 (settings menu, modules) |
| `tools/jxe/` | Python tools for reading the firmware, see [TOOLS.md](TOOLS.md) |
| `tools/test-patcher.sh` | Tests `patcher.sh` against a fake unit |
| `build.sh` | Builds the core jar of each train and copies it to `mib2-patcher/trains/<train>` |
| `package.sh` | Builds the core jars and packages the SD card zip |
| `.github/workflows/build.yml` | Builds the SD card zip on every push and pull request |

The v1 patches, the CARPLAY2KOMBI hook and TOUCHDIAG are on the [`v1` branch](https://github.com/tfourj/MIB2-Patcher/tree/v1), as released in 1.4.0.

## Build from source

Needs a JDK 8, because newer JDKs can't produce the old class format the MMI's J9 VM uses.

```bash
JAVA_HOME="/path/to/jdk8" ./build.sh
```

This builds the core jar of every train and copies the jar, its `.sha1` and its `.commit` to `mib2-patcher/trains/<train>/`.
`./build.sh <train>` builds one train.
Each jar has the shared core in `source/MIB2PATCHER/core/src/` and the train's own classes in `core/trains/<train>/src/`.
The classes in `stubs/` only stand in for firmware types at compile time and are not included in the jar.
Put a train's `lsd.jxe` in `build/fw/<train>/lsd.jxe` to also check its jar against the firmware (see [TOOLS.md](TOOLS.md#checkrefspy)).
The build only uses an `lsd.jxe` with the train's firmware id.

## Packaging and releases

```bash
./package.sh
```

This builds the core jars and packages them with the `mib2-patcher` folder and `mod/command.sh` as `build/MIB2-Patcher-v<version>.zip`, ready to unzip to the root of the SD card.
It needs the JDK 8 from above, the core and `mib2-patcher` committed, and every train's `lsd.jxe` in `build/fw/<train>/`.
`./package.sh --unchecked` packages a test build without the `lsd.jxe` files.
It checks that every train folder has its jar, `.sha1`, `.commit` and `lsd.jxe.id`, the jar against its `.sha1`, and that no script has CRLF line endings.

GitHub Actions runs it with `--unchecked` on every push, on pull requests from forks and from **Run workflow**, and uploads the card layout as an artifact named `MIB2-Patcher-v<version>-<commit>`.

Releases are published by hand from a computer with the `lsd.jxe` files, so the jars are checked. Set the version in `VERSION` in `patcher.sh`, commit it and push.
Package and publish the zip under a matching tag:

```bash
./package.sh MIB2-Patcher-v2.0.0
gh release create v2.0.0 build/MIB2-Patcher-v2.0.0.zip --target <branch> --title "MIB2-Patcher v2.0.0" --generate-notes
```

The core's `build.sh` takes the version from `patcher.sh` and the short commit id from git, and the menu's Debug screen shows both,
e.g. `Version: 2.0.0-beta3 (554b6ee)`. The commit ends in `-dirty` when the build had uncommitted changes, so build after committing the source.

For a beta, use a version like `2.0.0-beta1` and add `--prerelease`. The menu and the installer count it older than `2.0.0` and newer than `2.0.0-alpha<n>`; `rc<n>` comes after the betas.

## Adding a train

1. Make a folder `mib2-patcher/trains/<train>` with the train name M.I.B. shows, e.g. `MHI2_ER_AU57x_K3663_1`.
2. Put the firmware id of that firmware's `lsd.jxe` in `lsd.jxe.id` in it: `head -c 64 lsd.jxe | sha1sum`. [`compat.py`](TOOLS.md#compatpy) prints it too.
3. Put its `lsd.jxe` in `build/fw/<train>/lsd.jxe` and make `core/trains/<train>/src/` with the classes in `core/trains/*/src/` rebuilt from its firmware.
4. Build it with `./build.sh <train>`, which also checks the jar against the firmware with [`checkrefs.py`](TOOLS.md#checkrefspy).
