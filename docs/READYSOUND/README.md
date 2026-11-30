# READYSOUND

Plays the **vehicle readiness sound** (the heartbeat) when the ignition goes on or the MMI starts with the ignition on, not only when CarPlay connects.

| You do | Before | After |
|---|---|---|
| Ignition on while the MMI is still starting | Usually silent: the firmware gives up after 3 seconds if the audio isn't ready | Plays once the audio is ready, within 2 minutes |
| MMI starts with the ignition already on | Silent: the firmware only plays on an ignition off to on change | Plays once the audio is ready |
| Engine restart without the ignition going off | Silent | Silent |

> [!WARNING]
> **Not tested on a car yet.** It replaces two classes of the audio management that load at every MMI start.
> See [Safeguards](../../README.md#safeguards) before installing.

## Requirements

- **Vehicle Readiness Sound** turned on, for example in M.I.B. (Coming & Leaving Sounds). Without it the firmware never loads the patched classes.

Install it as described in the [main README](../../README.md#install).

## Testing it

1. Reboot the MMI with the ignition on. The sound should play once the MMI has started.
2. Switch the ignition off and on again. It should play again.
3. Run **Status**. It shows the last lines of `/mnt/persist/readysound.log`: every ignition change, the volume the firmware reports, each retry and when the sound starts.

If it stays silent and the log says the volume is at its minimum, raise the readiness sound volume in the MMI sound settings. The firmware treats the minimum as off.
Please send the logs (see [Logs](../../README.md#logs)), whatever happens.

## How it works

The readiness sound is the firmware's `WelcomeSound` in the audio management. It plays tone 10 (`TONEID_HEARTBEAT`) on audio connection 48 (`HEARTBEAT`).
It only plays when the ignition changes from off to on, and it starts as if the ignition were on, so an MMI that starts with the ignition on never plays it.
When the audio management, the wave player or the volume isn't ready yet, it waits 3 seconds and then drops the request.

The patch replaces `WelcomeSound`'s two listener classes and keeps `WelcomeSound` itself.
On every ignition on, and when the MMI starts with the ignition on, it asks `WelcomeSound` to play every 3 seconds until the sound starts, the ignition goes off or 2 minutes pass.
`WelcomeSound`'s own 59 second replay lock keeps the extra requests from playing it twice. Errors in the patch's own code go to its log and never stop the audio management.
Everything else, including the CarPlay case, works as before. More in [FINDINGS.md](FINDINGS.md).
