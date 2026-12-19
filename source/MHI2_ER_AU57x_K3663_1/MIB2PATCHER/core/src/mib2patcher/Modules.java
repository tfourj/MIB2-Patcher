package mib2patcher;

import mib2patcher.buttons.Buttons;
import mib2patcher.clustermedia.ClusterMedia;
import mib2patcher.navignore.NavIgnore;
import mib2patcher.readysound.ReadinessSound;
import mib2patcher.touchpad.Touchpad;

/**
 * Every module in the jar. New class, not part of lsd.jxe.
 *
 * A module is added to ALL; the menu lists them in this order. The firmware
 * classes a module replaces ask Modules.isOn(id).
 */
public final class Modules {

    private static final Module[] ALL = {
        Buttons.get(), Touchpad.get(), NavIgnore.get(), ClusterMedia.get(), ReadinessSound.get()
    };

    private Modules() {
    }

    public static Module[] all() {
        return ALL;
    }

    /** The module with this id, or null. */
    public static Module get(String id) {
        for (int i = 0; i < ALL.length; i++) {
            if (ALL[i].getId().equals(id)) {
                return ALL[i];
            }
        }
        return null;
    }

    /**
     * Tells every module that the kill switch, the SD card or Run MIB2-Patcher
     * only when SD card inserted changed. Never throws.
     */
    static void runStateChanged() {
        for (int i = 0; i < ALL.length; i++) {
            try {
                ALL[i].changed();
            } catch (Throwable t) {
                Log.log("module " + ALL[i].getId() + " did not follow the kill switch or sd card", t);
            }
        }
    }

    /** True if the module is on. Never throws: on an error the firmware behaves as stock. */
    public static boolean isOn(String id) {
        try {
            Module module = get(id);
            return module != null && module.isOn();
        } catch (Throwable t) {
            Log.log("module " + id + " check failed", t);
            return false;
        }
    }
}
