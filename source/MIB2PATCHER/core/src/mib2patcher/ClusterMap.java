package mib2patcher;

import java.io.File;

/**
 * Whether Cluster Map (github.com/MacsInSpace/mib-cluster-map) is installed.
 * New class, not part of lsd.jxe.
 *
 * Its installer puts its hook and settings in one folder on the unit and its
 * uninstaller removes the folder. Both need an MMI reboot, so one check per
 * HMI start is enough, and key handlers can ask on every press.
 */
public final class ClusterMap {

    private static final String FOLDER = "/mnt/app/eso/lib/gal_dualscreen";

    private static final boolean INSTALLED = find();

    private ClusterMap() {
    }

    public static boolean isInstalled() {
        return INSTALLED;
    }

    private static boolean find() {
        try {
            boolean found = new File(FOLDER).isDirectory();
            if (found) {
                Log.log("Cluster Map is installed, modules that overlap it are off by default");
            }
            return found;
        } catch (Throwable t) {
            Log.log("Cluster Map not checked", t);
            return false;
        }
    }
}
