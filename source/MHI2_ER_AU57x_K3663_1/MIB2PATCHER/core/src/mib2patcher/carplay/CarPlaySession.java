package mib2patcher.carplay;

import de.audi.atip.base.IFrameworkAccess;
import mib2patcher.Log;
import mib2patcher.Patcher;
import mib2patcher.touchpad.TouchCursor;
import org.osgi.framework.ServiceEvent;
import org.osgi.framework.ServiceListener;

/**
 * Tells the core when a CarPlay session ends. New class, not part of lsd.jxe.
 *
 * dio_manager only runs during a session, and its DSI service goes away with
 * it. The firmware drops the service then, without a call that passes the
 * core, so this listens to the service going away in the OSGi framework.
 * DSICarplayLoggingDecorator tells the core when a session starts.
 */
public final class CarPlaySession implements ServiceListener {

    private static final String FILTER = "(objectClass=org.dsi.ifc.carplay.DSICarplay)";

    private static boolean watching = false;

    private CarPlaySession() {
    }

    /**
     * Starts listening once the HMI framework is there. Called when the
     * framework is set and when a session starts. Never throws.
     */
    public static synchronized void watch() {
        if (watching) {
            return;
        }
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return;
            }
            framework.getBundleCxt().addServiceListener(new CarPlaySession(), FILTER);
            watching = true;
        } catch (Throwable t) {
            watching = true;
            Log.log("carplay: session end not watched", t);
        }
    }

    public void serviceChanged(ServiceEvent event) {
        try {
            if (event.getType() == ServiceEvent.UNREGISTERING) {
                TouchCursor.sessionEnded();
                CarPlayListener.sessionEnded();
            }
        } catch (Throwable t) {
            Log.log("carplay: session end", t);
        }
    }
}
