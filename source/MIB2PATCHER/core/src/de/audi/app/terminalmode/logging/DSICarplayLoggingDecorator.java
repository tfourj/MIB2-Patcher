package de.audi.app.terminalmode.logging;

import de.audi.atip.log.LogChannel;
import mib2patcher.buttons.Buttons;
import mib2patcher.carplay.CarPlayListener;
import mib2patcher.carplay.CarPlaySession;
import mib2patcher.touchpad.TouchCursor;
import org.dsi.ifc.base.DSIListener;
import org.dsi.ifc.carplay.AppState;
import org.dsi.ifc.carplay.AppStateRequest;
import org.dsi.ifc.carplay.DSICarplay;
import org.dsi.ifc.carplay.DSICarplayListener;
import org.dsi.ifc.carplay.Resource;
import org.dsi.ifc.carplay.ResourceRequest;
import org.dsi.ifc.carplay.ServiceConfiguration;
import org.dsi.ifc.carplay.TouchEvent;

/**
 * MIB2-Patcher replacement of the firmware's
 * de.audi.app.terminalmode.logging.DSICarplayLoggingDecorator, loaded in
 * front of lsd.jxe with -Xbootclasspath/p:.
 *
 * The terminal mode app's service manager wraps the CarPlay DSI service
 * (dio_manager) in this class whenever it hands it out, so every call the
 * firmware makes to CarPlay passes here. The class and its use are the same
 * in K3663 (MU1425) and K3341 (MU1426), unlike the DSICarplaySafeProxy the
 * v1 TOUCHCURSOR patch replaced, which K3341 doesn't have.
 *
 * The firmware class only logs every call at trace level and passes it on.
 * This one passes every call on without the log, plus:
 * - It tells the touchpad cursor when a CarPlay session starts. With
 *   Touchpad Cursor on, startService adds INPUTFEATURE_HIGHFIDELITYTOUCH, so
 *   dio_manager also registers a touchscreen with the iPhone (stock: knob and
 *   touchpad only). CarPlaySession tells it when the session ends.
 * - It gives the cursor a sink that sends touchscreen touches.
 * - Knob presses (BUTTON_SELECT) go to the cursor first, which clicks with
 *   them while it shows. Knob turns hide the cursor.
 * - Knob turns go the other way round while Button Remapper reverses the
 *   knob in CarPlay. CarPlay gets them from the encoder through here, not as
 *   HMI wheel events.
 * - The firmware's CarPlay listener is registered wrapped in a
 *   CarPlayListener, which keeps what the core needs on the way.
 */
public class DSICarplayLoggingDecorator extends DSIBaseLoggingDecorator implements DSICarplay {

    // org.dsi.ifc.carplay.DSICarplay constants
    private static final int TOUCHSOURCE_TOUCHSCREEN = 1;
    private static final int INPUTFEATURE_HIGHFIDELITYTOUCH = 4;
    private static final int SCREENRESOLUTION_CUSTOM = 3;
    private static final int BUTTON_SELECT = 1;
    // ATTR_CALLSTATE, which stock doesn't subscribe to
    private static final int ATTRIBUTE_CALLSTATE = 8;
    private static final int BUTTONSTATE_PRESSED = 0;

    private final DSICarplay wrappee;
    private final TouchCursor.Sink sink;
    // The firmware's listener and the CarPlayListener registered in its place
    private DSIListener firmwareListener;
    private DSIListener listener;

    public DSICarplayLoggingDecorator(DSICarplay wrappee, LogChannel log, int level) {
        super(wrappee, log, level, "DSICarplay");
        this.wrappee = wrappee;
        this.sink = new TouchCursor.Sink() {
            public void touch(int fingers, int x, int y) {
                DSICarplayLoggingDecorator.this.wrappee.postTouchEvent(TOUCHSOURCE_TOUCHSCREEN, fingers,
                        new TouchEvent[] {new TouchEvent(x, y)});
            }
        };
    }

