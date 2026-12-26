<p align="center">
  <img src="docs/images/icon.svg" width="128" alt="MIB2-Patcher icon">
</p>

<h1 align="center">MIB2-Patcher</h1>

Mods for the Audi MHI2 MMI, in one jar with a settings menu in the MMI: **SETUP MMI → MIB2-Patcher**, or the MIB2-Patcher soft key at the bottom right of MENU.
Each module can be turned on and off there, without reinstalling. M.I.B. is only needed for the first install; later versions install from the menu with any SD card or USB stick.

| Firmware (train) | MU | Cars | Status |
|---|---|---|---|
| `MHI2_ER_AU57x_K3663_1` | MU1425 | A6/A7 C7 | ✅ Tested |
| `MHI2_ER_AU57x_K3663` | MU1425 | A6/A7 C7 | ⚠️ Same `lsd.jxe` as K3663_1, not tested in a car |
| `MHI2_US_AU57x_K3341_1` | MU1426 | A6/A7 C7 (US) | ⚠️ Not tested in a car |

The installer refuses any other firmware. To get yours added, [open an issue](https://github.com/tfourj/MIB2-Patcher/issues) with:

- The train name and MU version, as M.I.B. shows them (also in the name of the M.I.B. backup folder, e.g. `MU1425-MHI2_ER_AU57x_K3663_1-...`).
- The car, model year and whether it has CarPlay.
- `lsd.jxe` of your firmware, as a download link (about 45 MB). It is in an M.I.B. backup, or [copy it over SSH](docs/DEVELOPMENT.md#copying-the-firmware-files).
- `lsd.sh`, [copied over SSH](docs/DEVELOPMENT.md#copying-the-firmware-files) the same way.

Send only these files, not the whole M.I.B. backup: it holds the unit's passwords and coding.

| Module | Does | Status |
|---|---|---|
| [Button Remapper](docs/V2/PLAN.md#button-remapper) | Sets the steering wheel and center console buttons to other functions, with separate settings while CarPlay shows. Can reverse the wheels and the MMI knob, and save screenshots to the SD card | ✅ Tested |
| [Touchpad Cursor](docs/V2/PLAN.md#touchpad-cursor) | The MMI touchpad moves a cursor in CarPlay and Android Auto, a tap or a knob press clicks where it is | ✅ Tested |
| [Keep MMI Navigation](docs/V2/PLAN.md#other-modules) | The MMI route guidance keeps running when a CarPlay app starts navigating | ✅ Tested |
| [Cluster Song Title](docs/V2/PLAN.md#other-modules) | The cluster's CarPlay media tab shows the song title instead of "Media", the rows without "Track:", "Artist:" and "Album:" | ✅ Tested |

> [!WARNING]
> MIB2-Patcher was built by reverse engineering one unit's firmware and tested on one car. If something is wrong, the MMI screen software may not start (black screen, no GEM).
> The [kill switch](#kill-switch) starts the MMI without it, and [SSH](docs/DEVELOPMENT.md#installing-over-ssh) gives full access to undo things. Use at your own risk.

## Requirements

- Audi MHI2 with a supported firmware.
- [M.I.B.](https://github.com/Mr-MIBonk/M.I.B._More-Incredible-Bash) on an SD card in the **SD1 slot**, with GEM enabled.
  The [MIB Vault wiki](https://mibvault.com/wiki/mhi2-mhi2q-harman-aisin/m-i-b-more-incredible-bash) has a guide for it.

## Install

1. Download `MIB2-Patcher-v<version>.zip` from [Releases](https://github.com/tfourj/MIB2-Patcher/releases) and unzip it to the root of the M.I.B. SD card.
   It adds the `mib2-patcher` folder and `mod/command.sh`.
2. Optional: to install only some modules or hide the menu, edit `mib2-patcher/install.conf`, see [Install options](docs/INSTALL-OPTIONS.md).
3. Put the card in SD1 and run **GEM → M.I.B. → individual script**. The output ends with `done, reboot the MMI to activate`.
   Running the M.I.B. installation again (software update from the SD card) works too.
4. Reboot the MMI: hold MENU, the knob and the top right button until the screen goes off.
5. Open **SETUP MMI → MIB2-Patcher → Modules** and set up the modules.

Delete `mod/command.sh` from the card afterwards, or M.I.B. runs it again at its next run.
MIB2-Patcher keeps a copy of itself on the unit, so the SD card isn't needed after that.
Button Remapper and Touchpad Cursor are on after the install, the other modules are off.
With [Cluster Map](https://github.com/MacsInSpace/mib-cluster-map) installed, Button Remapper is off too: both change the same buttons. The menu warns before it turns on Button Remapper or Cluster Song Title.
Developers can also [install over SSH](docs/DEVELOPMENT.md#installing-over-ssh).

## The menu

Press **MENU**: the **MIB2-Patcher** soft key at the bottom right opens the menu. It is also in **SETUP MMI → MIB2-Patcher**, which stays when **Settings → Show on MENU screen** hides the soft key.

<img src="docs/images/menu.png" width="600" alt="The MENU screen with the MIB2-Patcher soft key at the bottom right">

| MIB2-Patcher | Status |
|---|---|
| <img src="docs/images/mib2-patcher.png" width="400" alt="The MIB2-Patcher menu"> | <img src="docs/images/status.png" width="400" alt="Status"> |
| **Modules** | **Update / Uninstall** |
| <img src="docs/images/modules.png" width="400" alt="Modules"> | <img src="docs/images/update.png" width="400" alt="Update / Uninstall"> |
| **Settings** | **Debug** |
| <img src="docs/images/settings.png" width="400" alt="Settings"> | <img src="docs/images/debug.png" width="400" alt="Debug"> |

```text
MIB2-Patcher
├── Status               menu version, installed version, a tick for each module that is on
├── Modules              one row per module, ticked while it is on, opening its on/off and options
│   ├── Button Remapper
│   ├── Touchpad Cursor
│   ├── Keep MMI Navigation
│   └── Cluster Song Title
├── Settings             Show on MENU screen, Run MIB2-Patcher only when SD card inserted
│   └── Debug            Kill switch, Key log, Save logs to SD card, Open GEM, Open REM, Restart CarPlay,
│                        version and the commit it was built from
└── Update / Uninstall   Check for updates, Force update from SD card, Uninstall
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
If `install.conf` on the card has [install options](docs/INSTALL-OPTIONS.md), the update applies them.
An update keeps the settings. The previous version stays in `/mnt/app/eso/mib2-patcher.old` until the next update.

## Moving from v1

Update from GEM → MIB2_Patcher → **Update from SD card**, or with M.I.B. as in [Install](#install). The update turns on the modules of the v1 patches you installed,
copies their settings and removes the v1 patches and GEM screens. See [Moving from 1.4.0 to 2.0.0](docs/MIGRATION.md) for the steps and where each setting went.

## Uninstall

**SETUP MMI → MIB2-Patcher → Update / Uninstall → Uninstall**. Reboot afterwards: the menu offers **Reboot now**.
With the menu hidden, uninstall [with M.I.B.](docs/INSTALL-OPTIONS.md#without-the-menu).
This removes MIB2-Patcher, its `lsd.sh` block and its settings from the unit. The logs stay in `/mnt/persist/mib2-patcher`.

## Safeguards

**Before changing anything**, the installer checks the firmware fingerprint, the jar's checksum, the `lsd.sh` layout,
that `/mnt/persist` is writable and that M.I.B. isn't busy. If a check fails, it stops and leaves the unit as it was.

### Kill switch

An empty file named `mib2-patcher.disable` in the root of an SD card or USB stick turns MIB2-Patcher off:

- At an MMI start, `lsd.sh` waits up to 5 s for a card and then doesn't load the jar. The MMI starts as stock.
- If the card comes in later, every module goes back to stock behaviour while it is in.

**If the screen stays black after installing:** put a card with `mib2-patcher.disable` in, restart the MMI, then uninstall from the menu or with M.I.B.
Keep the logs ([Save logs to SD card](#logs)), they show what happened. **Settings → Debug → Kill switch** is ticked while a card with the file is in.

### Run MIB2-Patcher only when SD card inserted

With **Settings → Run MIB2-Patcher only when SD card inserted** on, MIB2-Patcher only loads when an SD card is in SD1 or SD2 at an MMI start. A USB stick doesn't count.

- Without a card, the MMI starts as stock, with no menu. To turn the setting off, put a card in and restart the MMI.
- If the card comes out later, every module goes back to stock behaviour until it is back.

**What the installer changes on the unit:**

| Where | What |
|---|---|
| `/mnt/app/eso/hmi/lsd/jars/MIB2PATCHER.jar` | The jar |
| `/mnt/app/eso/hmi/lsd/lsd.sh` | A block marked `#MIB2PATCHER` before the J9 start line that checks the kill switch and the SD card setting and adds the jar to `-Xbootclasspath/p:`, so its classes load ahead of the firmware's own |
| `/mnt/persist/mib2-patcher/backup/lsd.sh` | `lsd.sh` as it was before the first install |
| `/mnt/persist/mib2-patcher/settings.conf` | The settings |
| `/mnt/app/eso/mib2-patcher` | The copy that the menu's update and uninstall run |

`-force` installs anyway when the firmware doesn't match. A damaged jar is never installed.

## Logs

- **Installer**: `mib2-patcher/logs` on the SD card or USB stick when one with a `mib2-patcher` folder is in,
  otherwise `/mnt/persist/mib2-patcher` on the unit (moved to the card the next time one is in).
- **Modules and menu**: `/mnt/persist/mib2-patcher/hmi.log`. `lsd.txt` next to it says whether the jar was loaded at the last start.
- **Settings → Debug → Save logs to SD card** copies the logs, the settings and the system log to `mib2-patcher/logs/<date>-<number>` on the card, like `20261214-003`.
  The date is the one the MMI shows, the number counts up from `001` each day. Please attach them when reporting a problem.
  The VIN, SIM numbers, Bluetooth addresses and link-local IPv6 addresses are taken out of the copies. The system log can still have other personal data, such as phone or contact names, so look through `sloginfo.txt` before posting it.
- **Update / Uninstall** in the menu saves the same folder after every run.

## Development

Installing over SSH, the `patcher.sh` commands, building, packaging and adding trains are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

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
