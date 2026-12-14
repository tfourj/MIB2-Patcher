# JOKERBTN

Makes the steering wheel **joker (star) button** skip tracks in **Apple CarPlay** and Android Auto,
and lets you choose what the joker and the two buttons above it (**INFO** and **voice**) do.

| Star button set to "skip forward", playing | Before | After |
|---|---|---|
| CarPlay / Android Auto | Nothing | Next track |
| Media (USB, Bluetooth, SD...) | Next track | Next track |
| Radio | As before | As before |

| Button | Stock | Default after install |
|---|---|---|
| Joker (star) | Function from the MMI car settings | Same, with the CarPlay skip fix above |
| INFO | Nav announcement | Previous track |
| Voice, short press | Audi voice control | Next track |
| Voice, long press | Siri / phone voice assistant | Siri / phone voice assistant |

All other buttons work as before.

> [!WARNING]
> Tested on one car, an A6 C7 with `MHI2_ER_AU57x_K3663_1`. See [Safeguards](../../README.md#safeguards) before installing.

## Requirements

- For the CarPlay skip: the star button set to **skip forward** in the MMI car settings, and the joker set to `stock` here.
- Not together with the old MFLBTN patch, which JOKERBTN replaces. The installer stops if it is installed: run `mflbtn.sh uninstall` first.

Install it as described in the [main README](../../README.md#install). After the reboot, play something in CarPlay and press the star button. It should skip to the next track.

## Choosing the functions

| Function | Does |
|---|---|
| `stock` | What the button does without the patch (for the joker: the MMI setting, with the CarPlay skip fix) |
| `prev`, `next` | Previous / next track (or station), in CarPlay, Android Auto, media and radio |
| `mute` | Same as pressing the volume thumbwheel |
| `radio`, `media`, `phone`, `nav`, `menu` | Same as the RADIO, MEDIA, TEL, NAV and MENU keys. With TEL2ACP, `phone` opens CarPlay |
| `navinfo` | Nav announcement (joker and voice button) |
| `back` | Same as the BACK key |

- **GEM**: MIB2_Patcher → JOKERBTN → **Joker_button**, **INFO_button** or **Voice_button**, then tap a function.
- **Over SSH**: `on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh JOKERBTN set info next` (button `joker`, `info` or `voice`).

Changes work within a few seconds, no reboot needed. **Status** shows the current settings.
They are stored in `/mnt/persist/jokerbtn.conf`, kept by updates and deleted by uninstall.

- **The joker** uses the MMI's own joker setting only when it is set to `stock`. Any other function here replaces it.
- **The voice button** only changes on a short press. Holding it still starts Siri.
  While it has a function, the Audi voice control can't be started from the steering wheel. Set it back to `stock` to use it.

If the screen software ever crashes when you press one of the three buttons, set them to `stock` in the GEM and uninstall.

## How it works

**CarPlay skip.** Steering wheel buttons reach the apps as shared virtual buttons, and every app that connects to one gets the press.
CarPlay connects to prev/next but not to the joker (virtual button 15), and media and the tuner only skip their own sources.
The patched `AbstractTerminalModeHMIApplication` also connects to the joker. When the joker is set to skip forward, `JokerBtnSkipListener` presses CarPlay's own "next" button (`TERMINAL_HK_NEXT_BUTTON`, 240002).
That button only skips while CarPlay or Android Auto is playing, so media and radio behave as before.

**Joker and INFO functions.** The key panel's joker and INFO keys are turned into HMI keys by the table `KeyMap.tableDSI`, which the keyboard code reads on every press.
The patch changes those table entries to the chosen key, for example `KEY_PREV` (13). Every app then sees a real "previous" press.

**Voice.** Voice presses go to `de.audi.tghu.fwhmi.SDSManagerGUI`, which the patch replaces.
It holds a press back until the button is released. A short press becomes a press of the chosen key.
If the key panel reports a long press first, the held press goes to voice control as usual, so Siri still starts.

The settings file is read again every 2 seconds, which is why changes work without a reboot.
Full analysis: [FINDINGS.md](FINDINGS.md).
