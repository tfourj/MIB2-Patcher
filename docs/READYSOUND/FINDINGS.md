# Vehicle readiness sound without CarPlay: findings

Unit: `MU1425` / `MHI2_ER_AU57x_K3663_1` (Audi MHI2)
Source analysed: `MU1425-lsd.jxe` from an M.I.B. backup
Reported in [MIB2-Patcher#3](https://github.com/tfourj/MIB2-Patcher/issues/3): with Vehicle Readiness Sound on, the sound only played when CarPlay connected.

## TL;DR

The readiness sound is `de.audi.tghu.audio.earlyapp.WelcomeSound`. It plays on an ignition off to on change only, assumes the ignition is on at start, and drops a request that isn't ready within 3 seconds.
READYSOUND replaces its two listener classes so the ignition changes also arm a retry that keeps asking `WelcomeSound` to play until the sound starts.

## The adaptation

| Step | Where |
|---|---|
| Adaptation | `Adaptation.getVehicleReadinessSound()` |
| SysConst | `SysConstManager.setWelcomeSoundFlag` writes it to `SysConst` 121 (`EOLFLAG_WELCOME_SOUND_INDEX`) |
| Check | `FrameworkAccess.isWelcomeSoundEnabled()`: `SysConst` 121 == 1 |

With the flag off, `ATIPAudioManager` doesn't add `WelcomeSound`'s audio listener and `AudioActivator` doesn't register its power listener, so nothing below runs.
`TerminalModeFrameworkAccess.isWelcomeSoundEnabled` exists, but nothing in the jxe calls it.

## WelcomeSound

| Member | What it does |
|---|---|
| `clampStatus` | Starts `true` |
| `updateClamp15(on)` | Plays only if `on` and `clampStatus` was off |
| `playWelcomeSound()` | Checks, in order: replay lock (59 s timer), audio management available, volume above its minimum, wave player registered. If one fails, it starts a 3 s delay timer and requests connection 48 |
| `replay(reason)` | Plays again only while the 3 s delay timer runs. Called on AM available, volume update and wave player registration |
| delay timer fires | Releases connection 48. The request is gone |
| `state(int)` | Wave player listener. Releases connection 48 when the tone ends |

`WelcomeSound$AppAudioListener` is the audio listener:

| Callback | What it does |
|---|---|
| `updateVolume(conn, _, vol)` | For connection 48 or 82 (`VOLUME_MENU_HEARTBEAT`): stores the volume and calls `replay("volume update")` |
| `updateSpecialRange(82, _, min, _)` | Stores the minimum volume |
| `updateAMAvailable(b)` | Stores it and calls `replay("AM available")` |
| `updateConnStatus(48, 2, _)` | `CONN_STARTED`: fades to connection 48 if the delay timer isn't running |
| `updateConnStatus(48, 0, _)` | `CONN_FADEDIN`: `WelcomeSoundPlayer.play()`, which calls `RingTonePlayer.playTone(0, 10)`. 10 is `DSIWavePlayer.TONEID_HEARTBEAT` |

`WelcomeSound$AudioPowerEventListener.updateClampState(s, 15, x, 50)` calls `updateClamp15(15)`.
`PowerFSM.addListener` calls it once with the current clamps when the listener registers, then `notifyListenersOnClampStateChange` on each change.

## Why it stays silent

- **MMI starts with the ignition on.** The first clamp update says on, `clampStatus` is already on, so nothing plays.
- **Audio not ready.** At an ignition change while the MMI is still starting, the request waits 3 s for AM available, a volume and the wave player, then is released.
- **Volume at its minimum.** `playWelcomeSound` treats it as off once a volume was reported.

What makes it play when CarPlay connects wasn't found in the jxe. Nothing in the CarPlay code calls `WelcomeSound` or requests connection 48. It may come from outside the HMI.

## The patch

Replacing `WelcomeSound` itself would mean rebuilding every synthetic `access$` method its inner classes use.
The two listener classes are small and are only reached through constructors `WelcomeSound` calls, so they are replaced instead, as top-level classes with the inner class names:

- `WelcomeSound$AudioPowerEventListener`: same as the original, then `ReadySound.clampChanged`.
- `WelcomeSound$AppAudioListener`: same as the original through the same `access$` methods, plus calls that tell `ReadySound` the volume, AM availability and connection 48 status.
  It keeps the synthetic constructor `<init>(WelcomeSound, WelcomeSound$1)` that `WelcomeSound` calls.
- `ReadySound` (new): on the first clamp update with the ignition on, or an off to on change, it calls `playWelcomeSound()` every 3 s on an `atip` timer.
  It stops when connection 48 fades in, the ignition goes off, or after 40 tries. Every step goes to `/mnt/persist/readysound.log`.

`checkrefs.py` passes: both replaced classes keep every original field and method.

## Open questions

- Not tested on the car.
- Whether the first clamp update comes early enough in the start for "MMI starts with the ignition on". If not, the patch plays at the next ignition on only.
- Whether the readiness sound volume shows in the MMI sound settings when the adaptation was off from the factory.
  The settings have one (`HeartbeatVolumeRange`, with a `WelcomeSoundSamplePlayer`, `SMEventTone.TONE_WELCOME_VOL`).
