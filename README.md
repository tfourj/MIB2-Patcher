# MIB2-Patcher

Mods for the Audi MHI2 MMI, in one jar with a settings menu in the MMI: **SETUP MMI → MIB2-Patcher**, or the MIB2-Patcher soft key at the bottom right of MENU.
Each module can be turned on and off there, without reinstalling. M.I.B. or SSH is only needed for the first install; later versions install from the menu with any SD card or USB stick.

| Firmware (train) | MU | Cars | Status |
|---|---|---|---|
| `MHI2_ER_AU57x_K3663_1` | MU1425 | A6/A7 C7 | ✅ Tested |

The installer refuses any other firmware. To get yours added, [open an issue](https://github.com/tfourj/MIB2-Patcher/issues) with:

- The train name and MU version, as M.I.B. shows them (also in the name of the M.I.B. backup folder, e.g. `MU1425-MHI2_ER_AU57x_K3663_1-...`).
- The car, model year and whether it has CarPlay.
- `lsd.jxe` of your firmware, as a download link (about 45 MB). It is in an M.I.B. backup, or copy it to the SD card over SSH:
  `mount -uw /net/mmx/fs/sda0; cp /net/mmx/ifs/lsd.jxe /net/mmx/fs/sda0/`
- `lsd.sh`, copied the same way from `/net/mmx/mnt/app/eso/hmi/lsd/lsd.sh`.

Send only these files, not the whole M.I.B. backup: it holds the unit's passwords and coding.

| Module | Does | Status |
|---|---|---|
| [Button Remapper](docs/V2/PLAN.md#button-remapper) | Sets the steering wheel and center console buttons to other functions, with separate settings while CarPlay shows. Can reverse the wheels and the MMI knob, and save screenshots to the SD card | ✅ Tested |
| [Touchpad Cursor](docs/V2/PLAN.md#touchpad-cursor) | The MMI touchpad moves a cursor in CarPlay, a tap or a knob press clicks where it is | ✅ Tested |
| [Keep MMI Navigation](docs/V2/PLAN.md#other-modules) | The MMI route guidance keeps running when a CarPlay app starts navigating | ✅ Tested |
| [Cluster Song Title](docs/V2/PLAN.md#other-modules) | The cluster's CarPlay media tab shows the song title instead of "Media", the rows without "Track:", "Artist:" and "Album:" | 🧪 Not tested yet |
| [Readiness Sound](docs/V2/PLAN.md#other-modules) | The vehicle readiness sound plays at ignition on and when the MMI starts, also without the adaptation | ✅ Tested |

> [!WARNING]
> MIB2-Patcher was built by reverse engineering one unit's firmware and tested on one car. If something is wrong, the MMI screen software may not start (black screen, no GEM).
> The [kill switch](#kill-switch) starts the MMI without it. SSH is still the best way to undo things. Use at your own risk.

## Requirements

- Audi MHI2 with a supported firmware.
- [M.I.B.](https://github.com/Mr-MIBonk/M.I.B._More-Incredible-Bash) on an SD card in the **SD1 slot** (`sda0`), with GEM enabled, for the first install unless you install over SSH.
  The [MIB Vault wiki](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) has a guide for it.
- SSH access to the unit (recommended, see [Setting up SSH](#setting-up-ssh)).

## Install

1. Copy the `mib2-patcher` folder to the root of the M.I.B. SD card.
2. Put the card in SD1 and install, using **one** of these:
   - **Over SSH**: `on -f rcc /net/mmx/fs/sda0/mib2-patcher/patcher.sh update`
   - **Without SSH**: copy `mib2-patcher/command.sh` to `mod/command.sh` on the card and run it with GEM → M.I.B. → individual script,
     or run the M.I.B. installation again (software update from the SD card). Delete `mod/command.sh` afterwards.
3. Reboot the MMI (GEM → M.I.B. → Reboot).
4. Open **SETUP MMI → MIB2-Patcher → Modules** and set up the modules.

`update` copies MIB2-Patcher to `/mnt/app/eso/mib2-patcher` on the unit and installs it from there, so the SD card isn't needed after that.
Button Remapper and Touchpad Cursor are on after the install, Keep MMI Navigation and Readiness Sound are off.

## The menu

Press **MENU**: the **MIB2-Patcher** soft key at the bottom right opens the menu. It is also in **SETUP MMI → MIB2-Patcher**, which stays when **Debug → Show on MENU screen** hides the soft key.

<img src="docs/images/menu.png" width="600" alt="The MENU screen with the MIB2-Patcher soft key at the bottom right">

| MIB2-Patcher | Status |
|---|---|
| <img src="docs/images/mib2-patcher.png" width="400" alt="The MIB2-Patcher menu"> | <img src="docs/images/status.png" width="400" alt="Status"> |
| **Modules** | **Update / Uninstall** |
| <img src="docs/images/modules.png" width="400" alt="Modules"> | <img src="docs/images/update.png" width="400" alt="Update / Uninstall"> |
| **Debug** | |
| <img src="docs/images/debug.png" width="400" alt="Debug"> | |

```text
MIB2-Patcher
├── Status               menu version, installed version, a tick for each module that is on
├── Modules              one row per module, ticked while it is on, opening its on/off and options
│   ├── Button Remapper
│   ├── Touchpad Cursor
│   ├── Keep MMI Navigation
│   ├── Cluster Song Title
│   └── Readiness Sound
├── Update / Uninstall   Check for updates, Force update from SD card, Uninstall
└── Debug                Kill switch, Key log, Show on MENU screen, Save logs to SD card, Open GEM, Open REM,
                         Restart CarPlay, version and the commit it was built from
```

The knob turns through the rows, a knob press changes or opens one, BACK goes up.
A module screen says when a change works: at once, after CarPlay reconnects, or after an MMI reboot.

## Updating

1. Copy the new `mib2-patcher` folder to the root of an SD card or USB stick. It doesn't need M.I.B. on it.
2. Put it in SD1, SD2 or the USB port and open **SETUP MMI → MIB2-Patcher → Update / Uninstall → Check for updates**.
   It shows the installed version and the one on the card, and updates when the card's is newer,
   or when it's the same version from another build (the commit in brackets).
   **Force update from SD card** installs the card's version anyway, for example to repair the copy on the unit.
   While it runs, a greyed line shows what it's doing, and only the knob and the volume work.
   **Cancel** stops it while it still copies, and nothing on the unit changes.
3. When it finishes, pick **Reboot now**, or **Exit without reboot** and reboot the MMI later.

The logs of the run are saved to the card, see [Logs](#logs). If the update fails, the screen shows their folder.
An update keeps the settings. The previous version stays in `/mnt/app/eso/mib2-patcher.old` until the next update.

## Moving from v1

Update as above, from GEM → MIB2_Patcher → **Update from SD card**, M.I.B. or SSH. The update turns on the modules of the v1 patches you installed,
copies their settings and removes the v1 patches and GEM screens. See [Moving from 1.4.0 to 2.0.0](docs/MIGRATION.md) for the steps and where each setting went.

## Uninstall

**SETUP MMI → MIB2-Patcher → Update / Uninstall → Uninstall**, or `on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh uninstall` over SSH. Reboot afterwards: the menu offers **Reboot now**.
This removes MIB2-Patcher, its `lsd.sh` block and its settings from the unit. The logs stay in `/mnt/persist/mib2-patcher`.

## Safeguards

**Before changing anything**, the installer checks the firmware fingerprint, the jar's checksum, the `lsd.sh` layout,
that `/mnt/persist` is writable and that M.I.B. isn't busy. If a check fails, it stops and leaves the unit as it was.

### Kill switch

An empty file named `mib2-patcher.disable` in the root of an SD card or USB stick turns MIB2-Patcher off:

- At an MMI start, `lsd.sh` waits up to 5 s for a card and then doesn't load the jar. The MMI starts as stock.
- If the card comes in later, every module goes back to stock behaviour while it is in.

**If the screen stays black after installing:** put a card with `mib2-patcher.disable` in, restart the MMI, then uninstall from the menu or over SSH.
Keep the logs ([Save logs to SD card](#logs)), they show what happened. **Debug → Kill switch** is ticked while a card with the file is in.

**What the installer changes on the unit:**

| Where | What |
|---|---|
| `/mnt/app/eso/hmi/lsd/jars/MIB2PATCHER.jar` | The jar |
| `/mnt/app/eso/hmi/lsd/lsd.sh` | A block marked `#MIB2PATCHER` before the J9 start line that checks the kill switch and adds the jar to `-Xbootclasspath/p:`, so its classes load ahead of the firmware's own |
| `/mnt/persist/mib2-patcher/backup/lsd.sh` | `lsd.sh` as it was before the first install |
| `/mnt/persist/mib2-patcher/settings.conf` | The settings |
| `/mnt/app/eso/mib2-patcher` | The copy that the menu's update and uninstall run |

`-force` installs anyway when the firmware doesn't match. A damaged jar is never installed.

## Logs

- **Installer**: `mib2-patcher/logs` on the SD card or USB stick when one with a `mib2-patcher` folder is in,
  otherwise `/mnt/persist/mib2-patcher` on the unit (moved to the card the next time one is in).
- **Modules and menu**: `/mnt/persist/mib2-patcher/hmi.log`. `lsd.txt` next to it says whether the jar was loaded at the last start.
- **Debug → Save logs to SD card** copies the logs, the settings and the system log to `mib2-patcher/logs/<date>-<number>` on the card, like `20261214-003`.
  The date is the one the MMI shows, the number counts up from `001` each day. Please attach them when reporting a problem.
- **Update / Uninstall** in the menu saves the same folder after every run.

## Setting up SSH

No cable is needed if the car has a Wi-Fi hotspot (the A6 C7 these were built on does).

1. Turn on the car's Wi-Fi hotspot in the MMI settings and connect your laptop to it.
2. Turn on SSH with M.I.B. (its `sshd` mod). The [M.I.B. guide on MIB Vault](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) has the menu entry and the login details.
3. Connect with `ssh root@10.173.189.1` (the MMI's hotspot address on the MU1425 unit).
   If the laptop refuses the MMI's old key type, add `-o HostKeyAlgorithms=+ssh-rsa`.

Without a hotspot, a USB-to-Ethernet adapter in the car's USB port works too. Check the [M.I.B. guide](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) for supported adapters.

## Development

The `patcher.sh` commands, building, packaging and adding trains are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## License

GPLv3, see [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md).

## Credits

- [M.I.B.](https://github.com/Mr-MIBonk/M.I.B._More-Incredible-Bash) by MIBonk and MIB-Wiki, for the SD card toolkit and the `-Xbootclasspath/p:` approach.
- zrnec and mrfixpl in [jilleb/mib2-toolbox#283](https://github.com/jilleb/mib2-toolbox/issues/283), for the first findings on Audi button mapping.
- M.I.B.'s NavActiveIgnore mod, the idea behind Keep MMI Navigation.
- LuKa's [mib2q-carplay-rgi](https://github.com/luka-dev/mib2q-carplay-rgi), whose touchpad gestures and ring cursor Touchpad Cursor is ported from.
- MacsInSpace and contributors' [mib-cluster-map](https://github.com/MacsInSpace/mib-cluster-map), whose cluster media text Cluster Song Title is ported from.

> [!NOTE]
> AI was used to explore the firmware and write the modules, the installer and the analysis tools.
> Treat the results like any other community mod.
