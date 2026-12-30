# MIB2-Patcher v2 menu: findings

Unit: `MU1425` / `MHI2_ER_AU57x_K3663_1` (Audi MHI2, 2nd gen MMI)
Source analysed: `lsd.jxe` from the unit, with the tools in [`tools/jxe/`](../../tools/jxe) ([TOOLS.md](../TOOLS.md)).

## TL;DR

**Both entry points work in the car (MENUDIAG), without touching the state machines.**

- SETUP MMI (screen 110024) is a list of `SubmenuWidget` rows. A subclassed `SettingsScreenFactory` adds a MIB2-Patcher row whose knob press opens our own screen.
- On MENU (screen 1) the bottom right soft key is free. Its stock widget `skSE` is hidden on this unit, so we add our own soft key at the same place.
- Our screen comes from a new HMI bundle, like MENUSCREEN's, and reuses the stock SETUP MMI screen with its rows swapped.
- Row texts come from the screen factory (`AbstractScreenFactory.getText`), not from `HMIRegistry`, so the factory subclass answers our text IDs.

The approach follows mib2q-carplay-rgi on MHI2Q, which adds "CarPlay settings" by replacing the Connectivity `Activator` with one that returns a subclassed screen factory.

## SETUP MMI

| What | Where | Value |
|---|---|---|
| Settings HMI bundle | `de.audi.tghu.settings.hmi.Activator` | ID 11, factory `mibhigh3d.SettingsScreenFactory` |
| SETUP MMI screen | `SettingsScreenFactory.createScreen` | 110024 → `SettingsScreenBag2.mainSKSetupMain` (public static) |
| List | widget `menu` | `MenuWidgetD4` (79, 73, 607, 300), 6 visible rows, `scrollBar` and `cursorBar` children |
| Rows | 13 × `SubmenuWidget` | `setLabelId` (text ID), `setBitmaps` {8047, 8260, 8109, 8110}, `setEvent` (SM event) |

`SubmenuWidget.keyPressed` acts on the knob press (key 17): it presses the row's model, or fires its event.
A subclass that handles key 17 itself needs no event and no state machine change.
`SubmenuWidget.getText()` returns `HMIService.getText(labelId)`, and `HMIRegistry.getText` asks the bundle `labelId / 10000`.

## MENU soft keys

`SystemScreenBag1.mainGroupsWizard` (screen 1) and the MENU state 26 of `SystemSMM`:

| Corner | Widget | HMI key | Event | MENU state |
|---|---|---|---|---|
| Top left | `sKNW` (ref widget 0) | | `SK_NW` 131 | → state 35 |
| Top right (Setup MMI) | `sKNE` (ref widget 3) | | `SK_NE` 132 | → state 34 |
| Bottom left | `sKSW`, label `skSWLabelInfo` (text 804) | 10 | 1803 `MAIN_APPLICATION_WIZARD_INFO_ASIA` | guarded transition to 168 |
| Bottom right | `skSE`, no label, hidden by `evaluateMainGroupsWizardScreenSkSEVisibleCondition` | 12 | none | **no transition for `SK_SE` 134** |

`SK_SW` and `SK_SE` are only handled in state 17, which is not a parent of the MENU state.
The bottom left key belongs to the Asia info screen, so MIB2-Patcher takes the bottom right one.
A hidden soft key ignores its key, so labelling `skSE` does nothing. A second `SoftKeyWidgetD4` (587, 373, 208, 44) with listen key 12, event `SK_SE` and a label, added next to `skSE`, shows and fires `SK_SE`.
The screen's conditions only touch the widgets they were built with.
To grey it out, the soft key is disabled and its label gets the chained action of `skSWLabelInfo` (`setChainedAction(9, 1025)`), so the label follows the key's state.
The key must not be functional: `AbstractSoftKeyWidget.keyPressed` fires a functional key's event even while it is disabled.

## Speed of menu screens

Found with the v2 core's timing log in the car.

