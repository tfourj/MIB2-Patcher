# TOUCHCURSOR

Turns the **MMI touchpad** into a **cursor for Apple CarPlay**.

| You do | Before | After |
|---|---|---|
| Drag a finger on the touchpad in CarPlay | The focus jumps from item to item, like turning the knob | A cursor (small white square) follows the finger |
| Tap the touchpad | Nothing | CarPlay gets a touch where the cursor is, like tapping a touchscreen |
| Leave the touchpad alone for 5 seconds | | The cursor hides. The next touch shows it again where it was |
| Turn or press the knob | Moves the focus, selects | The same, or turned the other way round (see below) |

Outside CarPlay the touchpad works as stock.

> [!WARNING]
> Tested on one car, an A6 C7 with `MHI2_ER_AU57x_K3663_1`. See [Safeguards](../../README.md#safeguards) before installing.

## Requirements

- An MMI with the touchpad. Only tested with CarPlay, Android Auto isn't covered.

Install it as described in the [main README](../../README.md#install).
Install also removes the TOUCHDIAG diagnostic from [FINDINGS.md](FINDINGS.md) if it is on the unit, because it replaces the same classes.

If drawing the cursor fails, the patch stops drawing it until the next start, and taps still work. Errors go to `/mnt/persist/touchcursor.log`.

## Reversing the knob

The knob can move the other way round in CarPlay. The rest of the MMI is unchanged.

- **GEM**: MIB2_Patcher → TOUCHCURSOR → **Knob in CarPlay: reversed** or **Knob in CarPlay: stock**.
- **Over SSH**: `on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh TOUCHCURSOR knob reverse` (or `knob stock`).

Changes work within a few seconds, no reboot needed. **Status** shows the setting.
It is stored as `/mnt/persist/touchcursor_knob_reverse`, kept by updates and deleted by uninstall.

## How it works

Stock, CarPlay is told the car has a knob and a touchpad, but the HMI never sends the iPhone the touchpad positions.
On the CarPlay screen the keypanel turns swipes into knob ticks and edge presses into left, right, up and down.

- `DSICarplaySafeProxy.startService` adds `INPUTFEATURE_HIGHFIDELITYTOUCH`, so `dio_manager` also registers a touchscreen with the iPhone.
- `ATIPEvent.dispatch()`, which every HMI event goes through, hands touchpad and key events to `TouchCursor` first.
- On the first touchpad press on the CarPlay screen, the keypanel is switched to the map's panning mode (6), which reports finger moves.
- The finger moves move the cursor, which the HMI draws in front of the CarPlay video. A tap is sent to the iPhone as a touchscreen press and release at the cursor.
- The touchpad's own keys and the joystick event of an edge press are swallowed, so the CarPlay focus doesn't move as well.
- With the knob reversed, `DSICarplaySafeProxy.postRotaryEvent` sends the iPhone each knob tick with the opposite sign.

More in [FINDINGS.md](FINDINGS.md).
