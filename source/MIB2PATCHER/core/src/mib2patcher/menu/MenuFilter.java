package mib2patcher.menu;

import de.audi.atip.hmi.event.ATIPEvent;
import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.RunnableEvent;
import de.audi.atip.hmi.event.StateMachineEvent;
import de.audi.atip.hmi.event.TouchEvent;
import de.audi.atip.hmi.event.WheelButtonEvent;
import de.esolutions.fw.util.commons.job.BaseJobFilter;
import de.esolutions.fw.util.commons.job.Job;
import mib2patcher.Log;
import mib2patcher.Settings;
import mib2patcher.buttons.KeyRemapper;
import mib2patcher.touchpad.TouchCursor;

/**
 * Sits in the HMI event queue. New class, not part of lsd.jxe.
 *
 * - SK_SE (bottom right soft key) while MENU shows: opens the menu, unless the key is hidden.
 * - BACK on a menu screen: goes up one screen. The event is dropped.
 * - MENU on a menu screen: closes the menu and goes on to the state machine.
 * - Touchpad and key events go to the touchpad cursor first, which takes the
 *   touchpad on the CarPlay screen.
 * - Every key event goes to the BUTTONS key remapper first, except BACK and
 *   MENU while the menu shows, so a remapped BACK or MENU can't lock the menu.
 * - While an update runs (Menu.setLocked), only the knob and the volume work.
 * - SWITCH_TO_TERMINAL_MODE while the menu shows is dropped, so CarPlay can't
 *   take the screen when the phone connects. A key set to CarPlay still opens it.
 *
 * Also runs work from other threads on the HMI thread (post). Every HMI event
 * passes here, so the checks are cheap and never throw.
 */
final class MenuFilter extends BaseJobFilter implements KeyRemapper.Queue {

    // SMEventSystem
    static final int SK_SE = 134;
    private static final int HK_RETURN = 121;
    // KeyEvent key codes of the console BACK and MENU keys
    private static final int KEY_BACK = 15;
    private static final int KEY_MENU = 59;
    private static final int HK_MENU = 1400;
    // SMEventSystem.SWITCH_TO_TERMINAL_MODE: shows CarPlay, also when a phone connects
    private static final int SWITCH_TO_TERMINAL_MODE = 1903;
    // Keys that work while the menu is locked: the knob (from the console), the volume wheel and mute
    private static final int KEY_KNOB = 17;
    private static final int SOURCE_CONSOLE = 1;
    private static final int KEY_VOLUME = 16;
    private static final int KEY_MUTE = 21;
    // Finger moves stay out of the key log: a line takes 20 to 35 ms, which made the touchpad cursor stutter
    private static final int TOUCH_PAD_MOVED_REL = 10912;
    /** Setting of the key log: every key and wheel event goes to hmi.log, to find the codes of new buttons. */
    static final String KEY_LOG = "core.keylog";

    private static volatile boolean keyLog = Settings.isOn(KEY_LOG, false);

    /** Turns the key log on or off. */
    static void setKeyLog(boolean on) {
        Settings.setOn(KEY_LOG, on);
        keyLog = on;
    }

    // Wheel events are KeyEvents with a direction and a step count. Source 4 is the steering wheel (KBD_MFW)
    private static void logKey(KeyEvent key) {
        if (key instanceof WheelButtonEvent) {
            WheelButtonEvent wheel = (WheelButtonEvent) key;
            Log.log("wheel " + wheel.getKeyCode() + " source " + wheel.getKeySource() + " dir " + wheel.getDirection()
                    + " steps " + wheel.getClickCount());
        } else {
            Log.log("key " + key.getKeyCode() + " event " + key.getID() + " source " + key.getKeySource()
                    + " terminal " + key.getTerminalID());
        }
    }

    // A key that takes longer than this goes to the log
    private static final long SLOW_MS = 500;
    // Priority of the last event, used for posted work
    private int lastPriority = 0;

