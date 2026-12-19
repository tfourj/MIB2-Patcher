package mib2patcher;

import de.audi.atip.base.IFrameworkAccess;
import mib2patcher.carplay.CarPlaySession;

/**
 * Version and paths of the MIB2-Patcher core. New class, not part of lsd.jxe.
 *
 * The core runs inside the HMI (J9 on the MMX), so the paths are MMX paths.
 * The SD card and the USB stick are mounted on the MMX only.
 */
public final class Patcher {

    /** The VERSION line of patcher.sh, put in by build.sh. */
    public static final String VERSION = BuildInfo.VERSION;

    /** The git commit the jar was built from, with -dirty for uncommitted changes. Put in by build.sh. */
    public static final String COMMIT = BuildInfo.COMMIT;

    /** Settings, logs and backups. /mnt/app is read-only, /mnt/persist is not. */
    public static final String DATA_DIR = "/mnt/persist/mib2-patcher";

    /** The copy of MIB2-Patcher on the unit. Its patcher.sh holds the installed version. */
    public static final String UNIT_DIR = "/mnt/app/eso/mib2-patcher";

    /** Where the patcher looks for a mib2-patcher folder: SD1, SD2, USB (the same order as M.I.B.). */
    public static final String[] CARDS = {"/fs/sda0", "/fs/sdb0", "/fs/usb0_0", "/fs/usb0"};

    private static volatile IFrameworkAccess framework = null;

    private Patcher() {
    }

    /** The HMI framework, set when the first patched screen is built. */
    public static void setFramework(IFrameworkAccess fw) {
        framework = fw;
        CarPlaySession.watch();
    }

    /** The version and its commit, e.g. 2.0.0-beta3 (554b6ee). */
    public static String build() {
        return VERSION + " (" + COMMIT + ")";
    }

    /** The HMI framework, or null before the first patched screen is built. */
    public static IFrameworkAccess framework() {
        return framework;
    }
}
