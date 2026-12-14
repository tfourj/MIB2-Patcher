package de.audi.app.terminalmode.dsi.carplay;

import de.audi.app.terminalmode.dsi.NotificationProxy;
import de.audi.atip.log.LogChannel;
import mib2patcher.buttons.Buttons;
import mib2patcher.buttons.CarPlayPlayback;
import mib2patcher.touchpad.TouchCursor;
import org.dsi.ifc.base.DSIBase;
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
 * de.audi.app.terminalmode.dsi.carplay.DSICarplaySafeProxy, the terminal mode
 * app's handle on the CarPlay DSI service (dio_manager). From the v1
 * TOUCHCURSOR patch.
 *
 * Same as the firmware class (MU1425), loaded in front of lsd.jxe with
 * -Xbootclasspath/p:, plus:
 * - It tells the touchpad cursor when a CarPlay session runs: from
 *   startService until the DSI service goes away (dio_manager only runs
 *   during a session). With Touchpad Cursor on, startService adds
 *   INPUTFEATURE_HIGHFIDELITYTOUCH, so dio_manager also registers a
 *   touchscreen with the iPhone (stock: knob and touchpad only).
 * - It gives the cursor a sink that sends touchscreen touches.
 * - Knob presses (BUTTON_SELECT) go to the cursor first, which clicks with
 *   them while it shows. Knob turns hide the cursor.
 * - Knob turns go the other way round while Button Remapper reverses the
 *   knob in CarPlay. CarPlay gets them from the encoder through here, not as
 *   HMI wheel events.
 */
public class DSICarplaySafeProxy extends NotificationProxy implements DSICarplaySafe {

    // org.dsi.ifc.carplay.DSICarplay constants
    private static final int TOUCHSOURCE_TOUCHSCREEN = 1;
    private static final int INPUTFEATURE_HIGHFIDELITYTOUCH = 4;
    private static final int SCREENRESOLUTION_CUSTOM = 3;
    private static final int BUTTON_SELECT = 1;
    private static final int BUTTONSTATE_PRESSED = 0;

    private final DSICarplay nullService;
    private volatile DSICarplay dsi;
    private final DSICarplayListener dsiListener;

    public DSICarplaySafeProxy(LogChannel log, DSICarplayListener dsiListener) {
        super();
        // Passes every update on, and keeps the playback state for Play / Pause
        this.dsiListener = new CarPlayPlayback(dsiListener);
        this.nullService = new NullDSICarplay(log);
        this.dsi = this.nullService;
        this.setNotification(new int[] {3, 4, 5, 7, 9, 10, 12}, this.dsiListener);
        TouchCursor.setSink(new TouchCursor.Sink() {
            public void touch(int fingers, int x, int y) {
                DSICarplaySafeProxy.this.dsi.postTouchEvent(TOUCHSOURCE_TOUCHSCREEN, fingers,
                        new TouchEvent[] {new TouchEvent(x, y)});
            }
        });
    }

    protected synchronized void addDSIService(DSICarplay dsi) {
        this.dsi = dsi;
        this.newDSIAvailable();
    }

    protected synchronized void removeDSIService() {
        this.dsi = this.nullService;
        TouchCursor.sessionEnded();
        CarPlayPlayback.sessionEnded();
    }

    protected DSIBase getDSI() {
        return this.dsi;
    }

    protected DSIListener getDSIListener() {
        return this.dsiListener;
    }

    public void startService(ServiceConfiguration config) {
        try {
            int width = 0;
            int height = 0;
            if (config.screenResolution == SCREENRESOLUTION_CUSTOM) {
                width = config.xResolution;
                height = config.yResolution;
            }
            if (TouchCursor.sessionStarting(config.xOffset, config.yOffset, width, height)) {
                config.inputFeatures |= INPUTFEATURE_HIGHFIDELITYTOUCH;
            }
        } catch (Throwable t) {
            // Start CarPlay as configured
        }
        this.dsi.startService(config);
    }

    public void postButtonEvent(int button, int state) {
        if (button == BUTTON_SELECT && TouchCursor.knob(state == BUTTONSTATE_PRESSED)) {
            return;
        }
        this.dsi.postButtonEvent(button, state);
    }

    public void postTouchEvent(int source, int fingers, TouchEvent[] events) {
        this.dsi.postTouchEvent(source, fingers, events);
    }

    public void postRotaryEvent(int ticks) {
        TouchCursor.knobTurned();
        this.dsi.postRotaryEvent(isKnobReversed() ? -ticks : ticks);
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
        this.dsi.postCharacterEvent(alternatives, characters);
    }

    public void requestModeChange(ResourceRequest[] resources, AppStateRequest[] appStates, String reason) {
        this.dsi.requestModeChange(resources, appStates, reason);
    }

    public void responseUpdateMode(Resource[] resources, AppState[] appStates) {
        this.dsi.responseUpdateMode(resources, appStates);
    }

    public void responseBTDeactivation() {
        this.dsi.responseBTDeactivation();
    }

    public void requestUI(int ui) {
        this.dsi.requestUI(ui);
    }

    public void requestNightMode(boolean night) {
        this.dsi.requestNightMode(night);
    }

    public void requestSIRIAction(SiriAction action) {
        this.dsi.requestSIRIAction(action.getDSIConstantValue());
    }

    public void responseUpdateMainAudioType(int type) {
        this.dsi.responseUpdateMainAudioType(type);
    }
}