    public void enqueue(Job job, int priority) {
        this.lastPriority = priority;
        Runnable after = null;
        boolean drop = false;
        try {
            Object payload = job.getPayload();
            if (payload instanceof KeyEvent && Menu.isLocked() && !worksWhileLocked((KeyEvent) payload)) {
                if (keyLog) {
                    logKey((KeyEvent) payload);
                }
                return;
            }
            if (keyLog && payload instanceof TouchEvent && ((TouchEvent) payload).getID() != TOUCH_PAD_MOVED_REL) {
                TouchEvent touch = (TouchEvent) payload;
                Log.log("touch " + touch.getID() + " x " + touch.getX() + " y " + touch.getY());
            }
            if ((payload instanceof TouchEvent || payload instanceof KeyEvent)
                    && TouchCursor.intercept((ATIPEvent) payload)) {
                if (keyLog && payload instanceof KeyEvent) {
                    logKey((KeyEvent) payload);
                }
                return;
            }
            if (payload instanceof KeyEvent) {
                if (keyLog) {
                    logKey((KeyEvent) payload);
                }
                KeyEvent key = (KeyEvent) payload;
                if (!keepsMenuKey(key) && KeyRemapper.handle(job, key, priority, this)) {
                    return;
                }
            }
            if (payload instanceof StateMachineEvent) {
                StateMachineEvent event = (StateMachineEvent) payload;
                int id = event.getSMEventID();
                final int terminal = event.getStateMachineID();
                if (keyLog && Menu.isShowing()) {
                    Log.log("state machine event " + id + " terminal " + terminal);
                }
                if (id == SWITCH_TO_TERMINAL_MODE && Menu.isShowing() && !Menu.isCarPlayAllowed()) {
                    // CarPlay would take the screen from the menu, e.g. when the phone connects
                    drop = true;
                    Log.log("CarPlay kept from opening over the menu");
                } else if (id == SK_SE && Menu.softKeyShown() && Menu.currentScreenId() == Menu.SCREEN_MENU) {
                    after = new Runnable() {
                        public void run() {
                            Menu.openMain(terminal);
                        }
                    };
                } else if (id == HK_RETURN && Menu.isShowing()) {
                    // BACK comes once per terminal: every copy is dropped, the menu's terminal goes back
                    drop = true;
                    if (Menu.isShowing(terminal)) {
                        final long seen = System.currentTimeMillis();
                        after = new Runnable() {
                            public void run() {
                                long start = System.currentTimeMillis();
                                Menu.back(terminal);
                                logIfSlow("back", seen, start);
                            }
                        };
                    }
                } else if (id == HK_MENU && Menu.isShowing(terminal)) {
                    after = new Runnable() {
                        public void run() {
                            Menu.close(terminal);
                        }
                    };
                }
            }
        } catch (Throwable t) {
            Log.log("menu filter failed", t);
        }
        if (!drop) {
            super.enqueue(job, priority);
        }
        if (after != null) {
            super.enqueue(new Job(new RunnableEvent(after)), priority);
        }
    }

    // Splits a slow key into time spent waiting behind other HMI events and time of our own work
    private static void logIfSlow(String what, long seen, long start) {
        long end = System.currentTimeMillis();
        if (end - seen > SLOW_MS) {
            Log.log(what + " took " + (end - seen) + " ms: " + (start - seen) + " ms in the HMI queue, "
                    + (end - start) + " ms in the menu");
        }
    }

    // BACK and MENU of the console stay stock while the menu shows
    private static boolean worksWhileLocked(KeyEvent key) {
        int code = key.getKeyCode();
        return (code == KEY_KNOB && key.getKeySource() == SOURCE_CONSOLE) || code == KEY_VOLUME || code == KEY_MUTE;
    }

    private static boolean keepsMenuKey(KeyEvent event) {
        int code = event.getKeyCode();
        return (code == KEY_BACK || code == KEY_MENU) && Menu.isShowing();
    }

    /** Puts a key event the remapper held back into the queue after all. */
    public void passOn(Job job, int priority) {
        super.enqueue(job, priority);
    }

    /** Runs work on the HMI event thread, after the events already queued. */
    void post(Runnable work) {
        super.enqueue(new Job(new RunnableEvent(work)), this.lastPriority);
    }
}
