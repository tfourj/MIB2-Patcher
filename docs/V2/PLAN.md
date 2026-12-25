# MIB2-Patcher v2: plan

v2 replaces the GEM screens with a settings menu in the MMI, and the separate patches with one jar of modules.
The menu entry points are being tested with MENUDIAG ([FINDINGS.md](FINDINGS.md)).

## Menu

Opened from **SETUP MMI → MIB2-Patcher** and from the **bottom right soft key on MENU** (Settings → Show on MENU screen, on by default, hides it). `menu=off` in `install.conf` hides both (`core.menu`), and `modules=` picks the modules at install, see [Install options](../INSTALL-OPTIONS.md).

```text
MIB2-Patcher
├── Status               version, firmware, module states, last errors
├── Buttons              see Button remapper below
├── Modules              one row per module, ticked while it is on, opening its toggle and options
│   ├── Touchpad Cursor       on/off, cursor speed, tap to click, scroll at right edge, scroll speed
│   ├── Keep MMI Navigation   on/off, off by default
│   ├── Cluster Song Title    on/off, tab shows, hide track/artist/album, hide CarPlay line, off by default
├── Settings             Show on MENU screen, Run MIB2-Patcher only when SD card inserted (core.sdcard, off by default)
│   └── Debug            Kill switch (greyed out), Key log, Save logs to SD card,
│                        Open GEM, Open REM, Restart CarPlay, version and commit
└── Update / Uninstall
    ├── Check for updates      SD1, SD2 or USB
    ├── Force update from SD
    └── Uninstall
```

**Overlay:** any module can show a message over the menu screens (`Overlay.busy` with the turning busy icon, `Overlay.message` for 3 seconds), in a grey box with a border, centred on the screen. Save logs uses it: "Copying logs...", then the number of files and the folder, e.g. `SD1: mib2-patcher/logs/20261214-003`.

Every Update / Uninstall action asks first:

- **Update:** "Installed 2.0.0, on the card 2.0.1", the modules that change, then Update or Cancel. Each version shows the commit its jar was built from (`MIB2PATCHER.jar.commit`); the same version from another build also offers Update.
- **Force update:** the same, with a note when the card has the same or an older version.
- **Uninstall:** "Removes MIB2-Patcher 2.0.0 and all settings", then Uninstall or Cancel.

**Restart CarPlay** and turning on **Run MIB2-Patcher only when SD card inserted** ask first too. The confirm row of a prompt has the stock arrow. The HMI can't add an arrow to a built row, so a prompt without a confirm row is a second screen without that row.

While `patcher.sh` runs, a greyed line shows its newest output and only the knob and the volume work. **Cancel** writes `cancel` in the data folder: the update checks it while it copies to the staging folder and before it swaps anything in, then stops with exit code 130 and nothing changed. Later it finishes first. The jar is copied next to the running one and renamed over it, so the HMI keeps reading the old file.

