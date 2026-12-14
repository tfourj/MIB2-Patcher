package mib2patcher.navignore;

import mib2patcher.Log;
import mib2patcher.Module;
import org.dsi.ifc.carplay.AppState;

/**
 * Keep MMI Navigation: the MMI's route guidance keeps running when a CarPlay
 * route starts. New class, not part of lsd.jxe. Replaces the v1 NAVIGNORE
 * patch, like the NavActiveIgnore mod of M.I.B.
 *
 * CarPlay tells the HMI which app states the iPhone owns: navigation (2),
 * phone (1) and speech (3), each with an owner (1 main unit, 2 device). When
 * a CarPlay route starts, the iPhone takes the navigation state, the MMI
 * ends its own route guidance and the cluster falls back to the compass.
 *
 * While the module is on, the core's CarPlay listener hands the firmware
 * copies of the app states with app state and owner unknown (0), as v1's
 * AppState did, so the HMI never sees the iPhone take one over. v1 replaced
 * the firmware's AppState class instead. A change works at the next app state
 * update, e.g. when a CarPlay route starts.
 */
public final class NavIgnore extends Module {

    private static final int UNKNOWN = 0;

    private static final NavIgnore INSTANCE = new NavIgnore();

    private NavIgnore() {
        super("navignore", "Keep MMI Navigation", false, APPLY_NOW);
    }

    public static NavIgnore get() {
        return INSTANCE;
    }

    public String[] getDescription() {
        return new String[] {"MMI route guidance keeps running when", "a CarPlay app starts navigating"};
    }

    /** The app states as the firmware should see them. Never throws: on an error they pass unchanged. */
    public static AppState[] filter(AppState[] appStates) {
        try {
            if (appStates == null || !INSTANCE.isOn()) {
                return appStates;
            }
            AppState[] hidden = new AppState[appStates.length];
            for (int i = 0; i < appStates.length; i++) {
                AppState state = appStates[i];
                hidden[i] = state == null ? null : new AppState(UNKNOWN, UNKNOWN, state.getSpeechMode());
            }
            return hidden;
        } catch (Throwable t) {
            Log.log("navignore: app states passed unchanged", t);
            return appStates;
        }
    }
}
