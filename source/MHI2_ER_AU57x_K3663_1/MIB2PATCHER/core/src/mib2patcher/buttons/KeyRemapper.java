package mib2patcher.buttons;

import java.util.Hashtable;
import java.util.Vector;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.HMIService;
import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.WheelButtonEvent;
import de.esolutions.fw.util.commons.job.Job;
import mib2patcher.Log;
import mib2patcher.Patcher;

/**
 * Gives keys their BUTTONS function in the HMI event queue. New class, not
 * part of lsd.jxe.
 *
 * The menu's event filter hands every key event here first. A remapped key's
 * press and release are dropped; a key function sends its own press and
 * release instead, so holding a key holds the new one too, and an action runs
 * on the press. Events this class sends pass through unchanged.
 *
 * The voice button keeps its long press: a remapped press is held back until
 * the release. If the key panel reports a long press first, the held press
 * goes on to voice control after all, followed by the long press. A double
 * press runs the function once more. Ported from the v1 JOKERBTN patch.
 *
 * A key is sent on the terminal the firmware gives its source
 * (KbdListener.updateKey, KeyMap.kbdID2termID): center control keys on the
 * main screen's terminal 0, steering wheel keys on terminal 1 when the
 * cluster speaks Kombi protocol 1. A center control key on terminal 1 does
 * nothing, as the main screen's hard key buttons never see it.
 */
public final class KeyRemapper {

    /** Where a held key event goes when it turns out to be stock after all. */
    public interface Queue {
        void passOn(Job job, int priority);
    }

    // de.audi.atip.hmi.event.KeyEvent ids
    private static final int KEY_PRESSED = 10401;
    private static final int KEY_RELEASED = 10402;

    // Voice button states
    private static final int IDLE = 0;
    private static final int HELD = 1;
    private static final int FORWARDED = 2;
    private static final int SWALLOW_RELEASE = 3;

    // The main screen's terminal, and the cluster's (KeyMap.kbdID2termID)
    private static final int MAIN_TERMINAL = 0;
    private static final int CLUSTER_TERMINAL = 1;
    // IFrameworkAccess.getKombiProtocol value that puts steering wheel keys on the cluster's terminal
    private static final int KOMBI_PROTOCOL_CLUSTER_KEYS = 1;

    // Events sent here, passed through when they come back; more than this means some never did
    private static final int MAX_POSTED = 32;

    private static final Vector POSTED = new Vector();
    // Function of each remapped key that is down, by code * 100 + source
    private static final Hashtable DOWN = new Hashtable();

    private static int voiceState = IDLE;
    private static Job heldJob = null;
    private static int heldPriority = 0;
    private static int heldFunction = Function.STOCK;

    private KeyRemapper() {
    }

    /**
     * Handles a key event. True if it was dropped or held, false if it goes
     * on as usual. Never throws.
     */
    public static synchronized boolean handle(Job job, KeyEvent event, int priority, Queue queue) {
        try {
            if (POSTED.removeElement(event)) {
                return false;
            }
            if (event instanceof WheelButtonEvent) {
                return false;
            }
            int code = event.getKeyCode();
            int source = event.getKeySource();
            if (source == Buttons.SOURCE_STEERING_WHEEL
                    && (code == Function.KEY_PTT_LONGPRESSED || code == Function.KEY_PTT_DOUBLEPRESSED)) {
                return voiceExtra(event, code, queue);
            }
            int index = Buttons.keyIndex(code, source);
            if (index < 0) {
                return false;
            }
            if (index == Buttons.VOICE) {
                return voice(job, event, priority);
            }
            Integer down = new Integer(code * 100 + source);
            int id = event.getID();
            if (id == KEY_PRESSED) {
                int function = Buttons.get().function(index, CarPlay.isShowing());
                if (function == Function.STOCK || !start(function, index, event)) {
                    DOWN.remove(down);
                    return false;
                }
                DOWN.put(down, new Integer(function));
                return true;
            }
            if (id == KEY_RELEASED) {
                Integer function = (Integer) DOWN.remove(down);
                if (function == null) {
                    return false;
                }
                finish(function.intValue(), event);
                return true;
            }
            // Repeats and other events of a remapped key that is down
            return DOWN.containsKey(down);
        } catch (Throwable t) {
            Log.log("buttons: key " + event.getKeyCode() + " left stock", t);
            return false;
        }
    }

