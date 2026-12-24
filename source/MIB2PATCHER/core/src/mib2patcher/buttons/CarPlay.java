package mib2patcher.buttons;

import de.audi.atip.base.IFrameworkAccess;
import mib2patcher.Log;
import mib2patcher.Patcher;
import mib2patcher.carplay.CarPlayListener;
import mib2patcher.menu.Menu;
import org.dsi.ifc.carplay.DSICarplay;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;

/**
 * Opens CarPlay and its screens for key functions. New class, not part of
 * lsd.jxe. Ported from the v1 TEL2ACP patch (HardKeyManager).
 */
final class CarPlay {

    // DSICarplay.UI_*: screens the iPhone can be asked to show
    static final int UI_HOME = 1;
    static final int UI_PHONE = 2;
    static final int UI_NAVIGATION = 3;
    static final int UI_MEDIA = 4;
    static final int UI_MEDIA_NOWPLAYING = 5;
    // DSICarplay.BUTTON_PAUSE and BUTTON_PLAY, which the firmware's own media keys send
    // (CarplayDSIController.mapButtonId). The iPhone ignores BUTTON_PLAY_PAUSE (15).
    static final int BUTTON_PAUSE = 18;
    static final int BUTTON_PLAY = 19;
    // The states postButtonEvent takes
    private static final int BUTTON_PRESSED = 0;
    private static final int BUTTON_RELEASED = 1;

    // System state machine event that shows terminal mode (SMEventSystem)
    private static final int SWITCH_TO_TERMINAL_MODE = 1903;
    // Terminal mode app id 24, screens 240000..240009 (TerminalModeScreenFactory)
    private static final int SCREEN_APP_DIVISOR = 10000;
    private static final int TERMINAL_MODE_APP_ID = 24;
    // ICoreSystemModelBank.ACTIVE_SMARTPHONE_DEVICE_CHOICE: 1 while a CarPlay device is active
    // (2 Android Auto, 0 none), set by TMDeviceControl
    private static final int ACTIVE_SMARTPHONE_DEVICE_CHOICE = 1122;
    private static final int ACTIVE_DEVICE_CARPLAY = 1;
    private static final String DSI_CARPLAY = "org.dsi.ifc.carplay.DSICarplay";
    // Button model of the steering wheel's CarPlay phone key (MFLPhoneButtonsListener):
    // CarPlay's one call key, which answers a ringing call and hangs up a running one
    private static final int HMI_PHONE_BUTTON = 240020;
    // Key light id of TEL, as the phone state machine passes it to KbdService
    private static final int HK_LIGHT_TEL = 4;

    private CarPlay() {
    }

    /** True while a CarPlay / terminal mode screen shows. Never throws. */
    static boolean isShowing() {
        try {
            IFrameworkAccess framework = Patcher.framework();
            return framework != null
                    && framework.getHMIService().getCurrentScreenID() / SCREEN_APP_DIVISOR == TERMINAL_MODE_APP_ID;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Shows CarPlay, and lights TEL when TEL opened it: the terminal mode state
     * never sets a key light itself. Never throws.
     */
    static boolean open(int terminalId, boolean lightTel) {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return false;
            }
            if (!isShowing()) {
                Menu.allowCarPlay();
                framework.getHMIService().fireSMEvent(terminalId, SWITCH_TO_TERMINAL_MODE);
            }
            if (lightTel) {
                framework.getKbdService().setHKIlluminationExclusive(terminalId, HK_LIGHT_TEL, true);
            }
            return true;
        } catch (Throwable t) {
            Log.log("buttons: CarPlay not opened", t);
            return false;
        }
    }

    /**
     * Asks the iPhone to show one of its CarPlay screens, and shows CarPlay.
     * Only while a CarPlay device is active, so Android Auto and the no-device
     * screen are left alone. Never throws.
     */
    static boolean openScreen(int terminalId, int ui, boolean lightTel) {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (!isActive(framework)) {
                return false;
            }
            BundleContext context = framework.getBundleCxt();
            ServiceReference ref = context.getServiceReference(DSI_CARPLAY);
            if (ref == null) {
                return false;
            }
            try {
                DSICarplay carplay = (DSICarplay) context.getService(ref);
                if (carplay == null) {
                    return false;
                }
                carplay.requestUI(ui);
            } finally {
                context.ungetService(ref);
            }
            return open(terminalId, lightTel);
        } catch (Throwable t) {
            Log.log("buttons: CarPlay screen not opened", t);
            return false;
        }
    }

    /**
     * Sends a press and release of a media button to the iPhone, as a CarPlay
     * steering wheel button would. Only while a CarPlay device is active.
     * Never throws.
     */
    static boolean pressButton(int button) {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (!isActive(framework)) {
                return false;
            }
            BundleContext context = framework.getBundleCxt();
            ServiceReference ref = context.getServiceReference(DSI_CARPLAY);
            if (ref == null) {
                return false;
            }
            try {
                DSICarplay carplay = (DSICarplay) context.getService(ref);
                if (carplay == null) {
                    return false;
                }
                carplay.postButtonEvent(button, BUTTON_PRESSED);
                carplay.postButtonEvent(button, BUTTON_RELEASED);
            } finally {
                context.ungetService(ref);
            }
            return true;
        } catch (Throwable t) {
            Log.log("buttons: CarPlay button " + button + " not sent", t);
            return false;
        }
    }

    /** True while CarPlay has a call. */
    static boolean hasCall() {
        return CarPlayListener.hasCall();
    }

    /**
     * Presses the CarPlay phone key: answers a ringing call, hangs up a running
     * one. False when there is no call. Never throws.
     */
    static boolean answerOrHangUp() {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null || !CarPlayListener.hasCall()) {
                return false;
            }
            Object model = framework.getHmiServiceApp().getButtonModel(HMI_PHONE_BUTTON);
            if (model == null) {
                return false;
            }
            Class[] types = new Class[] {Integer.TYPE, Integer.TYPE};
            Object[] args = new Object[] {new Integer(0), new Integer(0)};
            model.getClass().getMethod("keyPressed", types).invoke(model, args);
            model.getClass().getMethod("keyReleased", types).invoke(model, args);
            return true;
        } catch (Throwable t) {
            Log.log("buttons: call key not sent", t);
            return false;
        }
    }

    /** True while a CarPlay device is connected and active. */
    static boolean isActive(IFrameworkAccess framework) {
        return framework != null && framework.getHmiServiceApp().getChoiceModel(ACTIVE_SMARTPHONE_DEVICE_CHOICE)
                .getValue() == ACTIVE_DEVICE_CARPLAY;
    }
}
