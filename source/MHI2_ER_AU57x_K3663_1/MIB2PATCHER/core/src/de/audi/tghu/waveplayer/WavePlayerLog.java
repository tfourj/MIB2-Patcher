package de.audi.tghu.waveplayer;

import java.lang.reflect.Field;
import mib2patcher.Log;

/**
 * Logs what the wave player reports back for a tone, for the Readiness Sound
 * module. New class, not part of lsd.jxe. It sits in the firmware's package
 * because the client's listener field is package-private.
 *
 * watch() puts a logging listener in front of the client's own listener, which
 * still gets every call. dump() logs the master's private state by reflection.
 */
public final class WavePlayerLog implements WavePlayerListener {

    // WavePlayerMaster fields dump() logs
    private static final String[] MASTER_FIELDS = {
        "playerState", "intState", "cachedTone", "activeSession", "lastRequestedAudioMode", "dsiWavePlayer"
    };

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

    /**
     * 1 while player's master is connected to the native wave player (its DSIWavePlayer),
     * 0 while it isn't, -1 if that can't be read. Never throws.
     */
    public static int connected(RingTonePlayer player) {
        try {
            if (!(player instanceof WavePlayerClient)) {
                return -1;
            }
            Object master = ((WavePlayerClient) player).waveplayer;
            Field field = master.getClass().getDeclaredField("dsiWavePlayer");
            field.setAccessible(true);
            return field.get(master) == null ? 0 : 1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Logs the wave player master's state, now and after each delay in ms, on its own thread. Never throws. */
    public static void dump(final String name, final RingTonePlayer player, final String when, final int[] delays) {
        dumpNow(name, player, when);
        if (delays == null || delays.length == 0) {
            return;
        }
        try {
            Thread thread = new Thread("MIB2PatcherWavePlayerLog") {
                public void run() {
                    int waited = 0;
                    for (int i = 0; i < delays.length; i++) {
                        try {
                            Thread.sleep(delays[i] - waited);
                        } catch (InterruptedException e) {
                            return;
                        }
                        waited = delays[i];
                        dumpNow(name, player, delays[i] + " ms later");
                    }
                }
            };
            thread.setDaemon(true);
            thread.start();
        } catch (Throwable t) {
            Log.log(name + ": wave player log thread failed", t);
        }
    }

    private static void dumpNow(String name, RingTonePlayer player, String when) {
        try {
            if (!(player instanceof WavePlayerClient)) {
                return;
            }
            Object master = ((WavePlayerClient) player).waveplayer;
            StringBuffer text = new StringBuffer(name + ": wave player " + when + ":");
            for (int i = 0; i < MASTER_FIELDS.length; i++) {
                text.append(' ').append(MASTER_FIELDS[i]).append('=');
                try {
                    Field field = master.getClass().getDeclaredField(MASTER_FIELDS[i]);
                    field.setAccessible(true);
                    Object value = field.get(master);
                    if (MASTER_FIELDS[i].startsWith("dsi")) {
                        text.append(value == null ? "null" : "set");
                    } else {
                        text.append(value);
                    }
                } catch (Throwable t) {
                    text.append('?').append(t.getClass().getName());
                }
            }
            Log.log(text.toString());
        } catch (Throwable t) {
            Log.log(name + ": reading the wave player failed", t);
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
