package org.dsi.ifc.androidauto2;

import org.dsi.ifc.base.DSIBase;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface DSIAndroidAuto2 extends DSIBase {
    void videoFocusNotification(int state, boolean unsolicited);

    void audioFocusNotification(int state, boolean unsolicited);

    void microphoneNotification(int state, boolean unsolicited);

    void navFocusNotification(int state, boolean unsolicited);

    void startService(ServiceConfiguration config);

    void postButtonEvent(int button, int state);

    void postTouchEvent(int source, TouchEvent[] events, int action, int pointer);

    void postRotaryEvent(int ticks);

    void setNightMode(boolean night);

    void bluetoothPairingResponse(boolean accepted);

    void bluetoothAuthenticationData(String data);
}
