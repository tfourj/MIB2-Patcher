package mib2patcher;

import java.io.File;

/**
 * The kill switch: an mib2-patcher.disable file in the top folder of an SD
 * card or USB stick. New class, not part of lsd.jxe.
 *
 * lsd.sh checks for it before it starts the HMI and then doesn't load the
 * jar at all. The card can mount a few seconds after that, so the core checks
 * again: while the file is there, every module behaves like the stock
 * firmware.
 *
 * A background thread looks at the cards every 3 seconds, so isActive() never
 * touches a card: key handlers ask it on every press, and a card read on the
 * HMI thread can stall the screen. When the state changes, every module is
 * told, so it can put the stock behaviour back or apply its settings again.
 */
public final class KillSwitch implements Runnable {

    public static final String FILE_NAME = "mib2-patcher.disable";

    private static final long CHECK_INTERVAL = 3000;

    private static volatile String foundOn = null;
    private static boolean started = false;

    private KillSwitch() {
    }

    /** True while a card or stick has mib2-patcher.disable. */
    public static boolean isActive() {
        start();
        return foundOn != null;
    }

    /** The card or stick with the kill switch file, or null. */
    public static String foundOn() {
        start();
        return foundOn;
    }

    /** Checks the cards once and starts the background check. Never throws. */
    private static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        foundOn = find();
        if (foundOn != null) {
            Log.log("kill switch on " + foundOn);
        }
        try {
            Thread thread = new Thread(new KillSwitch(), "MIB2PatcherKillSwitch");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        } catch (Throwable t) {
            Log.log("kill switch thread not started", t);
        }
    }

    public void run() {
        while (true) {
            try {
                Thread.sleep(CHECK_INTERVAL);
            } catch (InterruptedException e) {
                return;
            }
            String found = find();
            String last = foundOn;
            if (found == null ? last != null : !found.equals(last)) {
                foundOn = found;
                Log.log(found != null ? "kill switch on " + found : "kill switch off");
                Modules.killSwitchChanged();
            }
        }
    }

    private static String find() {
        for (int i = 0; i < Patcher.CARDS.length; i++) {
            if (new File(Patcher.CARDS[i] + "/" + FILE_NAME).exists()) {
                return Patcher.CARDS[i];
            }
        }
        return null;
    }
}
