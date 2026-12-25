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
import mib2patcher.Screenshot;
import mib2patcher.carplay.CarPlayListener;

/**
 * Gives keys their BUTTONS function in the HMI event queue. New class, not
 * part of lsd.jxe.
 *
 * The menu's event filter hands every key event here first. A remapped key's
 * press and release are dropped; a key function sends its own press and
 * release instead, so holding a key holds the new one too, and an action runs
 * on the press. Events this class sends pass through unchanged.
 *
 * With the wheels swapped, a volume wheel turn or press is sent as the left
 * wheel's and the other way round, unless the press has a function of its own.
 * A reversed wheel's turns are sent the other way round (directions 0 and 1),
 * and so are the MMI knob's while it is reversed on the MMI's screens.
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
 * nothing, as the main screen's hard key buttons never see it. Previous and
 * next always go on terminal 0: the radio ignores a skip from a terminal whose
 * power state is off, and terminal 1 never gets one.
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
    // Key sent for each swapped wheel press that is down, by code * 100 + source
    private static final Hashtable SWAPPED = new Hashtable();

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
                return wheel((WheelButtonEvent) event);
            }
            int code = event.getKeyCode();
            int source = event.getKeySource();
            if (source == Buttons.SOURCE_STEERING_WHEEL
                    && (code == Function.KEY_PTT_LONGPRESSED || code == Function.KEY_PTT_DOUBLEPRESSED)) {
                return voiceExtra(event, code, queue);
            }
            int index = Buttons.keyIndex(code, source);
            if (index == Buttons.VOICE) {
                return voice(job, event, priority);
            }
            Integer down = new Integer(code * 100 + source);
            int id = event.getID();
            if (id == KEY_PRESSED) {
                DOWN.remove(down);
                SWAPPED.remove(down);
                int function = index < 0 ? Function.STOCK : Buttons.get().function(index, CarPlay.isShowing());
                if (function != Function.STOCK && start(function, index, event)) {
                    DOWN.put(down, new Integer(function));
                    return true;
                }
                int swapped = swappedPress(code, source);
                if (swapped != 0 && post(swapped, source, KEY_PRESSED, event)) {
                    SWAPPED.put(down, new Integer(swapped));
                    return true;
                }
                return false;
            }
            if (id == KEY_RELEASED) {
                Integer swapped = (Integer) SWAPPED.remove(down);
                if (swapped != null) {
                    post(swapped.intValue(), source, KEY_RELEASED, event);
                    return true;
                }
                Integer function = (Integer) DOWN.remove(down);
                if (function == null) {
                    return false;
                }
                finish(function.intValue(), event);
                return true;
            }
            // Repeats and other events of a remapped key that is down
            return DOWN.containsKey(down) || SWAPPED.containsKey(down);
        } catch (Throwable t) {
            Log.log("buttons: key " + event.getKeyCode() + " left stock", t);
            return false;
        }
    }

    // The press the other wheel sends while the wheels are swapped, or 0
    private static int swappedPress(int code, int source) {
        if (source != Buttons.SOURCE_STEERING_WHEEL || !Buttons.get().swapWheels()) {
            return 0;
        }
        if (code == Function.KEY_MUTE) {
            return Function.KEY_LEFT_WHEEL;
        }
        return code == Function.KEY_LEFT_WHEEL ? Function.KEY_MUTE : 0;
    }

    // Sends a steering wheel turn as the other wheel's while swapped, and a turn the other way while reversed
    private static boolean wheel(WheelButtonEvent event) {
        int code = event.getKeyCode();
        int source = event.getKeySource();
        boolean knob = code == Function.WHEEL_KNOB && source == Buttons.SOURCE_CONSOLE;
        boolean steering = source == Buttons.SOURCE_STEERING_WHEEL
                && (code == Function.WHEEL_VOLUME || code == Function.WHEEL_LEFT);
        if (!knob && !steering) {
            return false;
        }
        Buttons buttons = Buttons.get();
        boolean swap = steering && buttons.swapWheels();
        boolean reverse = knob ? buttons.reversesKnob(false) : buttons.reversesWheel(code);
        if (!swap && !reverse) {
            return false;
        }
        int other = !swap ? code : code == Function.WHEEL_VOLUME ? Function.WHEEL_LEFT : Function.WHEEL_VOLUME;
        int direction = event.getDirection();
        if (reverse && (direction == 0 || direction == 1)) {
            direction = 1 - direction;
        }
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return false;
            }
            HMIService hmi = framework.getHMIService();
            int terminalId = event.getTerminalID();
            WheelButtonEvent swapped = new WheelButtonEvent(hmi.getRootWindow(terminalId), event.getID(), 0L, other,
                    direction, event.getClickCount(), terminalId, event.getKeySource());
            remember(swapped);
            hmi.getEventDispatcher().postEvent(swapped);
            return true;
        } catch (Throwable t) {
            Log.log("buttons: wheel " + code + " not swapped", t);
            return false;
        }
    }

    private static boolean voice(Job job, KeyEvent event, int priority) {
        int id = event.getID();
        if (id == KEY_PRESSED) {
            int function = Buttons.get().function(Buttons.VOICE, CarPlay.isShowing());
            if (function == Function.STOCK || function == Function.CALL && !CarPlay.hasCall()) {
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
        if (function == Function.STOCK || function == Function.CALL && !CarPlay.hasCall()) {
            return false;
        }
        // The release that follows has no press of its own
        voiceState = SWALLOW_RELEASE;
        // The first press of a double press already answered or hung up
        if (function != Function.CALL && start(function, Buttons.VOICE, event)) {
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
            case Function.PLAY_PAUSE:
                return playPause(event);
            case Function.SCREENSHOT:
                Screenshot.take(MAIN_TERMINAL);
                return true;
            case Function.CALL:
                return CarPlay.answerOrHangUp();
            default:
                int ui = Function.carPlayScreen(function);
                return ui != 0 && CarPlay.openScreen(MAIN_TERMINAL, ui, lightTel);
        }
    }

    // Pause or play on the iPhone while CarPlay is connected, else a press of mute
    private static boolean playPause(KeyEvent event) {
        int button = CarPlayListener.isPlaying() ? CarPlay.BUTTON_PAUSE : CarPlay.BUTTON_PLAY;
        if (CarPlay.pressButton(button)) {
            Log.log("buttons: CarPlay button " + button + " sent");
            return true;
        }
        Log.log("buttons: no CarPlay, play/pause sends mute");
        int source = Function.source(Function.MUTE);
        return post(Function.KEY_MUTE, source, KEY_PRESSED, event)
                && post(Function.KEY_MUTE, source, KEY_RELEASED, event);
    }

    /** Ends a function on the release: sends its key's release. Actions have nothing to end. */
    private static void finish(int function, KeyEvent event) {
        int key = Function.key(function);
        if (key != 0) {
            post(key, Function.source(function), KEY_RELEASED, event);
        }
    }

    // Marks an event sent here, so it passes through when it comes back
    private static void remember(KeyEvent event) {
        if (POSTED.size() >= MAX_POSTED) {
            POSTED.removeElementAt(0);
        }
        POSTED.addElement(event);
    }

    // The terminal the firmware gives keys from source: the original's if it came from there.
    // Previous and next go to the main screen's, the only one the radio takes them from
    private static int terminal(IFrameworkAccess framework, int key, int source, KeyEvent original) {
        if (key == Function.KEY_PREV || key == Function.KEY_NEXT) {
            return MAIN_TERMINAL;
        }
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
            int terminalId = terminal(framework, key, source, original);
            KeyEvent event = new KeyEvent(hmi.getRootWindow(terminalId), id, framework.getMonotonicTime(), key,
                    terminalId, source);
            remember(event);
            hmi.getEventDispatcher().postEvent(event);
            return true;
        } catch (Throwable t) {
            Log.log("buttons: key " + key + " not sent", t);
            return false;
        }
    }
}
