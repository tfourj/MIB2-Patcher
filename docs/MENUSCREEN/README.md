# MENUSCREEN

Adds a **Custom** tile to the **MENU** screen that opens a screen with three buttons.

| Button | Does |
|---|---|
| Open GEM | Opens the green engineering menu, like holding SETUP + CAR |
| Open REM | Opens the red engineering menu, like holding BACK + the upper left soft key |
| Restart CarPlay | Switches the USB power of the media connector off for 3 seconds and back on, the same as unplugging the phone. For when CarPlay lags |

Turn the knob to choose a button and press it to start. A line under the buttons says what happened. **BACK** or **MENU** goes back to the main menu.
To see roughly how it looks, open [preview/menuscreen-preview.html](preview/menuscreen-preview.html) in a browser. It also builds the settings file.

> [!WARNING]
> Tested on one car, an A6 C7 with `MHI2_ER_AU57x_K3663_1`. It replaces the class that draws the MENU and CAR tiles, so if something is wrong, those menus may not open.
> GEM still opens and can uninstall it. See [Safeguards](../../README.md#safeguards) before installing.

Install it as described in the [main README](../../README.md#install). After the reboot, open MENU and select the **Custom** tile.

## Settings

**Slot.** The MMI has no free slot for a new tile, so the patch reuses one that is hidden on European cars. The tile keeps that tile's icon.

| Slot | Tile it reuses | Use it when |
|---|---|---|
| `online` (default) | Audi connect | always; the ring keeps its 8 tiles |
| `breakdown` | Breakdown call (China only) | not recommended: a 9th tile breaks the 3D ring layout on an A6 C7 |
| `off` | none | you want the stock MENU back without uninstalling |

Pick it in the GEM screen, or over SSH with `patcher.sh MENUSCREEN slot off`. It works the next time MENU opens.

**Texts.** Edit `/mnt/persist/menuscreen.conf` over SSH to rename the tile or the screen title.
The tile changes the next time MENU opens, the title probably only after a reboot, because the HMI caches built screens.

```text
slot=online
tile=Custom
title=MENUSCREEN
```

## Testing it

1. Open MENU. The **Custom** tile should be there and the other tiles look as before.
2. Select it. The screen shows the title and the three buttons, with **Restart CarPlay** selected. The knob moves the `>` mark.
3. Press **Open GEM** and **Open REM**. Each should open its menu. If a menu doesn't open with its key combination either, it won't open from here.
4. With CarPlay running, press **Restart CarPlay**. CarPlay should go away and come back within about 20 seconds.
5. Press BACK, then MENU, then a hard key like NAV. Each should leave the screen.
6. Open the CAR menu and check it still works (it uses the same tile class).

The patch logs each step to `/mnt/persist/menuscreen.log` (see [Logs](../../README.md#logs)). Please send the logs and a photo of the screen, whatever happens.

## How it works

`ButtonWidget3D` is the firmware's class for the 3D menu tiles. The patch replaces it with a copy that behaves the same, plus a hook for one tile.
That tile stays visible, shows its own text and, when pressed, opens the screen instead of firing its usual state machine event.
If the hook fails, the press does nothing and the error goes to the log. It never falls back to the reused tile's action, so the Breakdown call slot can't start a call.

The screen comes from a new HMI bundle, registered at runtime through the firmware's own OSGi registry, the same way the firmware's apps register theirs.
It takes a free bundle ID from 26 to 31 (screen 260000 to 310000), because the registry only looks bundles up in an array sized at startup for IDs up to 31.
It is built like the firmware's simple message screen and shown with the same call the state machine uses. The state machine stays in the MENU state while it shows.

The screen handles the knob itself. BACK and MENU need help: the MENU state has no BACK transition, and its MENU transition goes back into the same state, which the state machine doesn't redraw.
So BACK on the screen, and a filter in the HMI event queue for MENU, ask the state machine to show its current screen again, the way the firmware does when a popup closes.

The buttons do what the firmware already does:

- **Open GEM** starts the `AppDevelopment` bundle and sends the `KEY_SET_CAR` key, as the firmware's `ComboKeyDetector` does for SETUP + CAR.
- **Open REM** fires `HK_SETUP_RETURN` on the System state machine, the event the red menu key combination ends up as.
- **Restart CarPlay** runs the firmware's `/etc/scripts/disable_usb_pwr_0.sh`, waits 3 seconds and runs `enable_usb_pwr_0.sh`, on a background thread.
  Presses within 15 seconds of a restart are ignored.

Full analysis: [FINDINGS.md](FINDINGS.md).
