# MIB2-Patcher

Patches for the Audi MHI2 MMI, packaged as one add-on for the M.I.B. (More Incredible Bash) SD card.
All patches live in one `mib2-patcher` folder on the card and show up under a single **MIB2_Patcher** entry in the GEM.
M.I.B. is only needed once: the first run copies MIB2-Patcher to the unit, and later versions are installed from any SD card with the GEM.
Patches are sorted by firmware train, and the patcher only offers the ones built for the unit's firmware.

| Patch | Does | Status | Docs |
|---|---|---|---|
| JOKERBTN | The steering wheel joker (star) button skips tracks in CarPlay, and the joker, INFO and voice buttons can be set to other functions | ✅ Tested | [README](docs/JOKERBTN/README.md) |
| TEL2ACP | The TEL key opens Apple CarPlay | ✅ Tested | [README](docs/TEL2ACP/README.md) |
| MENUSCREEN | A MENU tile that opens a screen with Open GEM, Open REM and Restart CarPlay | ✅ Tested | [README](docs/MENUSCREEN/README.md) |
| NAVIGNORE | The MMI navigation keeps running when a CarPlay route starts | ✅ Tested | [README](docs/NAVIGNORE/README.md) |
| TOUCHCURSOR | The MMI touchpad moves a cursor in CarPlay, and a tap touches where it is | ✅ Tested | [README](docs/TOUCHCURSOR/README.md) |
| READYSOUND | The vehicle readiness sound plays at ignition on and when the MMI starts, not only when CarPlay connects | 🧪 Not tested yet | [README](docs/READYSOUND/README.md) |

| Train | Unit | Patches |
|---|---|---|
| `MHI2_ER_AU57x_K3663_1` | MU1425, e.g. A6/A7 C7 | JOKERBTN, TEL2ACP, MENUSCREEN, NAVIGNORE, TOUCHCURSOR, READYSOUND |

> [!WARNING]
> The patches were built by reverse engineering one unit's firmware. If something is wrong, the MMI screen software may not start (black screen, no GEM).
> Each patch has a boot guard that turns it off by itself after two failed starts in a row. SSH is still the best way to undo things. Use at your own risk.

## Requirements