Afterwards the logs are saved to the card as with Save logs, and the screen shows the result. A run that finished offers **Reboot now** (the firmware's power manager restarts the unit, `IPowerManager.rebootSystem`) and **Exit without reboot**; a failed one shows where the logs are.

While a menu screen shows, CarPlay can't take the screen when the phone connects (`SWITCH_TO_TERMINAL_MODE` is dropped). A key set to CarPlay still opens it.
The actions run the existing `patcher.sh` on the RCC (`on -f rcc`). The card gets a plain `mib2-patcher/VERSION` file for the version check.

**Back row:** off by default. With `menu.back_row=on` in the installer config, every menu screen ends with a Back row, for cars whose BACK key does not reach the menu.
The installer copies the value into `settings.conf`.

## Button remapper

One module, **Button Remapper** (`buttons`), replaces JOKERBTN and TEL2ACP.
Every button row has the same functions: Stock, Nothing, Previous song, Next song, Mute, Radio, Media, Phone, Nav, MENU, BACK, Nav announcement, CarPlay, the CarPlay Home, Phone, Maps, Music and Now Playing screens, Play / Pause, Screenshot and Answer / hang up call. Play / Pause pauses or plays the iPhone while CarPlay is connected, and sends Mute otherwise. Answer / hang up call presses CarPlay's phone key while the iPhone has a call (answers a ringing one, hangs up a running one); with no call the key stays stock, so on Voice, short press the Audi voice control and Siri keep working outside calls. Screenshot saves the main screen to `mib2-patcher/screenshots/<date>-<number>.png` on the SD card, or to the firmware's own screenshot folder (`ErrorDumpDir`) when no card is in.

```text
Steering wheel
  View left, View right, Left wheel press, Volume wheel press,
  NAV (nav announcement), Voice short press, Joker (star)
  Swap volume and left wheel, Reverse left wheel, Reverse volume wheel   (checkboxes)
Center control
  TEL, NAV, RADIO, MEDIA, CAR, MENU, BACK, Skip back, Skip forward
  MMI knob, turn: Stock, Reversed, Reversed in CarPlay only
In CarPlay
  Separate CarPlay settings >   (a page: the checkbox, then one row per button: Same as outside, or any function)
```

How it works (details in [FINDINGS.md](FINDINGS.md#button-remapper)):

- The remapper runs in the menu's HMI event filter and sends the new key on the terminal of its source, previous and next always on the main screen's. No key table or firmware class is replaced, except the terminal mode app's joker skip hook.
- The voice short press is held until release, so the long press still reaches voice control.
- BACK and MENU stay stock while the MIB2-Patcher menu shows.
- The instrument cluster reads the view buttons itself, so its own screens still change.

- CarPlay takes knob turns from the encoder through the CarPlay DSI service, not as HMI wheel events, so the core's CarPlay hook reverses them there.

## Touchpad cursor

**Touchpad Cursor** (`touchcursor`) replaces TOUCHCURSOR. Its gestures and ring cursor are ported from [mib2q-carplay-rgi](https://github.com/luka-dev/mib2q-carplay-rgi) (GPLv3), for the C7's single-finger pad (details in [FINDINGS.md](FINDINGS.md#touchpad-cursor)):

- A slide wakes the ring, a tap shows it or clicks under it (Tap to click, on by default).
- A knob press clicks under the ring, holding the knob drags. With the ring hidden the knob works as stock.
- The ring fades after 3.8 s and hides at 4.5 s. A knob turn hides it at once.
- Cursor speed: Very slow, Slow, Normal, Fast.
- Turning the module on or off works after the phone reconnects, because it only gets the touchscreen at the start of a session.
- Scroll at right edge (off by default): a slide up or down that starts at the right edge of the touchpad scrolls under the ring, at the speed set by Scroll speed. Tested in CarPlay, not in Android Auto.
- It works the same in Android Auto, with no setting of its own.

## Other modules

- **Keep MMI Navigation** (`navignore`) replaces NAVIGNORE: the MMI's route guidance keeps running when a CarPlay route starts. The core's CarPlay listener hides the iPhone's app states from the firmware, instead of a replaced `AppState` class.
- **Cluster Song Title** (`clustermedia`) is new: the cluster's CarPlay media tab shows the song title instead of "Media". Ported from the media text of [mib-cluster-map](https://github.com/MacsInSpace/mib-cluster-map) (GPLv3), it swaps the stock text ids of screen 190222 and writes the title models back so the cluster redraws. **Tab shows** picks Title or Artist - Title; **Hide Track, Artist, Album** and **Hide Apple CarPlay line** change the rest of the screen. Not tested in the car yet.
- **Readiness Sound** (`readysound`) was removed in 2.0.0-rc1: on a cold start the tone went out and the wave player reported it playing, but nothing was heard (see the [findings](FINDINGS.md#keep-mmi-navigation-and-readiness-sound)). Updating removes READYSOUND with no module in its place.
- MENUSCREEN is not ported. Its Open GEM, Open REM and Restart CarPlay are on the Debug screen, and the menu opens from the MENU soft key.

## Modules

- One jar, `MIB2PATCHER.jar`. A core with the module registry, one settings file `/mnt/persist/mib2-patcher/settings.conf`, one log and the kill switch check.
- A module has an id, default settings, and says whether a change works at once or after a CarPlay restart or a reboot.
- A module can say what it has in common with [Cluster Map](https://github.com/MacsInSpace/mib-cluster-map). While `/mnt/app/eso/lib/gal_dualscreen` is on the unit, that module is off by default and its switch asks before it turns on. Button Remapper and Cluster Song Title do this.
- A module can give a few short lines that say what it does. Its screen shows them greyed out under the options.
- The replaced firmware classes stay, as hooks that ask `Modules.on(id)` and behave as stock while their module is off. Toggles need no reinstall.
- The build fails if two modules replace the same firmware class.

## Safeguards

- **Kill switch:** an `mib2-patcher.disable` file on an SD card or USB stick keeps `lsd.sh` from loading the jar.
  Cards mount a few seconds after `lsd.sh` runs, so it waits up to 5 s for one. The core checks again while the HMI runs and then keeps every module stock.
- **Run MIB2-Patcher only when SD card inserted:** with `core.sdcard=on` in `settings.conf`, `lsd.sh` waits up to 5 s for an SD card and doesn't load the jar without one. A USB stick doesn't count.
  If the card comes out while the HMI runs, the core keeps every module stock until it is back.
- Install still checks the firmware id and the jar checksum.
- The per-patch two-strike boot guards go away.

## Migration from v1

The v2 installer finds v1 by the `#JOKERBTN`, `#TEL2ACP` and other markers in `lsd.sh`. `update` replaces the v1 copy in `/mnt/app/eso/mib2-patcher`.
It turns on the modules of the v1 patches it found and imports `jokerbtn.conf`, the TEL2ACP modes and keys and the knob file, never over a setting the menu has set.
Then it removes the v1 blocks, jars, GEM links, flags and settings files, and installs v2. MENUSCREEN goes without a replacement.
M.I.B.'s Run custom script stays the install method without SSH.

## Steps

0. `v2` branch from the BACK and knob work.
1. MENUDIAG in the car: SETUP row, MENU soft key, native list screen, shell test, kill switch timing.
2. Core: registry, settings file, log, kill switch.
3. Modules: Button Remapper (JOKERBTN, TEL2ACP, knob), Touchpad Cursor (TOUCHCURSOR), Keep MMI Navigation (NAVIGNORE), Readiness Sound (READYSOUND, removed in 2.0.0-rc1). MENUSCREEN is dropped for the Debug screen.
4. Menu screens, with prompts for Update / Uninstall.
5. Installer: one `lsd.sh` block with the kill switch, v1 migration, tests against a fake unit. The card config (`menu.back_row`) waits until the core reads it.
6. Remove the GEM screens, per-patch installers, the v1 `config.txt` and per-patch jars. Update `build.sh`, `package.sh` and CI.
7. Docs: README around install, the menu, the kill switch and migration. A "write a module" section in DEVELOPMENT.md.
