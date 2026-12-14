# MIB2-Patcher v2: plan

v2 replaces the GEM screens with a settings menu in the MMI, and the separate patches with one jar of modules.
The menu entry points are being tested with MENUDIAG ([FINDINGS.md](FINDINGS.md)).

## Menu

Opened from **SETUP MMI → MIB2-Patcher** and from the **bottom right soft key on MENU**.

```text
MIB2-Patcher
├── Status               version, firmware, module states, kill switch, last errors
├── Buttons              see Button remapper below
├── Modules              one on/off toggle per module, each with its options
│   ├── TOUCHCURSOR      on/off
│   ├── NAVIGNORE        on/off
│   ├── READYSOUND       on/off
│   └── MENUSCREEN       Custom tile, off by default
├── Tools                Open GEM, Open REM, Restart CarPlay, Save logs to SD
└── Update / Uninstall
    ├── Check for updates      SD1, SD2 or USB
    ├── Force update from SD
    └── Uninstall
```

Every Update / Uninstall action asks first:

- **Update:** "Installed 2.0.0, on the card 2.0.1", the modules that change, then Update or Cancel.
- **Force update:** the same, with a note when the card has the same or an older version.
- **Uninstall:** "Removes MIB2-Patcher 2.0.0 and all settings", then Uninstall or Cancel.

Afterwards the screen shows the result and asks to reboot now or later.
The actions run the existing `patcher.sh` on the RCC (`on -f rcc`). The card gets a plain `mib2-patcher/VERSION` file for the version check.

**Back row:** off by default. With `menu.back_row=on` in the installer config, every menu screen ends with a Back row, for cars whose BACK key does not reach the menu.
The installer copies the value into `settings.conf`.

## Button remapper

One module, **BUTTONS**, replaces JOKERBTN and TEL2ACP, and takes over the knob reverse from TOUCHCURSOR.
Each row is a button or an encoder with a list of functions. Sections:

```text
Steering wheel
  Joker (star)              Stock (MMI setting) | Previous | Next | Mute | ... | BACK | CarPlay
  INFO                      Stock (nav announcement) | ...
  Voice, short press        Stock (Audi voice control) | ...
  Previous / next arrows    Stock | ...
  Left thumbwheel, press    Stock | ...
  Left thumbwheel, turn     Stock | Reversed | Volume
  Right thumbwheel, press   Stock (mute) | ...
  Right thumbwheel, turn    Stock (volume) | Reversed
-------------
Center control
  TEL                       Stock | CarPlay | TEL2ACP modes
  NAV / MEDIA / RADIO       Stock | CarPlay Maps / Music / Now Playing
  MENU, BACK                Stock | ...
  MMI knob, turn            Stock | Reversed | Reversed in CarPlay only
```

Button functions: Stock, Previous, Next, Mute, Radio, Media, Phone, Nav, MENU, BACK, Nav announcement, CarPlay.
The exact rows come from a key log in the car: the steering wheel may send keys that the table above doesn't list.

How each kind of row works, reusing what v1 already does:

| Row | Mechanism | From |
|---|---|---|
| Steering wheel and console keys to another key | Rewrite the row in `KeyMap.tableDSI` | JOKERBTN |
| Voice short press | Hold the press in `SDSManagerGUI` | JOKERBTN |
| Joker skip in CarPlay | Terminal mode connects to virtual button 15 | JOKERBTN |
| Console keys to CarPlay | `HardKeyManager` | TEL2ACP |
| Thumbwheel and knob turns | Rebuilt `KbdListener.updateEncoder` (new hook, see below) | new |
| Knob in CarPlay only | `DSICarplaySafeProxy.postRotaryEvent` | TOUCHCURSOR 1.1.0 |

`KbdListener.updateEncoder` turns every encoder tick into a wheel event: DSI 16 (knob) → wheel 17, DSI 17 (console volume) and 44 (right thumbwheel) → wheel 16 (volume), DSI 40 (left thumbwheel) → wheel 20.
Swapping the wheel number or the direction there reverses or reassigns a turn everywhere, CarPlay included.
The instrument cluster probably reads the left thumbwheel itself, so its own menus would still scroll.

## Modules

- One jar, `MIB2PATCHER.jar`. A core with the module registry, one settings file `/mnt/persist/mib2-patcher/settings.conf`, one log and the kill switch check.
- A module has an id, default settings, and says whether a change works at once or after a CarPlay restart or a reboot.
- The replaced firmware classes stay, as hooks that ask `Modules.on(id)` and behave as stock while their module is off. Toggles need no reinstall.
- The build fails if two modules replace the same firmware class.

## Safeguards

- **Kill switch:** an `mib2-patcher.disable` file on an SD card or USB stick keeps `lsd.sh` from loading the jar.
  Cards mount a few seconds after `lsd.sh` runs, so it waits up to 5 s for one. The core checks again while the HMI runs and then keeps every module stock.
- Install still checks the firmware id and the jar checksum.
- The per-patch two-strike boot guards go away.

## Migration from v1

The v2 installer finds v1 by the `#JOKERBTN`, `#TEL2ACP` and other markers in `lsd.sh` and by `/mnt/app/eso/mib2-patcher/patches/`.
It removes the v1 blocks, jars, GEM links and flags, imports `jokerbtn.conf`, the TEL2ACP modes, the MENUSCREEN slot and the knob file, then installs v2.
M.I.B.'s Run custom script stays the install method without SSH.

## Steps

0. `v2` branch from the BACK and knob work.
1. MENUDIAG in the car: SETUP row, MENU soft key, native list screen, shell test, kill switch timing.
2. Core: registry, settings file, log, kill switch.
3. Modules: BUTTONS (JOKERBTN, TEL2ACP, knob), TOUCHCURSOR, NAVIGNORE, READYSOUND, MENUSCREEN.
4. Menu screens, with prompts for Update / Uninstall.
5. Installer: one `lsd.sh` block with the kill switch, v1 migration, an installer config file on the card (`menu.back_row`, off by default).
6. Remove the GEM screens, per-patch installers, the v1 `config.txt` and per-patch jars. Update `build.sh`, `package.sh` and CI.
7. Docs: README around install, the menu, the kill switch and migration. A "write a module" section in DEVELOPMENT.md.
