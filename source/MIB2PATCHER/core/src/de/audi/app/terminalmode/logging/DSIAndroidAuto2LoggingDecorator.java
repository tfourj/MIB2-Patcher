package de.audi.app.terminalmode.logging;

import de.audi.atip.log.LogChannel;
import mib2patcher.Log;
import mib2patcher.carplay.CarPlaySession;
import mib2patcher.touchpad.TouchCursor;
import org.dsi.ifc.androidauto2.DSIAndroidAuto2;
import org.dsi.ifc.androidauto2.ServiceConfiguration;
import org.dsi.ifc.androidauto2.TouchEvent;

/**
 * MIB2-Patcher replacement of the firmware's
 * de.audi.app.terminalmode.logging.DSIAndroidAuto2LoggingDecorator, loaded in
 * front of lsd.jxe with -Xbootclasspath/p:.
 *
 * The Android Auto counterpart of DSICarplayLoggingDecorator. It passes every
 * call on, without the firmware class's trace log. With Touchpad Cursor on, it also:
 * - tells Android Auto at startService that there is a touchscreen
 * - sends the cursor's touches as touchscreen touches
 * - gives the cursor the knob presses, and hides it when the knob turns
 * - logs the first touches, to see in the log what was sent
 */
public class DSIAndroidAuto2LoggingDecorator extends DSIBaseLoggingDecorator implements DSIAndroidAuto2 {

    // org.dsi.ifc.androidauto2.Constants
    private static final int TOUCHSOURCE_TOUCHSCREEN = 1;
    private static final int POINTERACTION_DOWN = 0;
    private static final int POINTERACTION_UP = 1;
    private static final int POINTERACTION_MOVED = 2;
    private static final int BUTTON_DPAD_CENTER = 23;
    private static final int BUTTONSTATE_PRESSED = 0;

    private static final int LOGGED_TOUCHES = 20;

    private final DSIAndroidAuto2 wrappee;
    private final TouchCursor.Sink sink;

    public DSIAndroidAuto2LoggingDecorator(DSIAndroidAuto2 wrappee, LogChannel log, int level) {
        super(wrappee, log, level, "DSIAndroidAuto2");
        this.wrappee = wrappee;
        this.sink = new TouchCursor.Sink() {
            private boolean down = false;
            private int logged = 0;

            public void touch(int fingers, int x, int y) {
                int action = fingers == 0 ? POINTERACTION_UP : (this.down ? POINTERACTION_MOVED : POINTERACTION_DOWN);
                this.down = fingers > 0;
                if (this.logged < LOGGED_TOUCHES) {
                    this.logged++;
                    Log.log("android auto: touch " + action + " at " + x + "," + y);
                }
                // As the firmware sends a real touchscreen's touches, the release has its position too
                DSIAndroidAuto2LoggingDecorator.this.wrappee.postTouchEvent(TOUCHSOURCE_TOUCHSCREEN,
                        new TouchEvent[] {new TouchEvent(x, y, 0)}, action, 0);
            }
        };
    }

    public void startService(ServiceConfiguration config) {
        try {
            startCursor(config);
        } catch (Throwable t) {
            // Start Android Auto as configured
            Log.log("android auto: cursor not started", t);
        }
        this.wrappee.startService(config);
    }

    private void startCursor(ServiceConfiguration config) {
        Log.log("android auto: display " + config.displayResolutionX + "x" + config.displayResolutionY
                + ", window " + config.windowResolutionX + "x" + config.windowResolutionY + " at "
                + config.windowOffsetX + "," + config.windowOffsetY + ", touchpad " + config.touchpadAvailable
                + ", touchscreen " + config.touchscreenAvailable + " " + config.touchscreenResolutionX + "x"
                + config.touchscreenResolutionY + ", knob " + config.rotaryControllerAvailable);
        CarPlaySession.watch();
        TouchCursor.setSink(this.sink);
        if (TouchCursor.sessionStarting(TouchCursor.ANDROID_AUTO, config.windowOffsetX, config.windowOffsetY,
                config.touchscreenResolutionX, config.touchscreenResolutionY)) {
            config.touchscreenAvailable = true;
        }
    }

    public void postButtonEvent(int button, int state) {
        if (button == BUTTON_DPAD_CENTER && TouchCursor.knob(state == BUTTONSTATE_PRESSED)) {
            return;
        }
        this.wrappee.postButtonEvent(button, state);
    }

    public void postRotaryEvent(int ticks) {
        TouchCursor.knobTurned();
        this.wrappee.postRotaryEvent(ticks);
    }

    public void postTouchEvent(int source, TouchEvent[] events, int action, int pointer) {
        this.wrappee.postTouchEvent(source, events, action, pointer);
    }

    public void videoFocusNotification(int state, boolean unsolicited) {
        this.wrappee.videoFocusNotification(state, unsolicited);
    }

    public void audioFocusNotification(int state, boolean unsolicited) {
        this.wrappee.audioFocusNotification(state, unsolicited);
    }

    public void microphoneNotification(int state, boolean unsolicited) {
        this.wrappee.microphoneNotification(state, unsolicited);
    }

    public void navFocusNotification(int state, boolean unsolicited) {
        this.wrappee.navFocusNotification(state, unsolicited);
    }

    public void setNightMode(boolean night) {
        this.wrappee.setNightMode(night);
    }

    public void bluetoothPairingResponse(boolean accepted) {
        this.wrappee.bluetoothPairingResponse(accepted);
    }

    public void bluetoothAuthenticationData(String data) {
        this.wrappee.bluetoothAuthenticationData(data);
    }
}
