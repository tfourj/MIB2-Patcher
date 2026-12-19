package mib2patcher;

import java.io.File;

/**
 * The Run MIB2-Patcher only when SD card inserted setting. A USB stick
 * doesn't count. New class, not part of lsd.jxe.
 *
 * While it is on, lsd.sh waits for an SD card at the HMI start and doesn't
 * load the jar without one, so the MMI starts as stock with no menu. To turn
 * it off, put a card in and restart the MMI.
 *
 * The core checks again while the HMI runs: if the card comes out, every
 * module behaves like the stock firmware until it is back. As for the kill
 * switch, a background thread looks at the slots every 3 seconds, so
 * allowsModules() never touches a card, and every module is told when a card
 * comes or goes. The thread only starts once the setting is on.
 */
public final class SdCard implements Runnable {

    /** Setting: the modules run only while an SD card is in. Off by default. */
    public static final String REQUIRED = "core.sdcard";

    // The SD slots of Patcher.CARDS, mounted on the MMX
    private static final String[] SLOTS = {"/fs/sda0", "/fs/sdb0"};

    private static final long CHECK_INTERVAL = 3000;

    private static volatile boolean in = false;
    private static boolean started = false;

    private SdCard() {
    }

    /** True if the modules run only while an SD card is in. */
    public static boolean isRequired() {
        return Settings.isOn(REQUIRED, false);
    }

    /** Sets the setting and tells every module at once. */
    public static void setRequired(boolean required) {
        Settings.setOn(REQUIRED, required);
        Modules.runStateChanged();
    }

    /** True while an SD card is in either slot. */
    public static boolean isIn() {
        start();
        return in;
    }

    /** True unless the setting is on and no SD card is in. */
    public static boolean allowsModules() {
        return !isRequired() || isIn();
    }

    /** Checks the slots once and starts the background check. Never throws. */
    private static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        in = find();
        Log.log(in ? "sd card in" : "no sd card");
        try {
            Thread thread = new Thread(new SdCard(), "MIB2PatcherSdCard");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        } catch (Throwable t) {
            Log.log("sd card thread not started", t);
        }
    }

    public void run() {
        while (true) {
            try {
                Thread.sleep(CHECK_INTERVAL);
            } catch (InterruptedException e) {
                return;
            }
            boolean found = find();
            if (found != in) {
                in = found;
                Log.log(found ? "sd card in" : "sd card out");
                if (isRequired()) {
                    Modules.runStateChanged();
                }
            }
        }
    }

    // A slot's folder exists while a card is mounted in it, as patcher.sh checks with [ -d ]
    private static boolean find() {
        for (int i = 0; i < SLOTS.length; i++) {
            if (new File(SLOTS[i]).isDirectory()) {
                return true;
            }
        }
        return false;
    }
}
