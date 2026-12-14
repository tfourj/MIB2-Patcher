package mib2patcher.menu;

import de.audi.tghu.hmi.view.ICell;
import de.audi.tghu.hmi.view.LabelCellWidget;
import mib2patcher.Log;

/**
 * Scrolls the label of the focused row when it is cut short. New class, not
 * part of lsd.jxe.
 *
 * The firmware has no scrolling text: a label too long for its row ends in
 * "...". Here the focused row's label moves one character to the left at a
 * time, wraps around, and pauses at the start. The full text comes back when
 * the row loses focus or the menu closes.
 *
 * One row scrolls at a time. A daemon thread ticks; each step runs on the HMI
 * thread, which is the only one that touches the row.
 */
final class Marquee {

    /** A row whose label can scroll. Its label is the LabelCellWidget in cell 0. */
    interface Host {
        boolean isFocused();

        ICell labelCell();

        /** Redraws the row after its label text changed. */
        void repaint();
    }

    private static final long TICK_MS = 300;
    // Ticks to wait before scrolling, and at the start of each round
    private static final int PAUSE_TICKS = 5;
    private static final String GAP = "     ";

    // The scrolling row, its text slot and full text; touched on the HMI thread only
    private static Host host = null;
    private static int textKey = 0;
    private static String text = null;
    private static int offset = 0;
    private static int wait = 0;
    private static boolean scrolling = false;
    // Set while a row is focused, so the ticker only posts work then
    private static volatile boolean active = false;
    private static Thread ticker = null;

    private Marquee() {
    }

    /** Call from the row's setFocused, on the HMI thread. */
    static void focusChanged(Host row, int key, boolean focused) {
        if (focused) {
            stop();
            host = row;
            textKey = key;
            text = Texts.get(key);
            offset = 0;
            wait = PAUSE_TICKS;
            scrolling = false;
            active = text != null;
            startTicker();
        } else if (row == host) {
            stop();
        }
    }

    /** Puts the full text back if row is scrolling, e.g. before its text changes. */
    static void release(Host row) {
        if (row == host) {
            stop();
        }
    }

    private static void stop() {
        Host row = host;
        boolean restore = scrolling;
        host = null;
        active = false;
        scrolling = false;
        if (row != null && restore) {
            show(row, textKey, text);
        }
    }

    private static void step() {
        Host row = host;
        if (row == null) {
            return;
        }
        if (!row.isFocused() || !Menu.isShowing()) {
            stop();
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (!scrolling) {
            ICell cell = row.labelCell();
            if (!(cell instanceof LabelCellWidget) || !((LabelCellWidget) cell).isTextAbbreviated()) {
                // It fits: nothing to scroll
                host = null;
                active = false;
                return;
            }
            scrolling = true;
        }
        offset = (offset + 1) % (text.length() + GAP.length());
        if (offset == 0) {
            wait = PAUSE_TICKS;
            show(row, textKey, text);
        } else {
            show(row, textKey, (text + GAP + text).substring(offset));
        }
    }

    private static void show(Host row, int key, String shown) {
        try {
            Texts.set(key, shown);
            ICell cell = row.labelCell();
            if (cell instanceof LabelCellWidget) {
                // setTextId drops the cell's cached text
                ((LabelCellWidget) cell).setTextId(Texts.id(key));
            }
            row.repaint();
        } catch (Throwable t) {
            Log.log("marquee step failed", t);
        }
    }

    private static synchronized void startTicker() {
        if (ticker != null) {
            return;
        }
        final Runnable work = new Runnable() {
            public void run() {
                step();
            }
        };
        ticker = new Thread("mib2patcher marquee") {
            public void run() {
                while (true) {
                    try {
                        Thread.sleep(TICK_MS);
                        if (active) {
                            Menu.post(work);
                        }
                    } catch (Throwable t) {
                        Log.log("marquee ticker failed", t);
                    }
                }
            }
        };
        ticker.setDaemon(true);
        ticker.start();
    }
}
