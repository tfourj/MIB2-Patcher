# MIB2-Patcher

Patches for the Audi MHI2 MMI, packaged as one add-on for the M.I.B. (More Incredible Bash) SD card.
All patches show up under a single **MIB2_Patcher** entry in the GEM. M.I.B. is only needed for the first install; later versions install from any SD card or USB stick.

| Patch | Does | Status |
|---|---|---|
| [JOKERBTN](docs/JOKERBTN/README.md) | The steering wheel joker (star) button skips tracks in CarPlay, and the joker, INFO and voice buttons can be set to other functions | ✅ Tested |
| [TEL2ACP](docs/TEL2ACP/README.md) | The TEL key opens Apple CarPlay | ✅ Tested |
| [MENUSCREEN](docs/MENUSCREEN/README.md) | A MENU tile that opens a screen with Open GEM, Open REM and Restart CarPlay | ✅ Tested |
| [NAVIGNORE](docs/NAVIGNORE/README.md) | The MMI navigation keeps running when a CarPlay route starts | ✅ Tested |
| [TOUCHCURSOR](docs/TOUCHCURSOR/README.md) | The MMI touchpad moves a cursor in CarPlay, a tap touches where it is, and the knob can be reversed in CarPlay | ✅ Tested |
| [READYSOUND](docs/READYSOUND/README.md) | The vehicle readiness sound plays at ignition on and when the MMI starts, not only when CarPlay connects | 🧪 Not tested yet |

Supported firmware: **`MHI2_ER_AU57x_K3663_1`** (MU1425, e.g. A6/A7 C7). The patcher only offers patches built for the unit's firmware.

