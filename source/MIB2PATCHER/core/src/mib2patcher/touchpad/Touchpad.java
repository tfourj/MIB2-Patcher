package mib2patcher.touchpad;

import mib2patcher.Module;
import mib2patcher.Option;

/**
 * Touchpad Cursor: the MMI touchpad moves a ring cursor on the CarPlay
 * and Android Auto screen. New class, not part of lsd.jxe. Replaces the v1 TOUCHCURSOR patch.
 *
 * The phone only gets the touchscreen it needs for the cursor's touches when
 * a session starts, so turning the module on or off works after the phone
 * reconnects. Speed and tap work at once.
 */
public final class Touchpad extends Module {

    static final String ID = "touchcursor";

    // Cursor speed presets of mib2q-carplay-rgi, relative to Normal (0.72)
    private static final double[] SPEEDS = {0.36, 0.54, 0.72, 0.96};
    private static final double NORMAL_SPEED = 0.72;
    private static final int NORMAL = 2;
    // Scrolled pixels per touchpad step. A half pad swipe is about 100 steps
    private static final double[] SCROLL_SPEEDS = {1.5, 2.25, 3.0, 4.5};

    private static final Touchpad INSTANCE = new Touchpad();

    private final Option speed;
    private final Option tapClicks;
    private final Option edgeScroll;
    private final Option scrollSpeed;
    private final Option[] options;

    private Touchpad() {
        super(ID, "Touchpad Cursor", true, APPLY_CARPLAY);
        this.speed = new Option("speed", "Cursor speed", new String[] {"very_slow", "slow", "normal", "fast"},
                new String[] {"Very slow", "Slow", "Normal", "Fast"}, NORMAL);
        this.tapClicks = new Option("tap_click", "Tap to click", new String[] {"off", "on"},
                new String[] {"Off", "On"}, 1);
        this.edgeScroll = new Option("edge_scroll", "Scroll at right edge", new String[] {"off", "on"},
                new String[] {"Off", "On"}, 0);
        this.scrollSpeed = new Option("scroll_speed", "Scroll speed",
                new String[] {"very_slow", "slow", "normal", "fast"},
                new String[] {"Very slow", "Slow", "Normal", "Fast"}, NORMAL).requires(this.edgeScroll);
        this.options = new Option[] {this.speed, this.tapClicks, this.edgeScroll, this.scrollSpeed};
    }

    public static Touchpad get() {
        return INSTANCE;
    }

    public Option[] getOptions() {
        return this.options;
    }

    /** Cursor speed as a factor of Normal. */
    double speedFactor() {
        int index = this.speed.getIndex(this);
        if (index < 0 || index >= SPEEDS.length) {
            index = NORMAL;
        }
        return SPEEDS[index] / NORMAL_SPEED;
    }

    /** True if a tap on the touchpad clicks where the cursor is, not only shows it. */
    boolean tapClicks() {
        return this.tapClicks.getIndex(this) == 1;
    }

    /** True if a slide that starts at the right edge of the touchpad scrolls instead of moving the cursor. */
    boolean edgeScrolls() {
        return this.edgeScroll.getIndex(this) == 1;
    }

    /** Pixels the right edge scrolls per touchpad step. */
    double scrollPixels() {
        int index = this.scrollSpeed.getIndex(this);
        return SCROLL_SPEEDS[index >= 0 && index < SCROLL_SPEEDS.length ? index : NORMAL];
    }
}
