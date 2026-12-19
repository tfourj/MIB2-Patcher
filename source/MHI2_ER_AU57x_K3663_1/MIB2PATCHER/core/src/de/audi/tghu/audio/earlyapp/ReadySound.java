package de.audi.tghu.audio.earlyapp;

import de.audi.atip.timer.Timer;
import de.audi.atip.timer.TimerListener;
import mib2patcher.Log;
import mib2patcher.readysound.ReadinessSound;

/**
 * Plays the vehicle readiness sound (the heartbeat) when the MMI starts with
 * the ignition on and keeps trying until the audio side is ready. New class,
 * not part of lsd.jxe.
 *
 * The firmware's WelcomeSound only plays on an ignition off to on change and
 * starts as if the ignition were already on, so an MMI that starts with the
 * ignition on stays silent. When the audio management, the wave player or the
 * volume isn't ready yet it waits 3 seconds and then drops the request.
 *
 * Here every ignition on, and an MMI start with the ignition on, arms a retry
 * that calls WelcomeSound.playWelcomeSound every 3 seconds until the heartbeat
 * connection fades in (the moment the firmware starts the sound), the ignition
 * goes off or 2 minutes pass. WelcomeSound's own 59 second replay lock keeps
 * the extra calls from playing it twice. The tries wait for the native wave
 * player as well: before it connects, the tone request is dropped although the
 * heartbeat connection fades in. While it isn't connected the retry checks every
 * half second and plays as soon as it is, without using up a try.
 *
 * The firmware's own try at ignition on can come before the native player too;
 * WelcomeSoundPlayer holds that tone until the player connects. If it never
 * does, toneDropped() starts the retry again, which waits out the replay lock.
 *
 * Ported from the v1 READYSOUND patch. It only arms while the Readiness Sound
 * module is on, and logs to the core's log.
 */
final class ReadySound implements TimerListener {

    // de.audi.atip.audio.AudioConnection.HEARTBEAT
    static final int CONN_HEARTBEAT = 48;
    // de.audi.atip.audio.AudioConnection.VOLUME_MENU_HEARTBEAT
    static final int VOLUME_MENU_HEARTBEAT = 82;
    // de.audi.tghu.audio.intra.IAudioListener
    static final int CONN_FADEDIN = 0;

    private static final long RETRY_MS = 3000;
    private static final int MAX_TRIES = 40;
    // While waiting for the native wave player: checks every half second, for up to 2 minutes
    private static final long WAIT_MS = 500;
    private static final int MAX_WAITS = 240;

    private static final ReadySound INSTANCE = new ReadySound();
    // A plain object: ReadySound.class would compile to a Class.forName helper on target 1.2
    private static final Object LOCK = new Object();

    private static WelcomeSound sound;
    private static Timer retryTimer;
    private static boolean clampKnown;
    private static boolean clamp15;
    private static boolean pending;
    private static int tries;
    private static int waits;
    private static int volume = -1;
    private static int minVolume = -1;
    private static int lastConnStatus = -1;
    private static boolean amAvailable;
    private static int waveplayer = -2;

    private ReadySound() {
    }

    /** Called with every clamp state the power manager reports, the first one when the listener registers. */
    static void clampChanged(WelcomeSound welcomeSound, boolean on) {
        try {
            boolean first;
            boolean wasOn;
            synchronized (LOCK) {
                first = !clampKnown;
                wasOn = clamp15;
                clampKnown = true;
                clamp15 = on;
            }
            if (!on) {
                if (first || wasOn) {
                    log(first ? "MMI started with the ignition off" : "ignition off");
                }
                stop();
            } else if (first) {
                log("MMI started with the ignition on");
                armIfOn(welcomeSound);
            } else if (!wasOn) {
                log("ignition on");
                armIfOn(welcomeSound);
            }
        } catch (Throwable t) {
            log("clamp update failed: " + t);
        }
    }

    /** Status of an audio connection. FADEDIN on the heartbeat connection starts the sound. */
    static void connStatus(int connection, int status) {
        if (connection != CONN_HEARTBEAT) {
            return;
        }
        try {
            boolean wasPending;
            synchronized (LOCK) {
                if (status == lastConnStatus) {
                    return;
                }
                lastConnStatus = status;
                wasPending = pending;
                if (status == CONN_FADEDIN) {
                    pending = false;
                }
            }
            if (status == CONN_FADEDIN) {
                log("heartbeat connection faded in, the sound plays" + (wasPending ? " (try " + tries + ")" : ""));
            } else {
                log("heartbeat connection status " + status);
            }
        } catch (Throwable t) {
            log("connection update failed: " + t);
        }
    }

