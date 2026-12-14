# Moving from 1.4.0 to 2.0.0

2.0.0 replaces the separate patches and their GEM screens with one jar and a settings menu in the MMI.
The update keeps what you had: it turns on the modules of the patches you installed and copies their settings.
For installing from scratch, see the [main README](../README.md#install).

## What changes

| 1.4.0 | 2.0.0 |
|---|---|
| One patch per feature, each installed on its own | One jar, each module turned on and off in the menu, no reinstall |
| GEM → MIB2_Patcher | **SETUP MMI → MIB2-Patcher**, or the MIB2-Patcher soft key at the bottom right of MENU |
| JOKERBTN, TEL2ACP | **Button Remapper**: every steering wheel and center control button, with separate settings while CarPlay shows |
| TOUCHCURSOR | **Touchpad Cursor**, with cursor speed and tap to click. The knob direction moved to Button Remapper |
| NAVIGNORE | **Keep MMI Navigation** |
| READYSOUND | **Readiness Sound**, which can also play without the adaptation |
| MENUSCREEN | No tile. Open GEM, Open REM and Restart CarPlay are on the Debug screen |
| Boot guard per patch | The [kill switch](../README.md#kill-switch): a `mib2-patcher.disable` file on a card |
| `config.txt` on the card | Not used any more |

## Update

1. Delete the old `mib2-patcher` folder from the SD card or USB stick and copy the new one there.
   If you use the M.I.B. hook, replace `mod/command.sh` too: lines like `TEL2ACP install` don't work in 2.0.0.
2. Put the card in SD1, SD2 or the USB port and run **GEM → MIB2_Patcher → Update from SD card**.
   - Over SSH: `on -f rcc /net/mmx/fs/sda0/mib2-patcher/patcher.sh update`
   - With M.I.B.: run the new `mod/command.sh` as in the [main README](../README.md#install).

   The output lists the patches it replaces and every setting it copies, then `done, reboot the MMI to activate`.
   GEM closes it after 10 seconds. The whole log is in `mib2-patcher/logs/patcher.log` on the card.
3. Reboot the MMI: GEM → M.I.B. → Reboot, or hold MENU, the knob and the top right button.
4. Open **SETUP MMI → MIB2-Patcher → Status**. It shows `Installed: 2.0.0` and which modules are on.
   The MIB2_Patcher entry in the GEM is gone.

If the update stops with an error, `lsd.sh` is unchanged and the 1.4.0 patches keep working. Send the log from the card when reporting it.
To try again, use **Force update from SD card**: the 2.0.0 copy may already be on the unit, and a plain update then finds nothing newer.
If the screen stays black after the reboot, use the [kill switch](../README.md#kill-switch).

## Where your settings went

The update copies these from 1.4.0. Everything else starts at its default: Stock for buttons, and the defaults of the new options.

| 1.4.0 (GEM) | 2.0.0 (SETUP MMI → MIB2-Patcher → Modules) |
|---|---|
| JOKERBTN → Joker_button | Button Remapper → Steering wheel → **Joker (star)** |
| JOKERBTN → INFO_button | Button Remapper → Steering wheel → **NAV (nav announcement)**. Nav announcement becomes Stock, which is the same |
| JOKERBTN → Voice_button | Button Remapper → Steering wheel → **Voice, short press** |
| TEL2ACP installed | Button Remapper → Center control → **TEL**: CarPlay, and **Separate CarPlay settings** on |
| TEL2ACP mode TEL / CarPlay | Separate CarPlay settings → **TEL**: Stock (opens the phone menu) |
| TEL2ACP mode CarPlay only | Separate CarPlay settings → **TEL**: Nothing |
| TEL2ACP mode CarPlay / CarPlay Custom | Separate CarPlay settings → **TEL**: the CarPlay screen of Set_CarPlay_Custom |
| TEL2ACP → Set_CarPlay_Keys NAV, RADIO, MEDIA | Separate CarPlay settings → **NAV**: CarPlay Maps, **RADIO**: CarPlay Music, **MEDIA**: CarPlay Now Playing |
| TOUCHCURSOR installed | **Touchpad Cursor** on |
| TOUCHCURSOR knob reversed | Button Remapper → Center control → **MMI knob, turn**: Reversed in CarPlay only |
| NAVIGNORE installed | **Keep MMI Navigation** on |
| READYSOUND installed | **Readiness Sound** on. **Turn on the sound** stays off, so it still needs the adaptation, as in 1.4.0 |

A patch that was installed counts, also one its boot guard had turned off. Turn its module off in the menu if you don't want it.
A setting you already changed in the 2.0.0 menu is never overwritten, so running the update again is safe.

## What the update removes

- The 1.4.0 patches: their `lsd.sh` lines, jars, boot guard flags and settings files in `/mnt/persist`.
- The GEM screens.

`lsd.sh` as it was before the update, with the 1.4.0 patches, is saved to `/mnt/persist/mib2-patcher/backup/lsd.sh`.

These stay:

- The 1.4.0 copy, moved to `/mnt/app/eso/mib2-patcher.old`, with its `config.txt`. The next update or an uninstall removes it.
- The `lsd.sh` backups of the 1.4.0 patches: `/mnt/app/eso/hmi/lsd/lsd.sh.<patch>.bak` and `/mnt/persist/mib2-patcher/<PATCH>/`.
- The logs of the 1.4.0 patches in `/mnt/persist`. **Save logs to SD card** still copies them.

Afterwards, delete `config.txt` from the card's `mib2-patcher` folder if it is still there.

## Going back to 1.4.0

1. **SETUP MMI → MIB2-Patcher → Update / Uninstall → Uninstall**, then reboot the MMI.
2. Install 1.4.0 as its README describes, over SSH or with M.I.B.
3. Set up the patches again in the GEM: uninstalling 2.0.0 removes the settings.
