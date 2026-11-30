# READYSOUND

Plays the **vehicle readiness sound** (the heartbeat) on an Audi MHI2 when the ignition goes on or the MMI starts with the ignition on, not only when CarPlay connects. Packaged as an add-on for the M.I.B. (More Incredible Bash) SD card.

| You do | Before | After |
|---|---|---|
| Ignition on while the MMI is still starting | Usually silent: the firmware gives up after 3 seconds if the audio isn't ready | Plays once the audio is ready, within 2 minutes |
| MMI starts with the ignition already on | Silent: the firmware only plays on an ignition off to on change | Plays once the audio is ready |
| Engine restart without the ignition going off | Silent | Silent |

> [!WARNING]
> **Not tested on a car yet.** The patch was built by reverse engineering `MHI2_ER_AU57x_K3663_1` (see [FINDINGS.md](FINDINGS.md)).
> It replaces two small classes of the audio management that load at every MMI start. If something is wrong, the MMI screen software may not start (black screen, no GEM).
> A [boot guard](#safeguards) turns the patch off by itself after two failed starts in a row. SSH is still the best way to undo things. Use at your own risk.

## Requirements

- Audi MHI2 with firmware **`MHI2_ER_AU57x_K3663_1`** (MU1425), e.g. A6/A7 C7.
  The installer checks the firmware fingerprint and refuses to run on anything else.
- [MIB2-Patcher](../../README.md#install) on the unit (needs M.I.B. once).
- **Vehicle Readiness Sound** turned on, for example in M.I.B. (Coming & Leaving Sounds). Without it the firmware never loads the patched classes.

## What's in the `READYSOUND` folder

| File | Purpose |
|---|---|
| `READYSOUND.jar` | The patched `WelcomeSound` listeners and the retry |
| `READYSOUND.jar.sha1` | Checksum the installer uses to spot a damaged copy |
| `readysound.sh` | Installer: `install`, `uninstall`, `restore`, `status`, `gem-on`, `gem-off` |
| `esd/` | GEM screen with Status, Install, Uninstall and Restore buttons |

## Install

1. Copy MIB2-Patcher to the unit (see the [main README](../../README.md#install)).
2. Run the installer, using **one** of these:

   - GEM → MIB2_Patcher → READYSOUND → Install
   - Over SSH:

     ```sh
     /mnt/app/eso/mib2-patcher/patcher.sh READYSOUND install
     ```

3. Reboot the MMI.

## Testing it

1. Reboot the MMI with the ignition on. The sound should play once the MMI has started.
2. Switch the ignition off and on again. It should play again.
3. Run **Status**. It shows the last lines of the patch log, `/mnt/persist/readysound.log`, and copies it to `READYSOUND/readysound-unit.log` next to the installer log.
   The log has a line for every ignition change, the volume the firmware reports, each retry and when the sound starts.

If it stays silent and the log says the volume is at its minimum, raise the readiness sound volume in the MMI sound settings. The firmware treats the minimum as off.
Please send the logs from **Copy logs to SD card**, whatever happens.

## Uninstall

- GEM → MIB2_Patcher → READYSOUND → Uninstall, or `patcher.sh READYSOUND uninstall` over SSH, then reboot the MMI.
- **Restore original lsd.sh** puts back the `lsd.sh` backup from the first install, for when the block can't be removed cleanly.

## Safeguards

- The installer checks the firmware fingerprint and the jar's checksum before it changes anything, and backs up `lsd.sh` on first install.
- **Boot guard.** Like MENUSCREEN, the `lsd.sh` block leaves a `readysound_pending` flag in `/mnt/persist` at every HMI start and removes it after a minute.
  If the flag is still there at the next start, the HMI restarted within that minute. After two such starts in a row, the block writes `readysound_disabled` and starts the HMI without the jar.
  **Install** re-arms it. **Status** shows the guard's state.
- The patch's own code catches its errors and writes them to its log, so a failed retry can't stop the audio management.

## What the installer changes

| Where | What |
|---|---|
| `/mnt/app/eso/hmi/lsd/jars/READYSOUND.jar` | The jar |
| `/mnt/app/eso/hmi/lsd/lsd.sh` | A block marked `#READYSOUND` in front of the J9 start line that adds the jar to `-Xbootclasspath/p:` |
| `/mnt/app/eso/hmi/lsd/lsd.sh.readysound.bak` | The `lsd.sh` backup |
| `/mnt/persist/readysound_*` | Boot guard flags |
| `/mnt/persist/readysound.log` | The patch log |
| `/mnt/app/eso/hmi/engdefs/z_0mib2patcher_READYSOUND.esd` | The GEM screen link |

## Build from source

```bash
./build.sh MHI2_ER_AU57x_K3663_1 READYSOUND
```

Needs a JDK 8 (see the [main README](../../README.md#build-from-source)). The source is in `source/MHI2_ER_AU57x_K3663_1/READYSOUND/src`, the stubs next to it.

## How it works

The readiness sound is the firmware's `WelcomeSound` in the audio management. It plays tone 10 (`TONEID_HEARTBEAT`) on audio connection 48 (`HEARTBEAT`).
It only plays when the ignition changes from off to on, and it starts as if the ignition were on, so an MMI that starts with the ignition on never plays it.
When the audio management, the wave player or the volume isn't ready yet, it waits 3 seconds and then drops the request.

The patch replaces `WelcomeSound`'s two listener classes and keeps `WelcomeSound` itself.
On every ignition on, and when the MMI starts with the ignition on, it asks `WelcomeSound` to play every 3 seconds until the heartbeat connection fades in (the sound starts), the ignition goes off or 2 minutes pass.
`WelcomeSound`'s own 59 second replay lock keeps the extra requests from playing it twice. Everything else, including the CarPlay case, works as before.
More in [FINDINGS.md](FINDINGS.md).
