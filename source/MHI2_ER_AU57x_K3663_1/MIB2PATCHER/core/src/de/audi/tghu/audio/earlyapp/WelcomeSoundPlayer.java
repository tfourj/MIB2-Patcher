package de.audi.tghu.audio.earlyapp;

import de.audi.atip.interapp.def.NullRingTonePlayer;
import de.audi.atip.log.LogChannel;
import de.audi.tghu.waveplayer.RingTonePlayer;
import de.audi.tghu.waveplayer.WavePlayerLog;
import mib2patcher.Log;

/**
 * Replacement for de.audi.tghu.audio.earlyapp.WelcomeSoundPlayer from lsd.jxe
 * (MHI2_ER_AU57x_K3663_1, MU1425): plays the readiness sound tone.
 *
 * Rebuilt 1:1 from the original bytecode. play() also logs the tone request
 * and what the wave player reports back, and ReadySound asks connected()
 * whether the native wave player is there yet. Loaded ahead of lsd.jxe with
 * -Xbootclasspath/p:, so fields and method signatures must stay identical.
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

    // The player the audio management registered last, for connected()
    private static volatile RingTonePlayer registered = null;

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
        this.welcomeSoundPlayer.abort();
    }
}
