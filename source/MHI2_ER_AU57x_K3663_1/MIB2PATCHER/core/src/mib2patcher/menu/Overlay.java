package mib2patcher.menu;

import java.util.Vector;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.event.TimerSyncer;
import de.audi.atip.timer.Timer;
import de.audi.atip.timer.TimerListener;
import de.audi.tghu.hmi.view.DecoratorWidgetAnimated;
import de.audi.tghu.hmi.view.LabelWidget;
import de.audi.tghu.hmi.view.ScreenWidget;
import de.audi.tghu.settings.hmi.mibhigh3d.Mib2PatcherSettingsFactory;
import mib2patcher.Log;
import mib2patcher.Patcher;

/**
 * A message over the menu screens, for any module. New class, not part of
 * lsd.jxe.
 *
 * busy() shows a line of text with the turning busy icon until the next call,
 * message() shows up to two lines for 3 seconds, e.g. "Logs copied" and the
 * folder they went to. Both can be called from any thread. The message shows
 * on whichever MIB2-Patcher screen is open, also after moving to another one,
 * and not outside the menu.
 *
 * Every menu screen gets the overlay's widgets when it is built: a grey box
 * with a border (OverlayPanel), centred labels like the stock popup title,
 * and the busy icon of PromptScreen. Lower depths draw in front. Labels start
 * at 50 and decorators at 100, so the list rows are at 50: the box (1) covers
 * them, and its text and icon (0) go in front of the box. The stock
 * popup background (bitmap 8227, type D4 background) was tried first and
 * draws nothing here.
 */
public final class Overlay {

    // Box and text are centred on the screen
    private static final int SCREEN_WIDTH = 800;
    private static final int MIDDLE_Y = 240;
    private static final int PANEL_X = 90;
    private static final int PANEL_HEIGHT = 210;
    private static final int PANEL_Y = MIDDLE_Y - PANEL_HEIGHT / 2;
    private static final int PANEL_WIDTH = SCREEN_WIDTH - 2 * PANEL_X;
    // Colours and fonts of the stock popup title (SettingsScreenBag "titlePopup")
    private static final int TITLE_COLORS = 3;
    private static final int TITLE_FONTS = 1;
    private static final int ALIGN_CENTER = 2;
    private static final int ALIGN_MIDDLE = 5;
    private static final int LINE_X = PANEL_X + 10;
    private static final int LINE_WIDTH = SCREEN_WIDTH - 2 * LINE_X;
    private static final int LINE_HEIGHT = 50;
    // One line in the middle; two lines, or the busy icon and a line, above and below it.
    // Fixed places: a widget moved after its first draw stays where it was drawn.
    private static final int CENTER_LINE_Y = MIDDLE_Y - LINE_HEIGHT / 2;
    private static final int UPPER_LINE_Y = MIDDLE_Y - LINE_HEIGHT;
    private static final int LOWER_LINE_Y = MIDDLE_Y;
    // The rotating icon of the stock software update screen, as in PromptScreen
    private static final int BUSY_BITMAP = 8222;
    private static final int BUSY_SIZE = 38;
    private static final int BUSY_TIME = 1333;
    private static final int BUSY_STEPS = 16;
    private static final int BUSY_GAP = 12;
    private static final int BUSY_Y = MIDDLE_Y - BUSY_GAP - BUSY_SIZE;
    private static final long MESSAGE_MS = 3000;
    // Lower depths draw in front (the touchpad ring uses Integer.MIN_VALUE). Defaults: LabelWidget 50,
    // DecoratorWidget 100. Stock popups put their background at 500 behind text at 50.
    private static final int PANEL_DEPTH = 1;
    private static final int CONTENT_DEPTH = 0;
    private static final int TERMINAL = 0;

    /** The overlay widgets of one built screen. */
    private static final class Parts {
        OverlayPanel background;
        LabelWidget center;
        LabelWidget upper;
        LabelWidget lower;
        DecoratorWidgetAnimated busyIcon;
    }

    // Only used on the HMI thread
    private static final Vector PARTS = new Vector();
    private static boolean showing = false;
    private static boolean busy = false;
    private static String firstLine = "";
    private static String secondLine = "";
    private static Timer hideTimer = null;

    private Overlay() {
    }

    /** Shows text with the busy icon until the next busy(), message() or hide(). */
    public static void busy(final String text) {
        Menu.post(new Runnable() {
            public void run() {
                cancelTimer();
                set(true, true, text, "");
            }
        });
    }