    // The CarPlayListener for the firmware's listener, made once
    private synchronized DSIListener wrap(DSIListener original) {
        if (!(original instanceof DSICarplayListener) || original instanceof CarPlayListener) {
            return original;
        }
        if (original != this.firmwareListener) {
            this.firmwareListener = original;
            this.listener = new CarPlayListener((DSICarplayListener) original);
        }
        return this.listener;
    }

    // The listener that was registered for the firmware's listener
    private synchronized DSIListener registered(DSIListener original) {
        return original != null && original == this.firmwareListener ? this.listener : original;
    }

    public void setNotification(int[] attributes, DSIListener listener) {
        DSIListener wrapped = wrap(listener);
        super.setNotification(attributes, wrapped);
        if (wrapped instanceof CarPlayListener) {
            boolean calls = false;
            for (int i = 0; i < attributes.length; i++) {
                calls |= attributes[i] == ATTRIBUTE_CALLSTATE;
            }
            if (calls) {
                CarPlayListener.stockWantsCalls();
            } else {
                super.setNotification(ATTRIBUTE_CALLSTATE, wrapped);
            }
        }
    }

    public void setNotification(int attribute, DSIListener listener) {
        if (attribute == ATTRIBUTE_CALLSTATE) {
            CarPlayListener.stockWantsCalls();
        }
        super.setNotification(attribute, wrap(listener));
    }

    public void setNotification(DSIListener listener) {
        CarPlayListener.stockWantsCalls();
        super.setNotification(wrap(listener));
    }

    public void clearNotification(int[] attributes, DSIListener listener) {
        super.clearNotification(attributes, registered(listener));
    }

    public void clearNotification(int attribute, DSIListener listener) {
        super.clearNotification(attribute, registered(listener));
    }

    public void clearNotification(DSIListener listener) {
        super.clearNotification(registered(listener));
    }

    public void startService(ServiceConfiguration config) {
        try {
            CarPlaySession.watch();
            int width = 0;
            int height = 0;
            if (config.screenResolution == SCREENRESOLUTION_CUSTOM) {
                width = config.xResolution;
                height = config.yResolution;
            }
            TouchCursor.setSink(this.sink);
            if (TouchCursor.sessionStarting(TouchCursor.CARPLAY, config.xOffset, config.yOffset, width, height)) {
                config.inputFeatures |= INPUTFEATURE_HIGHFIDELITYTOUCH;
            }
        } catch (Throwable t) {
            // Start CarPlay as configured
        }
        this.wrappee.startService(config);
    }

    public void postButtonEvent(int button, int state) {
        if (button == BUTTON_SELECT && TouchCursor.knob(state == BUTTONSTATE_PRESSED)) {
            return;
        }
        this.wrappee.postButtonEvent(button, state);
    }

    public void postTouchEvent(int source, int fingers, TouchEvent[] events) {
        this.wrappee.postTouchEvent(source, fingers, events);
    }

    public void postRotaryEvent(int ticks) {
        TouchCursor.knobTurned();
        this.wrappee.postRotaryEvent(isKnobReversed() ? -ticks : ticks);
    }

    /** Never throws. */
    private static boolean isKnobReversed() {
        try {
            return Buttons.get().reversesKnob(true);
        } catch (Throwable t) {
            return false;
        }
    }

    public void postCharacterEvent(int alternatives, String[] characters) {
        this.wrappee.postCharacterEvent(alternatives, characters);
    }

    public void requestModeChange(ResourceRequest[] resources, AppStateRequest[] appStates, String reason) {
        this.wrappee.requestModeChange(resources, appStates, reason);
    }

    public void responseUpdateMode(Resource[] resources, AppState[] appStates) {
        this.wrappee.responseUpdateMode(resources, appStates);
    }

    public void responseBTDeactivation() {
        this.wrappee.responseBTDeactivation();
    }

    public void requestUI(int ui) {
        this.wrappee.requestUI(ui);
    }

    public void requestNightMode(boolean night) {
        this.wrappee.requestNightMode(night);
    }

    public void requestSIRIAction(int action) {
        this.wrappee.requestSIRIAction(action);
    }

    public void responseUpdateMainAudioType(int type) {
        this.wrappee.responseUpdateMainAudioType(type);
    }
}