    static void volumeChanged(int connection, int value) {
        synchronized (LOCK) {
            if (value == volume) {
                return;
            }
            volume = value;
        }
        log("readiness sound volume " + value + " (connection " + connection + ")");
    }

    static void minVolumeChanged(int value) {
        synchronized (LOCK) {
            if (value == minVolume) {
                return;
            }
            minVolume = value;
        }
        log("readiness sound minimum volume " + value);
    }

    static void amAvailableChanged(boolean available) {
        synchronized (LOCK) {
            if (available == amAvailable) {
                return;
            }
            amAvailable = available;
        }
        log("audio management " + (available ? "available" : "not available"));
    }

    /** The tone WelcomeSoundPlayer held back was dropped: tries again while the ignition is on. */
    static void toneDropped() {
        try {
            WelcomeSound welcomeSound;
            synchronized (LOCK) {
                if (!clamp15 || sound == null) {
                    return;
                }
                welcomeSound = sound;
            }
            log("the tone was dropped, trying again after the replay lock");
            arm(welcomeSound);
        } catch (Throwable t) {
            log("retry after a dropped tone failed: " + t);
        }
    }

    // The firmware's own single try still runs while the module is off
    private static void armIfOn(WelcomeSound welcomeSound) {
        if (ReadinessSound.get().isOn()) {
            arm(welcomeSound);
        } else {
            log("module off, the firmware tries once");
        }
    }

    private static void arm(WelcomeSound welcomeSound) {
        Timer timer;
        synchronized (LOCK) {
            sound = welcomeSound;
            pending = true;
            tries = 0;
            waits = 0;
            if (retryTimer == null) {
                retryTimer = new Timer("ReadySound retry", RETRY_MS, true, INSTANCE);
            }
            timer = retryTimer;
        }
        timer.setDelay(RETRY_MS);
        timer.restart();
    }

    private static void stop() {
        Timer timer;
        synchronized (LOCK) {
            if (!pending) {
                return;
            }
            pending = false;
            timer = retryTimer;
        }
        if (timer != null) {
            timer.cancel();
        }
        log("stopped trying");
    }

    public void fireTimer(Timer timer) {
        try {
            WelcomeSound welcomeSound;
            synchronized (LOCK) {
                if (!pending || !clamp15) {
                    return;
                }
                if (!ReadinessSound.get().isOn()) {
                    pending = false;
                    return;
                }
                welcomeSound = sound;
            }
            int connected = WelcomeSoundPlayer.connected();
            if (connected != waveplayer) {
                if (waveplayer != -2 || connected != 1) {
                    log("wave player " + waveplayerText(connected) + " (" + (waits * WAIT_MS) + " ms waited)");
                }
                waveplayer = connected;
            }
            // A tone sent before the native wave player connects is dropped, so wait without using a try
            if (connected == 0) {
                boolean waiting;
                synchronized (LOCK) {
                    waits++;
                    waiting = waits <= MAX_WAITS;
                    if (!waiting) {
                        pending = false;
                    }
                }
                if (!waiting) {
                    giveUp();
                    return;
                }
                timer.setDelay(WAIT_MS);
                timer.restart();
                return;
            }
            int n;
            synchronized (LOCK) {
                tries++;
                n = tries;
                if (n > MAX_TRIES) {
                    pending = false;
                }
            }
            if (n > MAX_TRIES) {
                giveUp();
                return;
            }
            if (n == 1 || n % 10 == 0) {
                log("try " + n + ": volume " + volume + ", minimum " + minVolume
                        + ", audio management " + (amAvailable ? "available" : "not available")
                        + ", wave player " + waveplayerText(connected));
            }
            timer.setDelay(RETRY_MS);
            // Outside the lock: the audio service can call back into connStatus
            welcomeSound.playWelcomeSound();
            timer.restart();
        } catch (Throwable t) {
            log("try failed: " + t);
        }
    }

    public void cancelTimer(Timer timer) {
    }

    private static String waveplayerText(int connected) {
        return connected == 1 ? "connected" : connected == 0 ? "not connected" : "unknown";
    }

    private static void giveUp() {
        log("gave up after " + tries + " tries");
        if (waveplayer == 0) {
            log("the native wave player never connected");
        }
        if (volume >= 0 && volume == minVolume) {
            log("the readiness sound volume is at its minimum, the firmware treats that as off");
        }
        if (!amAvailable) {
            log("the audio management never reported available");
        }
    }

    static void log(String message) {
        try {
            Log.log("readysound: " + message);
        } catch (Throwable t) {
            // The sound matters more than the log
        }
    }
}