- Audi MHI2 with a firmware train from the table above. Each installer checks the firmware fingerprint and refuses to run on anything else.
- [M.I.B.](https://wiki.mibsolution.one/en/MHI2) on an SD card in the **SD1 slot** (`sda0`), with GEM enabled, for the first install.
- SSH access to the unit (recommended, see [Setting up SSH](#setting-up-ssh)).

## Install

1. Copy the `mib2-patcher` folder to the root of the M.I.B. SD card.
   To leave out patches you don't want, turn them off in `mib2-patcher/config.txt` (see [Choosing patches](#choosing-patches)).
2. Put the card in SD1 and copy MIB2-Patcher to the unit, using **one** of these:

   **Over SSH**

   ```sh
   on -f rcc /net/mmx/fs/sda0/mib2-patcher/patcher.sh update
   ```

   **Without SSH**: copy `mib2-patcher/command.sh` to `mod/command.sh` on the card.
   Then run it with GEM → M.I.B. → individual script, or run the M.I.B. installation again
   (software update from the SD card), which runs `mod/command.sh` at the end. Delete `mod/command.sh` afterwards.
   It runs `update` by default. To install patches or run other commands too, fill in `PATCHER_RUN` at the top of the file.

3. Reboot the MMI (GEM → M.I.B. → Reboot).
4. Open GEM → **MIB2_Patcher**. Install the patches you want from their screens, then reboot again.

`update` copies `patcher.sh`, the GEM screens and the patches of the unit's train to `/mnt/app/eso/mib2-patcher` on the unit.
The GEM screens run from there, so the SD card isn't needed any more.

## Updating

1. Copy the new `mib2-patcher` folder to the root of an SD card or USB stick. It doesn't need M.I.B. on it.
2. Put it in SD1, SD2 or the USB port and open GEM → MIB2_Patcher.
3. Run **Update from SD card**. It only updates when the card has a newer patcher or patch and nothing older, and shows the versions that differ.
   **Force update from SD card** installs the card's version anyway, for example to repair the copy on the unit.
4. Reboot the MMI.

An update keeps the patch settings. It reinstalls every patch that is installed, so new jars take effect, and uninstalls installed patches the new version no longer has or `config.txt` turns off.
Reinstalling also re-arms a patch that its boot guard turned off. The previous version stays in `/mnt/app/eso/mib2-patcher.old` until the next update.
**Status of all patches** says when the card has a newer patcher or patch.

## Choosing patches

`mib2-patcher/config.txt` on the card picks the patches `update` copies to the unit, with one `<PATCH>=on` or `<PATCH>=off` line each.
A patch that is off isn't copied, doesn't show in the GEM and isn't installed by **Install all patches**.
A patch the file doesn't list is off. Without the file every patch is copied.

For example, only JOKERBTN:

```text
JOKERBTN=on
MENUSCREEN=off
NAVIGNORE=off
READYSOUND=off
TEL2ACP=off
TOUCHCURSOR=off
```

After changing it, run **Update from SD card** and reboot. A changed `config.txt` counts as an update, and patches that are now off are uninstalled.

## Logs

When an SD card or USB stick with a `mib2-patcher` folder is in, the patcher and the patches log to `mib2-patcher/logs` on it.
Without one they log to `/mnt/persist/mib2-patcher` on the unit, because the unit's `/mnt/app` is read-only, and logs over 64 KB are moved to `<log>.old`.
The next run with the card in moves those logs to the card. The `lsd.sh` backups always stay on the unit.
**Copy logs to SD card** in the GEM also copies the backups to the card.

## The GEM screen

```text
MIB2_Patcher           Status, Update, Force update, Install all, Uninstall everything, Copy logs
├── JOKERBTN           Status, Install, Uninstall, Restore
│   ├── Joker_button   one entry per function
│   ├── INFO_button
│   └── Voice_button
├── MENUSCREEN         Status, Install, Uninstall, Restore, tile slot
├── READYSOUND         Status, Install, Uninstall, Restore
├── TEL2ACP            Status, TEL modes, Install, Uninstall, Restore
│   ├── Set_CarPlay_Custom
│   └── Set_CarPlay_Keys
└── TOUCHCURSOR        Status, Install, Uninstall, Restore
```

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

## Uninstall

Use **Uninstall everything** in the GEM, the Uninstall entry of one patch, or:

```sh
on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh uninstall
```

Uninstall everything also removes MIB2-Patcher from the unit. The logs and backups stay in `/mnt/persist/mib2-patcher` and on the card.
Reboot afterwards. Use `uninstall` rather than `restore` when more than one patch is installed:
`restore` puts back `lsd.sh` as it was before that patch's first install, which can also remove the other patches' blocks.

## Moving from the separate patch repos

The patches are the same as in the `MIB2-A6C7-JOKERBTN`, `MIB2-A6C7-TEL2ACP` and `MIB2-A6C7-MENUSCREEN` repos.
Installed patches keep working: the `lsd.sh` blocks, jars and settings on the unit don't change.

1. Copy `mib2-patcher` to the card and run `update` as above. It removes the old JOKERBTN, TEL2ACP and MENUSCREEN GEM screens.
2. Delete the `custom-patches` folder and the old `mod/command.sh` from the card.

## Setting up SSH

No cable is needed if the car has a Wi-Fi hotspot (the A6 C7 these were built on does). SSH works over it.

1. Turn on the car's Wi-Fi hotspot in the MMI settings and connect your laptop to it.
2. Turn on SSH with M.I.B. (its `sshd` mod). The [M.I.B. wiki](https://wiki.mibsolution.one/en/MHI2) has the menu entry and the login details.
3. Connect from the laptop. In the system dump from the MU1425 unit, the hotspot address of the MMI is `10.173.189.1`:

   ```sh
   ssh root@10.173.189.1
   ```

   If the laptop refuses the MMI's old key type, add `-o HostKeyAlgorithms=+ssh-rsa`.

If the car has no Wi-Fi hotspot, a USB-to-Ethernet adapter in the car's USB port works too. Check the M.I.B. wiki for supported adapters.

## Repository layout

| Path | Contents |
|---|---|
| `mib2-patcher/` | The folder that goes on the SD card: `patcher.sh`, the `command.sh` hook and the MIB2_Patcher GEM screen. `update` copies it to the unit |
| `mib2-patcher/config.txt` | Picks the patches `update` copies to the unit |
| `mib2-patcher/patches/<train>/` | `lsd.jxe.id` of the train, and one folder per patch with its jar, installer and GEM screens |
| `source/<train>/<patch>/` | Java source of the patch (`src/`) and compile-only firmware stubs (`stubs/`) |
| `docs/<patch>/` | README and firmware findings of each patch |
| `docs/CARPLAY2KOMBI/` | Findings on showing CarPlay in the cluster (experimental, not one of the patches) |
| `source/<train>/CARPLAY2KOMBI/native/` | Experimental C hook that streams CarPlay to the cluster, installed by hand (see its findings) |
| `source/<train>/TOUCHCURSOR/diag/` | Experimental touchpad diagnostic jar (TOUCHDIAG) and its installer, installed by hand (see the TOUCHCURSOR findings) |
| `tools/jxe/` | Python tools for reading the firmware, see [docs/TOOLS.md](docs/TOOLS.md) |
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
Set `JXE` to your `lsd.jxe` to also check the jar against the firmware (see [docs/TOOLS.md](docs/TOOLS.md#checkrefspy)).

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
2. Put the firmware id of that firmware's `lsd.jxe` in `lsd.jxe.id` in it: `head -c 64 lsd.jxe | sha1sum`. [`compat.py`](docs/TOOLS.md#compatpy) prints it too.
3. For each patch, check it against the firmware with [`checkrefs.py`](docs/TOOLS.md#checkrefspy) (and [`compat.py`](docs/TOOLS.md#compatpy) for TEL2ACP).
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

## Credits

- M.I.B. by MIBonk and MIB-Wiki, for the SD card toolkit and the `-Xbootclasspath/p:` approach.
- mrfixpl in [jilleb/mib2-toolbox#283](https://github.com/jilleb/mib2-toolbox/issues/283), for the first findings on Audi button mapping.

> [!NOTE]
> AI was used to explore the firmware and write the patches, installers and analysis tools.
> Treat the results like any other community patch.
