package org.osgi.framework;

import java.util.EventObject;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class ServiceEvent extends EventObject {
    public static final int REGISTERED = 1;
    public static final int MODIFIED = 2;
    public static final int UNREGISTERING = 4;

    public ServiceEvent(int type, ServiceReference reference) {
        super(reference);
    }

    public ServiceReference getServiceReference() {
        return null;
    }

    public int getType() {
        return 0;
    }
}
