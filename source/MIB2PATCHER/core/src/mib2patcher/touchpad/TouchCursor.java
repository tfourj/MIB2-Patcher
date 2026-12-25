/*
 * Cursor behaviour after CursorPad.java of mib2q-carplay-rgi
 * (https://github.com/luka-dev/mib2q-carplay-rgi), touchpad handling after
 * the v1 TOUCHCURSOR patch.
 *
 * Copyright (c) 2026 LuKa (@LuKa_dev)
 * Copyright (c) 2026 TfourJ
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See LICENSE.
 */
package mib2patcher.touchpad;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.KbdService;
import de.audi.atip.hmi.event.ATIPEvent;
import de.audi.atip.hmi.event.JoystickEvent;
import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.RunnableEvent;
import de.audi.atip.hmi.event.TimerSyncer;
import de.audi.atip.hmi.event.TouchEvent;
import de.audi.atip.timer.Timer;
import de.audi.atip.timer.TimerListener;
import mib2patcher.Log;
import mib2patcher.Patcher;

/**
 * The touchpad cursor on the CarPlay screen. New class, not part of lsd.jxe.
 *
 * The CarPlay DSI wrapper (DSICarplayLoggingDecorator) tells it when a
 * session starts and gives it the touchscreen to send touches to, and
 * CarPlaySession tells it when the session ends. The menu's event filter hands
 * it every HMI event first. While the module is on, a session runs with the
 * touchscreen and the CarPlay screen shows:
 *
 * - The first touchpad press switches the keypanel to map panning, which
 *   reports finger moves (TOUCH_PAD_MOVED_REL) instead of focus keys.
 * - As in rgi, a deliberate slide wakes the hidden ring where it was (in the
 *   middle after 10 s without use), and later moves it. A tap shows it, or
 *   clicks under it with Tap to click on.
 * - Pressing the knob while the ring shows clicks under it, holding it
 *   drags. With the ring hidden, the knob works as stock. A knob press right
 *   after the ring woke, or a knob turn, hides it and goes to CarPlay as
 *   stock; finger moves in the next 250 ms don't wake it.
 * - With Scroll at right edge on, a slide up or down that starts at the right
 *   edge of the touchpad scrolls under the ring, which stays where it is.
 * - The ring fades from 3.8 s without use and hides at 4.5 s.
 * - Touchpad keys and the joystick event of a press near the pad edge are
 *   swallowed, so CarPlay's focus doesn't move too.
 *
 * Android Auto shows on the same screen. DSIAndroidAuto2LoggingDecorator
 * starts its sessions.
 *
 * Everywhere else every event passes as stock. Events arrive on any thread:
 * whether one is swallowed is decided at once, the work runs on the HMI
 * thread as a posted event.
 */
public final class TouchCursor {

    /** What a session is of, as the log names it. */
    public static final String CARPLAY = "CarPlay";
    public static final String ANDROID_AUTO = "Android Auto";

    /** Receives touches for the phone, set by the DSI wrapper of the session. */
    public interface Sink {
        void touch(int fingers, int x, int y);
    }

    // Screen ID of the CarPlay screen, which Android Auto uses too
    private static final int CARPLAY_SCREEN = 240000;
    // KbdService.RECOGNIZERMODE_MAP_PANNING, which sends finger moves
    private static final int MODE_MAP_PANNING = 6;
    private static final int TERMINAL = 0;

    // de.audi.atip.hmi.event.TouchEvent IDs
    private static final int TOUCH_PAD_PRESSED = 10904;
    private static final int TOUCH_PAD_RELEASED = 10905;
    private static final int TOUCH_PAD_TAPPED = 10906;
    private static final int TOUCH_PAD_DOUBLETAPPED = 10907;
    private static final int TOUCH_PAD_CHARS_RECOGNIZED = 10908;
    private static final int TOUCH_PAD_APPROACHED = 10909;
    private static final int TOUCH_PAD_ABANDONED = 10910;
    // Two finger press, drag and palm in the firmware's KbdListener, never seen from the C7 pad yet
    private static final int TOUCH_PAD_MOVED_ABS = 10911;
    private static final int TOUCH_PAD_MOVED_REL = 10912;
    private static final int TOUCH_PAD_SCROLL = 10913;
    private static final int TOUCH_PAD_PALM = 10914;
    private static final int LOGGED_MULTI_TOUCHES = 20;
    private static final int LOGGED_EDGE_PRESSES = 20;
    // A press from here to the right edge (255) starts a scroll. 1 of 92 logged presses was here by chance
    private static final int SCROLL_EDGE_X = 200;

