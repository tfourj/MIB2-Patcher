package mib2patcher.menu;

import java.util.Vector;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.event.TimerSyncer;
import de.audi.atip.timer.Timer;
import de.audi.atip.timer.TimerListener;
import de.audi.tghu.hmi.view.AbstractWidget;
import de.audi.tghu.hmi.view.DecoratorWidget;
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
 * Every menu screen gets the overlay's widgets when it is built: the stock
 * popup background (as SettingsScreenBag4's popups have it), two centred
 * labels like the stock popup title, and the busy icon of PromptScreen. The
 * screen's list hides while the overlay shows, so the text stays readable.
 */
public final class Overlay {

    // Full screen D4 popup background (SettingsScreenBag4.mainSKSetupOnlineUpdateSourcePopupNoEnoughSpace)
    private static final int BACKGROUND_BITMAP = 8227;
    private static final int DECORATOR_TYPE_D4_BACKGROUND = 1;
    private static final int SCREEN_WIDTH = 800;
    private static final int SCREEN_HEIGHT = 480;
    // Colours and fonts of the stock popup title (SettingsScreenBag "titlePopup")
    private static final int TITLE_COLORS = 3;
    private static final int TITLE_FONTS = 1;
    private static final int ALIGN_CENTER = 2;
    private static final int ALIGN_MIDDLE = 5;
    private static final int LINE_X = 40;
    private static final int LINE_WIDTH = SCREEN_WIDTH - 2 * LINE_X;
    private static final int LINE_HEIGHT = 50;
    private static final int FIRST_LINE_Y = 205;
    private static final int SECOND_LINE_Y = 255;
    // The rotating icon of the stock software update screen, as in PromptScreen
    private static final int BUSY_BITMAP = 8222;
    private static final int BUSY_SIZE = 38;
    private static final int BUSY_TIME = 1333;
    private static final int BUSY_STEPS = 16;
    private static final int BUSY_Y = 155;
    private static final long MESSAGE_MS = 3000;
    private static final int TERMINAL = 0;

    /** The overlay widgets of one built screen. */
    private static final class Parts {
        AbstractWidget list;
        DecoratorWidget background;
        LabelWidget first;
        LabelWidget second;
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
    static void attach(ScreenWidget screen, AbstractWidget list, Mib2PatcherSettingsFactory factory, int terminal) {
        Parts parts = new Parts();
        parts.list = list;
        parts.background = new DecoratorWidget(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        parts.background.setWidgetName("mib2patcherOverlay");
        parts.background.setScaleFactor(SCREEN_WIDTH, SCREEN_HEIGHT);
        parts.background.setDecoratorType(DECORATOR_TYPE_D4_BACKGROUND);
        parts.background.setBitmaps(new int[] {BACKGROUND_BITMAP});
        screen.add(parts.background);
        parts.busyIcon = new DecoratorWidgetAnimated((SCREEN_WIDTH - BUSY_SIZE) / 2, BUSY_Y, BUSY_SIZE, BUSY_SIZE);
        parts.busyIcon.setWidgetName("mib2patcherOverlayBusy");
        parts.busyIcon.setModulateColor(-1);
        parts.busyIcon.setAnimationStyle(DecoratorWidgetAnimated.ANIMATION_STYLE_ROTATE);
        parts.busyIcon.setTime(BUSY_TIME);
        parts.busyIcon.setSteps(BUSY_STEPS);
        parts.busyIcon.setBitmaps(new int[] {BUSY_BITMAP, -1, -1, -1});
        screen.add(parts.busyIcon);
        parts.first = line("mib2patcherOverlayLine1", FIRST_LINE_Y, factory, terminal);
        screen.add(parts.first);
        parts.second = line("mib2patcherOverlayLine2", SECOND_LINE_Y, factory, terminal);
        screen.add(parts.second);
        PARTS.addElement(parts);
        apply(parts);
    }

    private static LabelWidget line(String name, int y, Mib2PatcherSettingsFactory factory, int terminal) {
        LabelWidget label = new LabelWidget(LINE_X, y, LINE_WIDTH, LINE_HEIGHT);
        label.setWidgetName(name);
        label.setAlignment(ALIGN_CENTER, ALIGN_MIDDLE);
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
            parts.first.setText(firstLine);
            parts.second.setText(secondLine);
            parts.background.setVisible(showing);
            parts.first.setVisible(showing);
            parts.second.setVisible(showing);
            parts.busyIcon.setVisible(showing && busy);
            if (parts.list != null) {
                parts.list.setVisible(!showing);
            }
        } catch (Throwable t) {
            Log.log("overlay update failed", t);
        }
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