    private static boolean voice(Job job, KeyEvent event, int priority) {
        int id = event.getID();
        if (id == KEY_PRESSED) {
            int function = Buttons.get().function(Buttons.VOICE, CarPlay.isShowing());
            if (function == Function.STOCK) {
                voiceState = FORWARDED;
                return false;
            }
            voiceState = HELD;
            heldJob = job;
            heldPriority = priority;
            heldFunction = function;
            return true;
        }
        if (id == KEY_RELEASED) {
            int state = voiceState;
            voiceState = IDLE;
            if (state == HELD) {
                heldJob = null;
                if (start(heldFunction, Buttons.VOICE, event)) {
                    finish(heldFunction, event);
                }
                return true;
            }
            return state == SWALLOW_RELEASE;
        }
        return voiceState == HELD || voiceState == SWALLOW_RELEASE;
    }

    // Long and double press of the voice button
    private static boolean voiceExtra(KeyEvent event, int code, Queue queue) {
        if (code == Function.KEY_PTT_LONGPRESSED) {
            if (voiceState == HELD) {
                // A long press after all: voice control gets the press first
                Job job = heldJob;
                heldJob = null;
                voiceState = FORWARDED;
                queue.passOn(job, heldPriority);
            }
            return false;
        }
        if (event.getID() != KEY_PRESSED) {
            return false;
        }
        int function = Buttons.get().function(Buttons.VOICE, CarPlay.isShowing());
        if (function == Function.STOCK) {
            return false;
        }
        // The release that follows has no press of its own
        voiceState = SWALLOW_RELEASE;
        if (start(function, Buttons.VOICE, event)) {
            finish(function, event);
        }
        return true;
    }

    /** Runs a function on the press: sends its key's press, or runs its action. False if it can't run. */
    private static boolean start(int function, int index, KeyEvent event) {
        int key = Function.key(function);
        if (key != 0) {
            return post(key, Function.source(function), KEY_PRESSED, event);
        }
        boolean lightTel = index == Buttons.TEL;
        switch (function) {
            case Function.NOTHING:
                return true;
            case Function.CARPLAY:
                return CarPlay.open(MAIN_TERMINAL, lightTel);
            default:
                int ui = Function.carPlayScreen(function);
                return ui != 0 && CarPlay.openScreen(MAIN_TERMINAL, ui, lightTel);
        }
    }

    /** Ends a function on the release: sends its key's release. Actions have nothing to end. */
    private static void finish(int function, KeyEvent event) {
        int key = Function.key(function);
        if (key != 0) {
            post(key, Function.source(function), KEY_RELEASED, event);
        }
    }

    // The terminal the firmware gives keys from source: the original's if it came from there
    private static int terminal(IFrameworkAccess framework, int source, KeyEvent original) {
        if (source == original.getKeySource()) {
            return original.getTerminalID();
        }
        if (source == Buttons.SOURCE_STEERING_WHEEL && framework.getKombiProtocol() == KOMBI_PROTOCOL_CLUSTER_KEYS) {
            return CLUSTER_TERMINAL;
        }
        return MAIN_TERMINAL;
    }

    // Sends a key event on the terminal of its source, the way KbdListener sends real ones
    private static boolean post(int key, int source, int id, KeyEvent original) {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return false;
            }
            HMIService hmi = framework.getHMIService();
            int terminalId = terminal(framework, source, original);
            KeyEvent event = new KeyEvent(hmi.getRootWindow(terminalId), id, framework.getMonotonicTime(), key,
                    terminalId, source);
            if (POSTED.size() >= MAX_POSTED) {
                POSTED.removeElementAt(0);
            }
            POSTED.addElement(event);
            hmi.getEventDispatcher().postEvent(event);
            return true;
        } catch (Throwable t) {
            Log.log("buttons: key " + key + " not sent", t);
            return false;
        }
    }
}
