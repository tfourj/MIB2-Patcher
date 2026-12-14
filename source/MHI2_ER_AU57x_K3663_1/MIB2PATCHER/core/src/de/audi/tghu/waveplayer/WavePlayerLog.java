package de.audi.tghu.waveplayer;

import mib2patcher.Log;

/**
 * Logs what the wave player reports back for a tone, for the Readiness Sound
 * module. New class, not part of lsd.jxe. It sits in the firmware's package
 * because the client's listener field is package-private.
 *
 * watch() puts a logging listener in front of the client's own listener, which
 * still gets every call.
 */
public final class WavePlayerLog implements WavePlayerListener {

    private final String name;
    private final WavePlayerListener target;

    private WavePlayerLog(String name, WavePlayerListener target) {
        this.name = name;
        this.target = target;
    }

    /** Logs the states player reports from now on. Never throws. */
    public static void watch(String name, RingTonePlayer player) {
        try {
            if (!(player instanceof WavePlayerClient)) {
                Log.log(name + ": no wave player client to watch: " + player);
                return;
            }
            WavePlayerClient client = (WavePlayerClient) player;
            if (!(client.listener instanceof WavePlayerLog)) {
                client.listener = new WavePlayerLog(name, client.listener);
            }
        } catch (Throwable t) {
            Log.log(name + ": watching the wave player failed", t);
        }
    }

    public void state(int state) {
        Log.log(this.name + ": wave player state " + state);
        if (this.target != null) {
            this.target.state(state);
        }
    }

    public void playToneInfo(int info) {
        Log.log(this.name + ": wave player tone info " + info);
        if (this.target != null) {
            this.target.playToneInfo(info);
        }
    }
}
