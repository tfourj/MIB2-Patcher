package mib2patcher;

import java.io.File;

/**
 * The kill switch: an mib2-patcher.disable file in the top folder of an SD
 * card or USB stick. New class, not part of lsd.jxe.
 *
 * lsd.sh checks for it before it starts the HMI and then doesn't load the
 * jar at all. The card can mount a few seconds after that, so the core checks
 * again: while the file is there, every module behaves like the stock
 * firmware. The check looks at the cards at most every 3 seconds.
 */
public final class KillSwitch {

    public static final String FILE_NAME = "mib2-patcher.disable";
    private static final long CHECK_INTERVAL = 3000;

    private static long lastCheck = 0;
    private static String foundOn = null;

    private KillSwitch() {
    }

    /** True while a card or stick has mib2-patcher.disable. */
    public static synchronized boolean isActive() {
        long now = System.currentTimeMillis();
        if (lastCheck == 0 || now - lastCheck >= CHECK_INTERVAL) {
            lastCheck = now;
            String found = find();
            if (found == null ? foundOn != null : !found.equals(foundOn)) {
                Log.log(found != null ? "kill switch on " + found : "kill switch off");
            }
            foundOn = found;
        }
        return foundOn != null;
    }

    /** The card or stick with the kill switch file, or null. */
    public static synchronized String foundOn() {
        isActive();
        return foundOn;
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