    // KeyEvent key source of the touchpad and its encoder keys
    private static final int KBD_TOUCHPAD = 9;
    private static final int KEY_TP_ENCODER_X = 64;
    private static final int KEY_TP_ENCODER_Y = 65;
    // The joystick event of a press near the pad edge comes about 20 ms after the press
    private static final long JOYSTICK_AFTER_PRESS_MS = 150;

    // rgi: wake on a slide of about 1.85 mm, not on a touch
    private static final int WAKE_STEPS = 3;
    // rgi: fade from 3.8 s, hide at 4.5 s, wake in the middle after 10 s without use
    private static final long FADE_START_MS = 3800;
    private static final long HIDE_MS = 4500;
    private static final long RECENTER_IDLE_MS = 10000;
    // rgi: no wake right after the knob is used, no click right after a wake
    private static final long STOCK_INPUT_WAKE_GUARD_MS = 250;
    private static final long WAKE_CLICK_GUARD_MS = 200;
    private static final long TICK_MS = 100;

    // Set by the proxy
    private static volatile Sink sink = null;
    private static volatile boolean session = false;
    private static volatile String phone = CARPLAY;
    private static volatile boolean touchscreen = false;
    private static volatile int windowX = 20;
    private static volatile int windowY = 5;
    private static volatile int windowWidth = 780;
    private static volatile int windowHeight = 468;

    // Read on any thread, written on the HMI thread unless noted
    private static volatile boolean visible = false;
    private static volatile long wakeTime = 0;
    // Written where the event arrives
    private static volatile long lastPress = 0;
    private static volatile boolean knobConsumed = false;
    private static volatile boolean modeLost = false;
    private static volatile boolean onCarPlay = false;
    // Set once the log has the first touchpad event of a session
    private static volatile boolean touchLogged = false;
    private static volatile int multiTouchesLogged = 0;

    // Only used on the HMI thread
    private static final Ring RING = new Ring();
    private static Gestures gestures = null;
    private static boolean modeSet = false;
    private static int wakeTravel = 0;
    // The finger went down at the right edge
    private static boolean edgePress = false;
    private static int edgeMoves = 0;
    private static int edgePressesLogged = 0;
    private static long lastInput = 0;
    private static long guardUntil = 0;
    private static Timer tick = null;
    private static boolean failureLogged = false;

    private TouchCursor() {
    }

    // ---- From the DSI wrappers and CarPlaySession

    public static void setSink(Sink newSink) {
        sink = newSink;
    }

    /**
     * A session of newPhone starts in this window. Returns true if it must get
     * a touchscreen for the cursor's touches. Never throws.
     */
    public static boolean sessionStarting(String newPhone, int x, int y, int width, int height) {
        try {
            windowX = x;
            windowY = y;
            if (width > 0 && height > 0) {
                windowWidth = width;
                windowHeight = height;
            }
            touchscreen = Touchpad.get().isOn();
            touchLogged = false;
            multiTouchesLogged = 0;
            phone = newPhone;
            session = true;
            Log.log("touchpad: " + phone + " session started, cursor " + (touchscreen ? "on" : "off") + ", window "
                    + windowWidth + "x" + windowHeight + " at " + windowX + "," + windowY);
            post(new Runnable() {
                public void run() {
                    // A new session starts in the terminal mode app's keypanel mode, and maybe another window
                    modeSet = false;
                    gestures = null;
                }
            });
            return touchscreen;
        } catch (Throwable t) {
            failed(t);
            return false;
        }
    }

    /** The DSI service of endedPhone went away. Another phone's session goes on. Never throws. */
    public static void sessionEnded(String endedPhone) {
        if (!endedPhone.equals(phone)) {
            return;
        }
        if (session) {
            Log.log("touchpad: " + phone + " session ended");
        }
        session = false;
        post(new Runnable() {
            public void run() {
                hide();
            }
        });
    }