> [!WARNING]
> The patches were built by reverse engineering one unit's firmware and tested on one car. If something is wrong, the MMI screen software may not start (black screen, no GEM).
> Each patch has a [boot guard](#safeguards) that turns it off after two failed starts in a row. SSH is still the best way to undo things. Use at your own risk.

## Requirements

- Audi MHI2 with a supported firmware. Each installer checks the firmware fingerprint and refuses to run on anything else.
- [M.I.B.](https://wiki.mibsolution.one/en/MHI2) on an SD card in the **SD1 slot** (`sda0`), with GEM enabled, for the first install.
- SSH access to the unit (recommended, see [Setting up SSH](#setting-up-ssh)).

## Install

1. Copy the `mib2-patcher` folder to the root of the M.I.B. SD card.
   To leave out patches, turn them off in `mib2-patcher/config.txt` (see [Choosing patches](#choosing-patches)).
2. Put the card in SD1 and copy MIB2-Patcher to the unit, using **one** of these:
   - **Over SSH**: `on -f rcc /net/mmx/fs/sda0/mib2-patcher/patcher.sh update`
   - **Without SSH**: copy `mib2-patcher/command.sh` to `mod/command.sh` on the card and run it with GEM → M.I.B. → individual script,
     or run the M.I.B. installation again (software update from the SD card). Delete `mod/command.sh` afterwards.
3. Reboot the MMI (GEM → M.I.B. → Reboot).
4. Install the patches you want, then reboot again:
   - **GEM** → MIB2_Patcher → `<PATCH>` → Install
   - **Over SSH**: `on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh <PATCH> install`
   - **Without SSH**: add a line `<PATCH> install` after `update` in `PATCHER_RUN` at the top of `mod/command.sh`

`update` copies the patcher, the GEM screens and the patches to `/mnt/app/eso/mib2-patcher` on the unit, so the SD card isn't needed after that.
Each patch's README says what to try after the reboot.

## Updating

1. Copy the new `mib2-patcher` folder to the root of an SD card or USB stick. It doesn't need M.I.B. on it.
2. Put it in SD1, SD2 or the USB port and run GEM → MIB2_Patcher → **Update from SD card**.
   It only updates when the card has something newer and nothing older, and shows the versions that differ.
   **Force update from SD card** installs the card's version anyway, for example to repair the copy on the unit.
3. Reboot the MMI.

An update keeps the patch settings and reinstalls every installed patch, which also re-arms a patch its boot guard turned off.
The previous version stays in `/mnt/app/eso/mib2-patcher.old` until the next update.

## Choosing patches

`mib2-patcher/config.txt` has one `<PATCH>=on` or `<PATCH>=off` line per patch. A patch that is off, or not listed, isn't copied to the unit and doesn't show in the GEM.
Without the file every patch is copied. For example, only JOKERBTN:

```text
JOKERBTN=on
MENUSCREEN=off
NAVIGNORE=off
READYSOUND=off
TEL2ACP=off
TOUCHCURSOR=off
```

After changing it, run **Update from SD card** and reboot. Installed patches that are now off are uninstalled.

## Uninstall

- **One patch**: GEM → MIB2_Patcher → `<PATCH>` → Uninstall, or `patcher.sh <PATCH> uninstall` over SSH. Reboot afterwards.
- **Everything**: GEM → MIB2_Patcher → **Uninstall everything**, or `patcher.sh uninstall`. This also removes MIB2-Patcher from the unit. Reboot afterwards.
- **Restore original lsd.sh** in a patch's screen puts back `lsd.sh` as it was before that patch's first install, for when `uninstall` can't clean it.
  With more than one patch installed, use `uninstall`: `restore` can also remove the other patches.

## Safeguards

**Before changing anything**, each installer checks the firmware fingerprint, the jar's checksum, the `lsd.sh` layout,
that `/mnt/persist` is writable and that M.I.B. isn't busy. If a check fails, it stops and leaves the unit as it was.

**Boot guard.** Each patch adds its own marked block to `lsd.sh`, the script that starts the MMI screen software.
At every start the block leaves a flag in `/mnt/persist`. If the flag is still there at the next start, that start failed.
After two failed starts in a row the block starts the stock software without the patch. One failed start, like switching the car off right after it started, doesn't count.

- JOKERBTN and TEL2ACP clear the flag themselves once their class has loaded.
- The other patches can't report a good start, so the block clears the flag after a minute. A restart within that minute counts as failed.

**If the screen stays black after installing:**

1. Restart the MMI twice, or lock the car and let the MMI shut down twice. The start after two failed ones runs without the patch.
2. Run **Status**. It shows `DISABLED the patch after two failed starts in a row`.
3. Run **Uninstall** and keep the logs ([Copy logs to SD card](#logs)), they show what happened.

The boot guard only covers starting up. If the screen software crashes later, for example when a button is pressed, uninstall the patch from the GEM.
Running **Install** again re-arms a disabled patch.

**What an installer changes on the unit:**

| Where | What |
|---|---|
| `/mnt/app/eso/hmi/lsd/jars/<PATCH>.jar` | The patch |
| `/mnt/app/eso/hmi/lsd/lsd.sh` | A block marked `#<PATCH>` before the J9 start line that adds the jar to `-Xbootclasspath/p:`, so its classes load ahead of the firmware's own. All patches share one `-Xbootclasspath/p:` list |
| `/mnt/app/eso/hmi/lsd/lsd.sh.<patch>.bak`, `/mnt/persist/mib2-patcher/<PATCH>/backup/lsd.sh` | The `lsd.sh` backup from the first install |
| `/mnt/persist/<patch>_*`, `/mnt/persist/<patch>.conf` | Boot guard flags and the patch's settings |
| `/mnt/app/eso/hmi/engdefs/z_0mib2patcher_<PATCH>.esd` | The GEM screen link |

`-force` installs anyway when the firmware doesn't match. A damaged jar is never installed.

## Logs

- **Installers and patcher**: `mib2-patcher/logs` on the SD card or USB stick when one with a `mib2-patcher` folder is in,
  otherwise `/mnt/persist/mib2-patcher` on the unit (moved to the card the next time one is in).
- **Patches at runtime**: MENUSCREEN, TOUCHCURSOR and READYSOUND also write `/mnt/persist/<patch>.log`.
  **Status** of MENUSCREEN and READYSOUND shows its last lines and copies it next to the installer log.
- **Copy logs to SD card** in the GEM copies the installer logs and the `lsd.sh` backups to the card. Please attach the logs when reporting a problem.

## The GEM screen

```text
MIB2_Patcher           Status, Update, Force update, Install all, Uninstall everything, Copy logs
├── JOKERBTN           Status, Install, Uninstall, Restore
│   ├── Joker_button   one entry per function
│   ├── INFO_button
│   └── Voice_button
├── MENUSCREEN         Status, Install, Uninstall, Restore, tile slot
├── NAVIGNORE          Status, Install, Uninstall, Restore
├── READYSOUND         Status, Install, Uninstall, Restore
├── TEL2ACP            Status, TEL modes, Install, Uninstall, Restore
│   ├── Set_CarPlay_Custom
│   └── Set_CarPlay_Keys
└── TOUCHCURSOR        Status, knob direction, Install, Uninstall, Restore
```

## Setting up SSH

No cable is needed if the car has a Wi-Fi hotspot (the A6 C7 these were built on does).

1. Turn on the car's Wi-Fi hotspot in the MMI settings and connect your laptop to it.
2. Turn on SSH with M.I.B. (its `sshd` mod). The [M.I.B. wiki](https://wiki.mibsolution.one/en/MHI2) has the menu entry and the login details.
3. Connect with `ssh root@10.173.189.1` (the MMI's hotspot address on the MU1425 unit).
   If the laptop refuses the MMI's old key type, add `-o HostKeyAlgorithms=+ssh-rsa`.

Without a hotspot, a USB-to-Ethernet adapter in the car's USB port works too. Check the M.I.B. wiki for supported adapters.

## Moving from the separate patch repos

The patches are the same as in the `MIB2-A6C7-JOKERBTN`, `MIB2-A6C7-TEL2ACP` and `MIB2-A6C7-MENUSCREEN` repos, and installed patches keep working.
Run `update` as above, which removes their old GEM screens, then delete the `custom-patches` folder and the old `mod/command.sh` from the card.

## Development

The `patcher.sh` commands, building, packaging and adding trains or patches are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## License

GPLv3, see [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md).

## Credits

- M.I.B. by MIBonk and MIB-Wiki, for the SD card toolkit and the `-Xbootclasspath/p:` approach.
- zrnec and mrfixpl in [jilleb/mib2-toolbox#283](https://github.com/jilleb/mib2-toolbox/issues/283), for the first findings on Audi button mapping.
- M.I.B.'s NavActiveIgnore mod, the idea behind NAVIGNORE.
- LuKa's [mib2q-carplay-rgi](https://github.com/luka-dev/mib2q-carplay-rgi), whose touchpad gestures and ring cursor the v2 touchpad cursor is ported from.

> [!NOTE]
> AI was used to explore the firmware and write the patches, installers and analysis tools.
> Treat the results like any other community patch.