    /** Shows one or two lines for 3 seconds; second may be null. */
    public static void message(final String first, final String second) {
        Menu.post(new Runnable() {
            public void run() {
                set(true, false, first, second != null ? second : "");
                startTimer();
            }
        });
    }

    public static void hide() {
        Menu.post(new Runnable() {
            public void run() {
                cancelTimer();
                set(false, false, "", "");
            }
        });
    }

    /** Adds the overlay to a menu screen being built. Menu.buildScreen calls this. */
    static void attach(ScreenWidget screen, Mib2PatcherSettingsFactory factory, int terminal) {
        Parts parts = new Parts();
        parts.background = new OverlayPanel(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT);
        parts.background.setWidgetName("mib2patcherOverlay");
        parts.background.setDepth(PANEL_DEPTH);
        screen.add(parts.background);
        parts.busyIcon = new DecoratorWidgetAnimated((SCREEN_WIDTH - BUSY_SIZE) / 2, BUSY_Y, BUSY_SIZE, BUSY_SIZE);
        parts.busyIcon.setWidgetName("mib2patcherOverlayBusy");
        parts.busyIcon.setModulateColor(-1);
        parts.busyIcon.setDepth(CONTENT_DEPTH);
        parts.busyIcon.setAnimationStyle(DecoratorWidgetAnimated.ANIMATION_STYLE_ROTATE);
        parts.busyIcon.setTime(BUSY_TIME);
        parts.busyIcon.setSteps(BUSY_STEPS);
        parts.busyIcon.setBitmaps(new int[] {BUSY_BITMAP, -1, -1, -1});
        screen.add(parts.busyIcon);
        parts.center = line("mib2patcherOverlayCenter", CENTER_LINE_Y, factory, terminal);
        screen.add(parts.center);
        parts.upper = line("mib2patcherOverlayUpper", UPPER_LINE_Y, factory, terminal);
        screen.add(parts.upper);
        parts.lower = line("mib2patcherOverlayLower", LOWER_LINE_Y, factory, terminal);
        screen.add(parts.lower);
        PARTS.addElement(parts);
        apply(parts);
    }

    private static LabelWidget line(String name, int y, Mib2PatcherSettingsFactory factory, int terminal) {
        LabelWidget label = new LabelWidget(LINE_X, y, LINE_WIDTH, LINE_HEIGHT);
        label.setWidgetName(name);
        label.setAlignment(ALIGN_CENTER, ALIGN_MIDDLE);
        label.setDepth(CONTENT_DEPTH);
        label.setColors(factory.colors(TITLE_COLORS));
        label.setFonts(factory.fonts(TITLE_FONTS, terminal));
        return label;
    }

    private static void set(boolean show, boolean withBusyIcon, String first, String second) {
        showing = show;
        busy = withBusyIcon;
        firstLine = first;
        secondLine = second;
        for (int i = 0; i < PARTS.size(); i++) {
            apply((Parts) PARTS.elementAt(i));
        }
        IFrameworkAccess framework = Patcher.framework();
        if (framework != null) {
            framework.getHMIService().getRootWindow(TERMINAL).repaint();
        }
    }

    private static void apply(Parts parts) {
        try {
            boolean twoLines = secondLine.length() > 0;
            show(parts.center, !busy && !twoLines ? firstLine : "");
            show(parts.upper, !busy && twoLines ? firstLine : "");
            show(parts.lower, busy ? firstLine : secondLine);
            parts.background.setVisible(showing);
            parts.busyIcon.setVisible(showing && busy);
        } catch (Throwable t) {
            Log.log("overlay update failed", t);
        }
    }

    private static void show(LabelWidget label, String text) {
        label.setText(text);
        label.setVisible(showing && text.length() > 0);
    }

    private static void startTimer() {
        if (hideTimer == null) {
            hideTimer = new Timer("MIB2PatcherOverlay", MESSAGE_MS, true, new TimerSyncer(new TimerListener() {
                public void fireTimer(Timer timer) {
                    set(false, false, "", "");
                }

                public void cancelTimer(Timer timer) {
                }
            }));
        }
        hideTimer.restart();
    }

    private static void cancelTimer() {
        if (hideTimer != null) {
            hideTimer.cancel();
        }
    }
}