- `BACK` and `MENU` arrive as one state machine event per terminal (0 and 1). The menu acts only on the terminal it was opened on and drops the other `BACK`. Acting on both made the second one build and show the main screen on terminal 1, which took about a second.
- Building a menu screen takes 1 to 18 ms. Showing a screen the first time takes 250 to 400 ms in `showScreen`.
- `ScreenCacheImpl` keeps screens by cache behaviour: 1 (the default) keeps the last 8 per application and trims to 3 when another application shows, 0 keeps a screen until the whole cache is cleared, 2 never keeps it. Menu screens use 0.
- Reading the SD card on the HMI thread froze the screen. The menu reads versions in a background thread.

## Button remapper

Found with the core's key log (Status, Key log) and `audi.dis`.

| Key | HMI key | Source | Terminal |
|---|---|---|---|
| View left / right | 31 / 32 | 4 (steering wheel) | 1 |
| Left wheel, press / turn | key 20 / wheel 20 | 4 | 1 |
| Volume wheel, press / turn | key 21 / wheel 16 | 4 | 1 |
| Joker | 50 | 4 | 1 |
| RADIO, MEDIA, TEL, NAV | 1, 2, 4, 5 | 1 (console) | 0 |
| BACK, MENU | 15, 59 | 1 | 0 |
| CAR, skip back, skip forward | 7, 13, 14 (key names only, not seen yet) | 1 | 0 |

