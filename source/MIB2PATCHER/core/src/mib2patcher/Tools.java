package mib2patcher;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.HMIService;
import de.audi.atip.hmi.event.KeyEvent;

/**
 * Open GEM, open the red engineering menu, restart CarPlay, reboot. New class, not
 * part of lsd.jxe. Ported from the v1 MENUSCREEN patch (MenuScreenActions).
 *
 * GEM opens the way its key combination does in de.audi.tghu.fwkbd.ComboKeyDetector:
 * SETUP+CAR starts the AppDevelopment bundle and posts KEY_SET_CAR.
 * The red engineering menu fires HK_SETUP_RETURN on the System state machine,
 * the event its KEY_SET_BACK hard key ends up as.
 * Restart CarPlay switches the USB power of the media connector off and on
 * with the firmware's own scripts, the same as unplugging the phone.
 * Reboot asks the firmware's power manager to restart the unit
 * (IPowerManager.rebootSystem, as the red engineering menu's import does). The
 * RCC's mib2_ioc_flash reboot, which M.I.B. uses, switched the MMI off and it
 * did not come back.
 *
 * Each returns a line for the screen. None throws.
 */
public final class Tools {

    // de.audi.atip.hmi.event.KeyEvent
    private static final int KEY_PRESSED = 10401;
    private static final int KEY_SET_CAR = 25;
    // KeyMap.keySourceTable entry the combo keys use (key panel)
    private static final int KEY_SOURCE_PANEL = 1;
    // SMEventSystem.HK_SETUP_RETURN: state 165 (parent of MENU) goes to the red engineering menu (162)
    private static final int HK_SETUP_RETURN = 151;
    // Bundle the SETUP+CAR combo starts before GEM can open
    private static final String GEM_BUNDLE = "AppDevelopment";

    private static final String USB_POWER_CYCLE = "trap '' HUP INT PIPE TERM; "
            + "/bin/sh /etc/scripts/disable_usb_pwr_0.sh > /dev/null 2>&1; "
            + "sleep 3; "
            + "/bin/sh /etc/scripts/enable_usb_pwr_0.sh > /dev/null 2>&1";
    private static final String SYNC = "PATH=/proc/boot:/sbin:/bin:/usr/bin:/usr/sbin:$PATH; sync";
    // How long the unit has to go down before the screen says it didn't
    private static final long REBOOT_WAIT_MS = 30000;
    // Ignore presses while a restart runs (power off, 3 s, power on, phone reconnects)
    private static final long RESTART_LOCK_MS = 15000;

    private static long restartStartedAt = 0;

    private Tools() {
    }

    /** Opens GEM like SETUP+CAR. */
    public static String openGem(int terminalId) {
        try {
            IFrameworkAccess framework = Patcher.framework();
            framework.getStartupMgr().requestStartBundle(GEM_BUNDLE);
            HMIService hmi = framework.getHMIService();
            hmi.getEventDispatcher().postEvent(new KeyEvent(hmi.getRootWindow(terminalId), KEY_PRESSED,
                    framework.getMonotonicTime(), KEY_SET_CAR, terminalId, KEY_SOURCE_PANEL));
            Log.log("GEM requested on terminal " + terminalId);
            return "Opening GEM...";
        } catch (Throwable t) {
            Log.log("opening GEM failed", t);
            return "Could not open GEM";
        }
    }

    /** Opens the red engineering menu like its key combination. */
    public static String openRem(int terminalId) {
        try {
            Patcher.framework().getHMIService().fireSMEvent(terminalId, HK_SETUP_RETURN);
            Log.log("red engineering menu requested on terminal " + terminalId);
            return "Opening the red engineering menu...";
        } catch (Throwable t) {
            Log.log("opening the red engineering menu failed", t);
            return "Could not open the red engineering menu";
        }
    }

    /** Starts the USB power cycle in the background. */
    public static String restartCarPlay() {
        long now = System.currentTimeMillis();
        synchronized (Tools.class) {
            if (now - restartStartedAt < RESTART_LOCK_MS && now >= restartStartedAt) {
                return "CarPlay restart already running";
            }
            restartStartedAt = now;
        }
        try {
            Thread worker = new Thread(new Runnable() {
                public void run() {
                    try {
                        Log.log("CarPlay restart: USB power off");
                        Process p = Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", USB_POWER_CYCLE});
                        int exit = p.waitFor();
                        Log.log("CarPlay restart: USB power on, exit " + exit);
                    } catch (Throwable t) {
                        Log.log("CarPlay restart failed", t);
                    }
                }
            }, "MIB2PatcherCarPlayRestart");
            worker.setDaemon(true);
            worker.start();
            return "Restarting CarPlay, back in about 20 s";
        } catch (Throwable t) {
            Log.log("CarPlay restart failed", t);
            return "Could not restart CarPlay";
        }
    }

    /**
     * Reboots the unit. Blocks until it goes down, so not on the HMI thread.
     * Returns a line for the screen if it did not go down within 30 s.
     */
    public static String reboot() {
        try {
            Log.log("reboot requested");
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return "Reboot failed";
            }
            Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", SYNC}).waitFor();
            framework.getPowerMgr().rebootSystem();
            Log.log("reboot asked from the power manager");
            Thread.sleep(REBOOT_WAIT_MS);
            Log.log("still running " + REBOOT_WAIT_MS / 1000 + " s after the reboot request");
            return "The MMI did not restart";
        } catch (Throwable t) {
            Log.log("reboot failed", t);
            return "Reboot failed";
        }
    }
}
