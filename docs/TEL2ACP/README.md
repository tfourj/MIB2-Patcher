# TEL2ACP

Makes the **TEL** key open **Apple CarPlay** (or Android Auto).

| You press | Before | After |
|---|---|---|
| TEL | Phone menu | CarPlay, with the TEL key lit |
| TEL while CarPlay is on screen | Phone menu | Depends on the [TEL mode](#tel-modes), phone menu by default |
| NAV, RADIO, MEDIA while CarPlay is on screen | Their own menu | CarPlay Maps, Music, Now Playing when turned on in [CarPlay keys](#carplay-keys) |

All other buttons work as before. The TEL light only follows CarPlay when TEL opened it, not when CarPlay is opened from MENU or by the phone.

> [!WARNING]
> Tested on one car, an A6 C7 with `MHI2_ER_AU57x_K3663_1`. See [Safeguards](../../README.md#safeguards) before installing.

Install it as described in the [main README](../../README.md#install). After the reboot, press TEL. CarPlay should open.

## TEL modes

The mode sets what TEL does while CarPlay is already on screen:

| GEM button | Command | TEL while CarPlay is on screen |
|---|---|---|
| Mode: TEL / CarPlay (default) | `mode-tel` | Phone menu |
| Mode: CarPlay only | `mode-carplay` | Nothing |
| Mode: CarPlay / CarPlay Custom | `mode-custom` | The CarPlay Custom screen on the iPhone |

CarPlay Custom is set in MIB2_Patcher → TEL2ACP → **Set_CarPlay_Custom**:

| GEM button | Command | Opens in CarPlay |
|---|---|---|
| Phone (default) | `custom-phone` | Phone app |
| Home | `custom-home` | Home screen |
| Maps | `custom-maps` | Maps app |
| Music | `custom-music` | Music app |
| Now Playing | `custom-nowplaying` | Now Playing screen |

In the CarPlay Custom mode, TEL opens the phone menu instead when Android Auto is on screen or no CarPlay phone is connected.

## CarPlay keys

NAV, RADIO and MEDIA can open a CarPlay screen while CarPlay is on screen. Each is turned on by itself in MIB2_Patcher → TEL2ACP → **Set_CarPlay_Keys**, all are off by default:

| Key | Command | Opens in CarPlay |
|---|---|---|
| NAV | `nav-on` | Maps app |
| RADIO | `radio-on` | Music app |
| MEDIA | `media-on` | Now Playing screen |

`nav-off`, `radio-off` and `media-off` turn a key back to its own menu.
When CarPlay isn't on screen, Android Auto is on screen or no CarPlay phone is connected, the keys open their own menu as before.

## Changing the settings

Use the GEM buttons, or the commands over SSH or in `mod/command.sh`:

```sh
on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh TEL2ACP mode-custom
on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh TEL2ACP custom-music
```

Changes apply from the next key press, no reboot needed. **Status** shows the current settings.
The GEM buttons show an `[x]` in front of the selected ones after the GEM is closed and opened again.

The settings are files in `/mnt/persist`: `tel2acp_mode`, `tel2acp_custom` and `tel2acp_key_nav`, `_radio`, `_media`. No file means the default.
The 1.1.0 `mode-phone` setting carries over as CarPlay / CarPlay Custom with Phone.

If the screen software ever crashes when you press TEL, stop using TEL and uninstall from the GEM.

## How it works

Every hard key goes through `de.audi.tghu.fwhmi.appmgr.HardKeyManager.triggerKeyEvent()`. TEL normally fires the state-machine event `HK_TEL` (103).
The patched class fires `SWITCH_TO_TERMINAL_MODE` (1903) instead. The firmware already uses that event when a connected phone takes over the screen.
If a CarPlay screen (240000–240009) is already showing, the [TEL mode](#tel-modes) decides:
`HK_TEL` as before, nothing, or `DSICarplay.requestUI(...)`, which asks the iPhone to show the CarPlay Custom screen.
The [CarPlay keys](#carplay-keys) send the same `requestUI(...)` for NAV, RADIO and MEDIA instead of their own events.
After opening CarPlay it lights the TEL key through `KbdService.setHKIlluminationExclusive`, the same call the phone screen uses.

To check whether TEL2ACP fits another firmware, run [`compat.py`](../TOOLS.md#compatpy) on that unit's `lsd.jxe`.
Full analysis: [FINDINGS.md](FINDINGS.md).