- `KbdListener.updateKey` puts steering wheel keys on terminal 1 when the cluster uses Kombi protocol 1 (`KeyMap.kbdID2termID`), and console keys on terminal 0.
- RADIO, MEDIA, MENU, BACK and the other console keys act through the hard key buttons of `ApplicationManagerGUI`, which only the main screen's window (terminal 0) has. A remapped console key must be sent on terminal 0. Mute works on either.
- Previous and next must be sent on terminal 0 too, also from a steering wheel button. The radio's `DefaultButtonHandler.handleHkPrevHkNext` drops them when `TunerStatus.getPowerState(terminal)` is 2 (off), and `PowerManager` only has power states for terminals 0, 3 and 4, so terminal 1 stays off. Media and CarPlay don't check the terminal. Works in the car since 2.0.0-rc3.
- The remapper runs in the HMI event filter. It drops the original press and release and posts a `KeyEvent` or `WheelButtonEvent` the way `KbdListener` does. No firmware class is replaced.
- Swapping the volume and left wheels, and reversing either one, works in the car by posting a `WheelButtonEvent` with the other wheel number or direction.
- The cluster reads the view buttons itself: it still changes screens while the MMI is off. Only the MMI's copy of a key can be remapped.
- CarPlay gets knob turns from the encoder (`TerminalModeDSIKeyEventsController.updateRotary` → `DSICarplay.postRotaryEvent`), not from HMI wheel events. Reversing the knob in CarPlay needs the [CarPlay hook](#carplay-hook).
- There is no play/pause key. `KeyEvent` has no such key code, and `TerminalModeDSIKeyEventsController.getKeyId` only sends the knob, BACK, the joystick and the touchpad soft keys to CarPlay.
- Sending `BUTTON_PLAY_PAUSE` (15) to the iPhone did nothing in the car. The firmware's own media keys send `BUTTON_PLAY` (19) and `BUTTON_PAUSE` (18) instead (`CarplayDSIController.mapButtonId`). Play / Pause now picks one from the playback state the iPhone last sent (`DSICarplayListener.updatePlaybackState`), which the core's CarPlay hook reads by wrapping the firmware's listener. Works in the car.
- Answer / hang up call (not car-tested): stock never subscribes to the iPhone's call state (`ATTR_CALLSTATE` 8, found by mib-cluster-map on K3663), so `DSICarplayLoggingDecorator` adds that subscription for the firmware's listener, and `CarPlayListener` keeps the state and does not pass it on (it does if the firmware subscribes to 8 itself). The function presses HMI button model 240020 (the stock steering wheel phone key, which sends CarPlay's FLASH_CALL) by reflection, as mib-cluster-map does. A ringing call can't be refused this way (that needs `BUTTON_END_CALL` 14).

## Touchpad cursor

The v1 TOUCHCURSOR findings ([docs/TOUCHCURSOR/FINDINGS.md](../TOUCHCURSOR/FINDINGS.md)) still hold. What the port to the core found:

- The C7 pad has only reported one finger so far. The firmware knows two finger gestures: `KbdListener.updateGesture` turns press 2 into `TOUCH_PAD_MOVED_ABS` (10911) and drag 2 into `TOUCH_PAD_SCROLL` (10913), and drops zoom and rotate. In a car test with two finger slides (2026-12-25, mode 6) none arrived; the core logs them as `touchpad: multi touch event`. Whether the pad sends zoom is unknown. `TouchEvent` has only x, y and a finger ID, and `KbdListener.updateGesture2` drops the extra gesture values. In map panning mode moves come as relative steps. So mib2q-carplay-rgi's two-finger swipe and pinch, built for the B9 pad with absolute positions, can't work here. Its single-finger pointer, knob click and drag, timings and ring do.
- The pad is beside the knob, not on top of it, so rgi's pre-press rewind and post-release guard (which undo the finger squish of pressing the pad) are left out.
- The knob reaches CarPlay as `postButtonEvent(BUTTON_SELECT)` and `postRotaryEvent`, so the core's CarPlay hook takes the knob for clicks and drags.
- v1 TOUCHCURSOR replaced `DSICarplaySafeProxy`, so with both installed both cursors would see the knob. The installer removes v1 first.
- The event filter sees events when they are queued, on the thread that posts them. The cursor decides there whether to swallow an event and does its work in a posted `RunnableEvent` on the HMI thread.
- `Path.appendEllipse(cx, cy, width, height)` takes the centre (`WizardWidgetD4.initializePaths`).
- Tested in the car: the ring cursor works, and so does the MMI knob reverse.
- Android Auto shows on the same screen 240000 and has its own touchscreen support. `AndroidAuto2DSIManager.startService` sets `ServiceConfiguration.touchscreenAvailable` from `hasTouchscreen()`, which is false here, with an 800x480 display. The firmware sends a touchscreen's touches as `DSIAndroidAuto2.postTouchEvent(1, {TouchEvent(x, y, 0)}, action, 0)`, action 0 down, 1 up, 2 moved. The knob press is button 23 (`BUTTON_DPAD_CENTER`). `DSIAndroidAuto2LoggingDecorator` hooks this, the same way in K3663 and K3341, and logs `android auto:` lines to `hmi.log`. Moving and tapping work in the car on K3663; the knob click and drag are not tested.
- `TOUCH_PAD_PRESSED` has the position on the pad, 0 to 255 with 0 at the top left. 1 of 92 logged presses started right of 200, so Scroll at right edge uses that strip.
- The ring's texture is alpha-only (format 3), so rgi's dark keyline came out as a light haze around the ring. It was removed.
- Each line in `hmi.log` takes 20 to 35 ms, more as the file grows. With Key log on, every finger move was logged, which made the ring stutter. The key log now leaves finger moves out.

## CarPlay hook

- K3663 hands every CarPlay call through `DSICarplaySafeProxy`, which v1 TOUCHCURSOR replaced. K3341 (MU1426) has no such class: `CarplayDSILifecycleController` calls the `DSICarplay` service directly.
- In both, the terminal mode app's `ServiceManagerImpl.getService` wraps the service in `DSICarplayLoggingDecorator` (`TerminalModeLoggingDecoratorFactory`) every time it hands it out, and the class is the same apart from its log names. So the core replaces that class instead, in both trains. It passes every call on without the trace log.
- The firmware listener is registered through the decorator too (`setNotification`), which is where the core wraps it in `CarPlayListener`.
- When dio_manager stops, the controller only swaps in `NullDSICarplay`, with no call that passes the decorator. `CarPlaySession` listens for the `DSICarplay` service unregistering in the OSGi framework instead.

## K3341

- `MHI2_US_AU57x_K3341_1` (MU1426) has an older HMI build (`CLU6_MMX2_AU_NAR_G11_070PROD`, K3663 has `CLU7_..._302PROD`). Its `lsd.jxe` came from a firmware update package, unpacked from `MMX2/mifs-stage2`.
- Every id the core hardcodes, the reflected cluster methods and the replaced Activators are the same.
- `AbstractTerminalModeHMIApplication` differs: its log ids, and `screenVisible` / `screenHidden` tell the action proxy (`AP_METHOD_HMI_ACTIVATED` / `DEACTIVATED`) when the CarPlay screen shows and hides. The K3341 train has its own rebuild with the joker change.
- The sound menu (screen 100038, `toneMainWizardC7PA`) greys out bass, treble, balance and the other sound settings while CarPlay plays: the audio context (model 8) is media and the MMI's media player has no source (model 20000 is -1). K3663 keeps them enabled while `ACTIVE_SMARTPHONE_ENTERTAINMENT_CHOICE` (1123) is above 0. K3341 sets 1123 too but its sound menu doesn't read it, so the K3341 train replaces the Tone `Activator` and adds K3663's check in `Mib2PatcherToneFactory`. Always on, no menu switch. Not tested in a car.

## Keep MMI Navigation and Readiness Sound

- The iPhone's app states only reach the HMI through `DSICarplayListener.updateMode` and `responseModeChange`, which the core's CarPlay hook already wraps. Keep MMI Navigation hands the firmware copies with app state and owner 0 there, so no firmware class is replaced and the switch works without a reboot. The app states the HMI sends back (`responseUpdateMode`) are left alone, as v1's getters only changed what the HMI reads.
- While the v1 NAVIGNORE jar is installed, its `AppState` hides the app states anyway, so the module's switch only shows its effect after v1 is removed.
- Readiness Sound keeps v1's replaced `WelcomeSound$AudioPowerEventListener` and `WelcomeSound$AppAudioListener`. Settings load lazily from `settings.conf`, so the module check works at MMI start, before the menu.
- The adaptation (SysConst 121) is only read through `AudioEnv.isWelcomeSoundEnabled()`, by `ATIPAudioManager.<init>` and `AudioActivator.registerAndTrackOtherServices` at MMI start. `AudioEnv` is small (15 pass-through methods), so the core replaces it 1:1 and only changes that method.
- In the car, with the adaptation off, the module turned the sound on and the Java side did all of it: volume 12, connection 48 faded in, `WelcomeSoundPlayer.play()` sent tone 10 in mode 0 to the real wave player. Nothing was heard. The connection closed 10 s after the request, the length of `WelcomeSound`'s auto release timer, so the wave player never reported the tone finished. The replaced `WelcomeSoundPlayer` and `WavePlayerLog` now log the states the wave player reports, to tell whether the native player refuses the tone.
- Second try: the wave player reported no state at all for the tone, neither playing nor an error. `WavePlayerMaster` reports states only through the client's listener, so the request either never reached the native player (no `DSIWavePlayer`, or `canPlay` queued it) or the native player never answered. `WavePlayerLog.dump` now logs the master's private state by reflection around the request.
- Third try: the ring tone `WavePlayerMaster` had no `DSIWavePlayer` (`dsiWavePlayer=null`) before, at and 5 s after the request, so `callDSIaudioTrigger` dropped the tone. `WavePlayerActivator.start` asks for the native player with no adaptation check, so it is timing: the MMI started with the ignition on and the try came before the native player connected. `ReadySound` now keeps trying until the master has a `DSIWavePlayer`.
- Fourth try: the sound played, with the adaptation off. The native wave player connected between 14 and 17 s after MMI start, and the tone went out at the next 3 s try (20.5 s), after the radio had started. The wave player reported state 0 (playing) and later 2. While it isn't connected, the retry now checks every 500 ms and plays at once.
- Cold start: the MMI started with the ignition off and the ignition came on 2 to 6 s later. The firmware's own `updateClamp15` played at once, with `dsiWavePlayer=null` again, and the player connected about 1 s later. The heartbeat connection faded in, so the retry counted it as played and stopped, and `WelcomeSound`'s 59 s `replayTimer` blocked replays anyway. `WelcomeSoundPlayer` now holds a tone for up to 8 s until the native player connects (the connection's `autoReleaseTimer` keeps it open 10 s); if it doesn't, the retry starts again after the replay lock.
- Removed in 2.0.0-rc1. Cold starts with rc1 still logged the tone going out and the wave player playing it (state 0, then 2), with nothing heard.

## Menu overlay

- The stock popup background (`DecoratorWidget` 0,0,800,480, bitmap 8227, decorator type 1, as `BluetoothScreenBag3` popups have it) draws nothing on the menu screens: the overlay was transparent in the car.
- `DecoratorWidget.render` draws whatever `getCurrentBitmap()` returns into its own composite, in its place among the screen's widgets. `OverlayPanel` overrides it with a texture drawn by `Graphics2D`, like the cursor ring.
- A `DecoratorWidget` without a modulate colour came out see-through. `setModulateColor(-1)` draws the texture as it is, as PromptScreen does for its busy icon.
- `setY` and `setBounds` only change the fields, not where the widget's composite was already drawn. The overlay uses labels in fixed places instead of moving one.
- The box and its centring work in the car.
- `HWGManager.getTexture(format, width, height)` takes a `Bitmap` format: 1 RGBA, 2 RGB, 3 ALPHA. ALPHA keeps only the alpha, so the box first drawn in format 3 (as the cursor ring is) came out see-through. The box now uses RGBA, like the nav tooltip frame.
- Colours for `SolidPaint` are ARGB (`WizardWidgetD4.renderHighlighBorderDebug` uses 0xFFFF0000).
- Order on screen comes from the widget depth: lower draws in front (the touchpad ring uses `Integer.MIN_VALUE` for the very front). New widgets are not at 0: `LabelWidget` starts at 50 and `DecoratorWidget` at 100. Stock popups put their background at 500, behind text at 50. The overlay puts its box at 1, in front of the list rows, and its text and icon at 0, in front of the box.

## Running commands from the menu

MENUSCREEN already runs shell commands from the HMI (`Runtime.exec`, Restart CarPlay), and the GEM scripts run `on -f rcc patcher.sh ...`.
So Update and Uninstall in the menu can call the existing `patcher.sh` on the RCC.
The MENUDIAG shell test confirms `on -f rcc` works from the HMI. The SD card is mounted on the MMX only (`/fs/sda0`), so RCC commands reach it as `/net/mmx/fs/sda0`.

- `cp` of a new jar over `MIB2PATCHER.jar` while the HMI runs broke the menu: the update finished (exit code 0), but the
  screen stayed on "Running update..." because the classes it needed next were read from the changed file. With the
  same jar installed again it worked. A copy renamed over the jar leaves the HMI reading the old file.
- Started from the HMI, `printf` and `tr` failed with "cannot execute". M.I.B.'s GEM scripts `unset LD_PRELOAD`.
- `on -f rcc /usr/apps/mib2_ioc_flash reboot` (M.I.B.'s MHI2 reboot) switched the MMI off and it did not come back on its
  own. The firmware restarts itself with `IPowerManager.rebootSystem` (`PowerDSIHandler` →
  `DSIPowerManagement.rebootSystem`), as the red engineering menu's import does (`ImportPopup$RebootTimerListener`).

## Diagnostic

MENUDIAG in [`source/MIB2PATCHER/diag/`](../../source/MIB2PATCHER/diag) tests all of this.
It replaces the Settings and System `Activator`s, and is not one of the patches.

- SETUP MMI gets a **MIB2-Patcher** row at the end of the list.
- MENU gets a **MIB2-Patcher** label on the bottom right soft key, and the key opens the screen.
- The screen is the stock SETUP MMI screen with its rows swapped for a press counter, a toggle, a shell test and Close.
- Every key and wheel event goes to the log with its key code, source and direction, for the button remapper rows.
- `lsd.sh` logs the SD and USB mount points over the first minute after the HMI starts, and skips the jar when an SD card or USB stick has `mib2-patcher.disable` (the v2 kill switch).

Build (JDK 8, also runs `checkrefs.py` when `build/fw/lsd.jxe` exists):

```bash
JAVA_HOME=/path/to/jdk8 source/MIB2PATCHER/diag/build.sh
```

Install over SSH: copy `build/MENUDIAG.jar`, `build/MENUDIAG.jar.sha1` and `menudiag.sh` to `/mnt/persist/menudiag/` on the unit, then:

```sh
sh /mnt/persist/menudiag/menudiag.sh install
```

Reboot the MMI. The `lsd.sh` block has the same boot guard as TOUCHDIAG.

Test:
1. Open SETUP MMI, scroll to the end, select **MIB2-Patcher**. Press the counter and the toggle rows, then BACK.
2. Open MENU, check the bottom right label, press the bottom right key. BACK and MENU should close the screen.
3. Select **Shell test** and read `/mnt/persist/menudiag_exec.txt`.
4. Put an empty `mib2-patcher.disable` on the SD card in SD1 and reboot. `/mnt/persist/menudiag_killswitch.txt` should appear and the row should be gone. Remove the file and reboot.
5. Press every steering wheel and console key once and turn both thumbwheels and the knob both ways.
6. Copy `/mnt/persist/menudiag.log` and `/mnt/persist/menudiag_boot.txt`.

Remove it with `sh /mnt/persist/menudiag/menudiag.sh uninstall`, reboot the MMI, then delete `/mnt/persist/menudiag`.

## Car results

| Test | Result |
|---|---|
| SETUP MMI row | Shows at the end of the list and opens the screen |
| MENU soft key | Works with our own soft key, also before SETUP MMI was opened (the Settings activator creates its factory on demand) |
| Screen rows | Show text once the factory answers our text IDs. The knob press reaches the rows, BACK and MENU close the screen |
| Shell test | `on -f rcc` runs. Plain `/bin/echo` and `date` do not exist |
| SD card at boot | Not mounted when `lsd.sh` starts the HMI, mounted within 5 s |
| Option list | A `ComboBoxWidget` with its own choice model opens its list, scrolls with the knob and shows the picked option |
| Long option list | A `ComboBoxWidget` list with 11 values turned the screen black. Stock lists have at most 6, so options open a list screen instead |
| Early boot | The Settings bundle starts about 50 s after the HMI. Until then the screen cannot be built, so the soft key is disabled and looks greyed out like the stock ones |

The kill switch therefore cannot only check in `lsd.sh`: it has to wait a few seconds for the card, or the core checks again once the card is mounted.

## Menu rows

- A checkbox changed only after the list scrolled. The rows consumed the knob press with `KeyEvent.consume(false)`, and the flag is `repaintNeeded`, so the screen didn't repaint. `CheckRow` and `Row` now pass `true`.
- The MMI reboot combo (MENU 59, knob 17 and the top right button 11 held) reaches the focused row as a knob press with no release. It switched "Turn on the sound" off on two reboots in a row. `CheckRow` and `Row` now act on the knob release.
- Most settings writes to `/mnt/persist` took about 0.1 s, but one took 2.7 s while the menu waited. Settings now save on a background thread.

## Clock and screenshots

From `audi.dis`, not tried in the car yet.

- The unit's own clock (`System.currentTimeMillis`) is not set, so log folders named from it got a wrong date.
  The date the MMI shows is `framework.getSysApp().getClock().getMetric()`, a `DateMetric` whose `getDate()` gives it.
  The firmware's screenshot names take it the same way (`ComboKeyDetector.getScreenshotName`). Save logs uses it.
- `ComboKeyDetector` in `KbdListener` watches two-key combos. Holding the top left soft key (`KEY_SK_NW`, 9) and then
  the bottom right one (`KEY_SK_SE`, 12) for 2.5 s saves a screenshot (`ScreenShotManager.doScreenShot`) as
  `Screen_<number>...png`, with the MMI's date and time and the unit's time, in the first of `/fs/sda0`, `/fs/sdb0`, `/fs/usb0`, `/fs/usb1` and `/tmp` that
  exists (`screenshot.dirs`). It works on production builds too.
- `ScreenShotManager.doScreenShot` saves with `HMIService.takeScreenshot(terminal, path)` to `ErrorDumpDir`, which lsd.sh
  sets to `$LOGFILES_DIR/` (fallback `/mnt/ota/system/logs`), then shows popup 0 of bundle 1 with system choice 85 at 3.

## Not verified

- Whether rows repaint right after a press with `consume(true)`.
