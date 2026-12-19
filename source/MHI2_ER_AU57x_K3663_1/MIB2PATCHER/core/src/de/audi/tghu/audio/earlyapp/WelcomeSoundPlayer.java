package de.audi.tghu.audio.earlyapp;

import de.audi.atip.interapp.def.NullRingTonePlayer;
import de.audi.atip.log.LogChannel;
import de.audi.tghu.waveplayer.RingTonePlayer;
import de.audi.tghu.waveplayer.WavePlayerLog;
import mib2patcher.Log;
import mib2patcher.readysound.ReadinessSound;

/**
 * Replacement for de.audi.tghu.audio.earlyapp.WelcomeSoundPlayer from lsd.jxe
 * (MHI2_ER_AU57x_K3663_1, MU1425): plays the readiness sound tone.
 *
 * Rebuilt 1:1 from the original bytecode. play() also logs the tone request
 * and what the wave player reports back, and ReadySound asks connected()
 * whether the native wave player is there yet. Loaded ahead of lsd.jxe with
 * -Xbootclasspath/p:, so fields and method signatures must stay identical.
 *
 * While the Readiness Sound module is on, a tone asked for before the native
 * wave player connects waits for it, for up to 8 s: the firmware plays the
 * sound the moment the ignition goes on, which after a cold start comes
 * before the native player, and the tone was dropped. The heartbeat
 * connection stays open for 10 s. If the player doesn't come, ReadySound
 * tries again.
 */
public class WelcomeSoundPlayer {

    // LogChannel.log level and message IDs of the original
    private static final int LOG_LEVEL = 10000000;
    private static final int LOG_PLAY = 1758;
    private static final int LOG_STOP = 1759;
    // When the wave player state is logged again after the tone request, in ms
    private static final int[] DUMP_DELAYS = {1000, 5000};
    // DSIWavePlayer.TONEID_HEARTBEAT
    private static final int TONE_HEARTBEAT = 10;

    // How long a tone waits for the native wave player, inside the heartbeat connection's 10 s
    private static final long WAIT_MS = 8000;
    private static final long POLL_MS = 200;

    // The player the audio management registered last, for connected()
    private static volatile RingTonePlayer registered = null;
    // Counts play() and stop() calls, so a waiting tone gives up when a newer call came
    private static volatile int calls = 0;

    private RingTonePlayer welcomeSoundPlayer;
    private final LogChannel lc;
    private final int playMode;

    public WelcomeSoundPlayer(LogChannel lc, int playMode) {
        this.lc = lc;
        this.playMode = playMode;
        this.welcomeSoundPlayer = new NullRingTonePlayer(lc);
    }

    public void registerService(Object service) {
        if (service instanceof RingTonePlayer) {
            this.welcomeSoundPlayer = (RingTonePlayer) service;
            registered = this.welcomeSoundPlayer;
        }
    }

    public void deregisterService(Object service) {
        if (service instanceof RingTonePlayer) {
            this.welcomeSoundPlayer = new NullRingTonePlayer(this.lc);
            registered = null;
        }
    }

    /** 1 while the native wave player is connected, 0 while it isn't, -1 if unknown. Never throws. */
    static int connected() {
        RingTonePlayer player = registered;
        return player == null ? 0 : WavePlayerLog.connected(player);
    }

    public void play() {
        this.lc.log(LOG_LEVEL, LOG_PLAY);
        RingTonePlayer player = this.welcomeSoundPlayer;
        int call = ++calls;
        if (WavePlayerLog.connected(player) == 0 && waitsForPlayer()) {
            waitThenSend(player, call);
            return;
        }
        send(player);
    }

    private static boolean waitsForPlayer() {
        try {
            return ReadinessSound.get().isOn();
        } catch (Throwable t) {
            return false;
        }
    }

    // Sends the tone once the native wave player connects, on its own thread
    private void waitThenSend(final RingTonePlayer player, final int call) {
        Log.log("readysound: the native wave player isn't connected yet, the tone waits for it");
        Thread thread = new Thread("MIB2PatcherReadySoundTone") {
            public void run() {
                long start = System.currentTimeMillis();
                long waited = 0;
                while (WavePlayerLog.connected(player) == 0 && waited < WAIT_MS && call == calls) {
                    try {
                        Thread.sleep(POLL_MS);
                    } catch (InterruptedException e) {
                        return;
                    }
                    waited = System.currentTimeMillis() - start;
                }
                if (call != calls) {
                    Log.log("readysound: the waiting tone was replaced or stopped");
                } else if (WavePlayerLog.connected(player) == 0) {
                    Log.log("readysound: the native wave player didn't connect within " + WAIT_MS + " ms");
                    ReadySound.toneDropped();
                } else {
                    Log.log("readysound: the native wave player connected after " + waited + " ms");
                    send(player);
                }
            }
        };
        thread.setDaemon(true);
        thread.start();
    }

    private void send(RingTonePlayer player) {
        try {
            Log.log("readysound: play tone " + TONE_HEARTBEAT + " mode " + this.playMode + " on " + player);
            WavePlayerLog.watch("readysound", player);
            WavePlayerLog.dump("readysound", player, "before", null);
        } catch (Throwable t) {
            // Logging must never stop the sound
        }
        player.playTone(this.playMode, TONE_HEARTBEAT);
        try {
            WavePlayerLog.dump("readysound", player, "after", DUMP_DELAYS);
        } catch (Throwable t) {
            // Logging must never stop the sound
        }
    }

    public void stop() {
        this.lc.log(LOG_LEVEL, LOG_STOP);
        calls++;
        this.welcomeSoundPlayer.abort();
    }
}