    /**
     * The knob was pressed or released in CarPlay. Returns true if the cursor
     * took it and CarPlay must not get it as a select. Never throws.
     */
    public static boolean knob(boolean pressed) {
        try {
            if (!pressed) {
                if (!knobConsumed) {
                    return false;
                }
                knobConsumed = false;
                post(new Runnable() {
                    public void run() {
                        if (gestures != null) {
                            gestures.knobUp();
                        }
                        lastInput = now();
                        draw();
                    }
                });
                return true;
            }
            knobConsumed = false;
            final long now = now();
            if (!isActive() || !visible) {
                post(new Runnable() {
                    public void run() {
                        guard(now);
                    }
                });
                return false;
            }
            if (now - wakeTime < WAKE_CLICK_GUARD_MS) {
                // The ring only just woke from brushing the pad on the way to the knob
                post(new Runnable() {
                    public void run() {
                        hide();
                        guard(now);
                    }
                });
                return false;
            }
            knobConsumed = true;
            post(new Runnable() {
                public void run() {
                    if (visible && gestures != null) {
                        gestures.knobDown();
                        lastInput = now();
                        draw();
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            failed(t);
            return false;
        }
    }

    /** The knob was turned in CarPlay: the ring hides, as in rgi. Never throws. */
    public static void knobTurned() {
        if (!visible) {
            return;
        }
        final long now = now();
        post(new Runnable() {
            public void run() {
                hide();
                guard(now);
            }
        });
    }

    // ---- From the menu's event filter

    /** Returns true if the event must not be dispatched. Never throws. */
    public static boolean intercept(ATIPEvent event) {
        try {
            if (!(event instanceof TouchEvent) && !(event instanceof KeyEvent)) {
                return false;
            }
            boolean showing = isActive() && currentScreen() == CARPLAY_SCREEN;
            if (showing != onCarPlay) {
                onCarPlay = showing;
                post(new Runnable() {
                    public void run() {
                        // Other screens set their own keypanel modes
                        modeSet = false;
                        hide();
                    }
                });
            }
            if (!showing) {
                return false;
            }
            if (event instanceof TouchEvent) {
                return touch((TouchEvent) event);
            }
            return key((KeyEvent) event);
        } catch (Throwable t) {
            failed(t);
            return false;
        }
    }

    private static boolean touch(TouchEvent event) {
        final int id = event.getID();
        if (id == TOUCH_PAD_CHARS_RECOGNIZED || id == TOUCH_PAD_APPROACHED || id == TOUCH_PAD_ABANDONED) {
            return false;
        }
        if (!touchLogged) {
            touchLogged = true;
            Log.log("touchpad: first touchpad event in " + phone + ", " + id);
        }
        boolean multi = id == TOUCH_PAD_MOVED_ABS || id == TOUCH_PAD_SCROLL || id == TOUCH_PAD_PALM;
        if (multi && multiTouchesLogged < LOGGED_MULTI_TOUCHES) {
            multiTouchesLogged++;
            Log.log("touchpad: multi touch event " + id + " at " + event.getX() + "," + event.getY());
        }
        if (id == TOUCH_PAD_PRESSED) {
            lastPress = now();
        }
        final int x = event.getX();
        final int y = event.getY();
        post(new Runnable() {
            public void run() {
                onTouch(id, x, y);
            }
        });
        return true;
    }

    private static boolean key(KeyEvent event) {
        int code = event.getKeyCode();
        boolean encoder = code == KEY_TP_ENCODER_X || code == KEY_TP_ENCODER_Y;
        if (encoder) {
            // Only the terminal mode app's modes send these: switch again on the next press
            modeLost = true;
        }
        long sincePress = now() - lastPress;
        boolean pressJoystick = event instanceof JoystickEvent && sincePress >= 0
                && sincePress < JOYSTICK_AFTER_PRESS_MS;
        return event.getKeySource() == KBD_TOUCHPAD || encoder || pressJoystick;
    }

    // ---- On the HMI thread

    private static void onTouch(int id, int x, int y) {
        long now = now();
        Gestures cursor = gestures();
        if (id == TOUCH_PAD_PRESSED) {
            applyMode();
            wakeTravel = 0;
            cursor.scrollEnd();
            edgePress = x >= SCROLL_EDGE_X && Touchpad.get().edgeScrolls();
            edgeMoves = 0;
            if (visible) {
                lastInput = now;
            }
        } else if (id == TOUCH_PAD_RELEASED) {
            cursor.scrollEnd();
            if (edgePress && edgePressesLogged < LOGGED_EDGE_PRESSES) {
                // Shows whether the pad sends finger moves for a press this close to its edge
                edgePressesLogged++;
                Log.log("touchpad: right edge press with " + edgeMoves + " moves");
            }
            edgePress = false;
        } else if (id == TOUCH_PAD_MOVED_REL) {
            // The pad counts the other way round than the screen on both axes
            int dx = -signed(x);
            int dy = -signed(y);
            edgeMoves++;
            if (now < guardUntil) {
                return;
            }
            if (!visible) {
                wakeTravel += Math.abs(dx) + Math.abs(dy);
                if (wakeTravel >= WAKE_STEPS) {
                    wake(now);
                }
                return;
            }
            lastInput = now;
            if (edgePress && !cursor.knobHeld()) {
                cursor.scroll(dy, Touchpad.get().scrollPixels());
                restartTick();
                return;
            }
            cursor.setSpeed(Touchpad.get().speedFactor());
            if (cursor.move(dx, dy)) {
                draw();
            }
            restartTick();
        } else if (id == TOUCH_PAD_TAPPED || id == TOUCH_PAD_DOUBLETAPPED) {
            if (!visible) {
                wake(now);
            } else if (Touchpad.get().tapClicks() && now - wakeTime >= WAKE_CLICK_GUARD_MS) {
                lastInput = now;
                cursor.click();
                restartTick();
            }
        }
    }

    private static void wake(long now) {
        if (lastInput > 0 && now - lastInput >= RECENTER_IDLE_MS) {
            gestures().recenter();
        }
        visible = true;
        wakeTime = now;
        lastInput = now;
        draw();
        restartTick();
    }

    private static void hide() {
        visible = false;
        if (gestures != null) {
            // Lets go of a held knob drag
            gestures.cancel();
        }
        RING.hide();
    }

    // No wake from finger moves for a moment after the knob was used
    private static void guard(long now) {
        guardUntil = now + STOCK_INPUT_WAKE_GUARD_MS;
        wakeTravel = 0;
    }

    private static void draw() {
        if (!visible) {
            return;
        }
        Gestures cursor = gestures();
        long idle = now() - lastInput;
        int alpha = 255;
        if (!cursor.knobHeld() && idle > FADE_START_MS) {
            alpha = (int) (255 * Math.max(0, HIDE_MS - idle) / (HIDE_MS - FADE_START_MS));
        }
        RING.show(windowX + cursor.x(), windowY + cursor.y(), cursor.knobHeld(), alpha);
    }

    // Fades and hides the ring while the touchpad isn't used
    private static void onTick() {
        if (!visible) {
            return;
        }
        if (gestures().knobHeld()) {
            restartTick();
            return;
        }
        long idle = now() - lastInput;
        if (idle >= HIDE_MS) {
            hide();
            return;
        }
        if (idle > FADE_START_MS) {
            draw();
        }
        restartTick();
    }

    private static void restartTick() {
        if (tick == null) {
            tick = new Timer("TouchCursorTick", TICK_MS, true, new TimerSyncer(new TimerListener() {
                public void fireTimer(Timer timer) {
                    try {
                        onTick();
                    } catch (Throwable t) {
                        failed(t);
                    }
                }

                public void cancelTimer(Timer timer) {
                }
            }));
        }
        tick.restart();
    }

    /** Switches the keypanel to map panning, once per visit or after the terminal mode app reset it. */
    private static void applyMode() {
        if (modeSet && !modeLost) {
            return;
        }
        modeSet = true;
        modeLost = false;
        IFrameworkAccess framework = Patcher.framework();
        if (framework == null) {
            return;
        }
        KbdService kbd = framework.getHMITerminalRegistry().getTerminal(TERMINAL).getKbdService();
        // Null settings: KbdHandler uses the defaults of the mode, as for the map screen
        if (!kbd.setRecognizerMode(MODE_MAP_PANNING, null)) {
            Log.log("touchpad: keypanel did not take map panning mode");
        }
    }

    private static Gestures gestures() {
        if (gestures == null) {
            gestures = new Gestures(windowWidth, windowHeight, new Gestures.Output() {
                public void touch(int fingers, int x, int y) {
                    Sink target = sink;
                    if (target != null) {
                        target.touch(fingers, x, y);
                    }
                }
            });
        }
        return gestures;
    }

    // ---- Helpers

    private static boolean isActive() {
        return session && touchscreen && Touchpad.get().isOn();
    }

    private static int currentScreen() {
        IFrameworkAccess framework = Patcher.framework();
        return framework == null ? -1 : framework.getHMIService().getCurrentScreenID();
    }

    /** A MOVED_REL value is a signed byte (255 is -1). */
    private static int signed(int value) {
        return value > 127 ? value - 256 : value;
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    /** Runs work on the HMI thread, after the events already queued. */
    private static void post(final Runnable work) {
        IFrameworkAccess framework = Patcher.framework();
        if (framework == null) {
            return;
        }
        framework.getHMIService().getEventDispatcher().postEvent(new RunnableEvent(new Runnable() {
            public void run() {
                try {
                    work.run();
                } catch (Throwable t) {
                    failed(t);
                }
            }
        }));
    }

    private static void failed(Throwable t) {
        if (!failureLogged) {
            failureLogged = true;
            Log.log("touchpad cursor failed", t);
        }
    }
}
