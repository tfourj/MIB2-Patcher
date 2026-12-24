package mib2patcher.buttons;

import mib2patcher.Module;
import mib2patcher.Option;

/**
 * BUTTONS: gives steering wheel and console keys another function. Replaces
 * the v1 patches JOKERBTN and TEL2ACP. New class, not part of lsd.jxe.
 *
 * Every key can be set to any function (Function). With "Separate CarPlay
 * settings" on, each key can do something else while CarPlay shows. "Swap
 * volume and left wheel" swaps the two steering wheel wheels, turns and
 * presses; a function set on the volume press still comes first. "Reverse"
 * turns a wheel the other way round. KeyRemapper
 * does the work in the HMI event queue.
 *
 * Every option starts at Stock, so the module changes nothing until a row is
 * set. While the module is off or the kill switch is on, every key is stock.
 */
public final class Buttons extends Module {

    public static final String ID = "buttons";

    // KeyEvent key sources: the console and the steering wheel (KBD_MFW)
    static final int SOURCE_CONSOLE = 1;
    static final int SOURCE_STEERING_WHEEL = 4;

    private static final String STEERING_WHEEL = "Steering wheel";
    private static final String CENTER_CONTROL = "Center control";
    private static final String IN_CARPLAY = "In CarPlay";
    // The page with the CarPlay switch and every key's CarPlay function
    private static final String CARPLAY_PAGE = "Separate CarPlay settings";

    // The keys: setting, menu text, section, HMI key code and source. KEY_PTT is the voice button
    private static final String[] KEY_IDS = {"view_left", "view_right", "left_press", "volume_press", "info", "voice",
        "joker", "tel", "nav", "radio", "media", "car", "menu", "back", "skip_back", "skip_forward"};
    private static final String[] KEY_LABELS = {"View left", "View right", "Left wheel, press", "Volume wheel, press",
        "NAV (nav announcement)", "Voice, short press", "Joker (star)", "TEL", "NAV", "RADIO", "MEDIA", "CAR",
        "MENU", "BACK", "Skip back (by volume knob)", "Skip forward (by volume knob)"};
    private static final int[] KEY_CODES = {Function.KEY_LEFT, Function.KEY_RIGHT, Function.KEY_LEFT_WHEEL,
        Function.KEY_MUTE, Function.KEY_INFO, Function.KEY_PTT, Function.KEY_JOKER1, Function.KEY_TEL,
        Function.KEY_NAV, Function.KEY_TUN, Function.KEY_MED, Function.KEY_CAR, Function.KEY_RSE_MENU,
        Function.KEY_BACK, Function.KEY_PREV, Function.KEY_NEXT};
    private static final int[] KEY_SOURCES = {SOURCE_STEERING_WHEEL, SOURCE_STEERING_WHEEL, SOURCE_STEERING_WHEEL,
        SOURCE_STEERING_WHEEL, SOURCE_STEERING_WHEEL, SOURCE_STEERING_WHEEL, SOURCE_STEERING_WHEEL, SOURCE_CONSOLE,
        SOURCE_CONSOLE, SOURCE_CONSOLE, SOURCE_CONSOLE, SOURCE_CONSOLE, SOURCE_CONSOLE, SOURCE_CONSOLE,
        SOURCE_CONSOLE, SOURCE_CONSOLE};
    private static final int FIRST_CONSOLE_KEY = indexOf("tel");

    /** Index of the voice button in the key list; its long press stays stock. */
    static final int VOICE = indexOf("voice");
    /** Index of the joker in the key list. */
    static final int JOKER = indexOf("joker");
    /** Index of TEL in the key list; TEL lights up when it opens CarPlay. */
    static final int TEL = indexOf("tel");

    // After the key lists: static fields are set in order, and the constructor reads them
    private static final Buttons INSTANCE = new Buttons();

    private final Option[] keys = new Option[KEY_IDS.length];
    private final Option[] carPlayKeys = new Option[KEY_IDS.length];
    private final Option swapWheels;
    private final Option reverseLeft;
    private final Option reverseVolume;
    private final Option knob;
    private final Option separateCarPlay;
    private final Option[] options;

    private Buttons() {
        super(ID, "Button Remapper", true, APPLY_NOW);
        this.separateCarPlay = new Option("carplay_separate", "Separate CarPlay settings",
                new String[] {"off", "on"}, new String[] {"Off", "On"}, 0).inSection(IN_CARPLAY).inPage(CARPLAY_PAGE);
        this.swapWheels = new Option("swap_wheels", "Swap volume and left wheel", new String[] {"off", "on"},
                new String[] {"Off", "On"}, 0).inSection(STEERING_WHEEL);
        this.reverseLeft = new Option("reverse_left", "Reverse left wheel", new String[] {"off", "on"},
                new String[] {"Off", "On"}, 0).inSection(STEERING_WHEEL);
        this.reverseVolume = new Option("reverse_volume", "Reverse volume wheel", new String[] {"off", "on"},
                new String[] {"Off", "On"}, 0).inSection(STEERING_WHEEL);
        this.knob = new Option("knob", "MMI knob, turn", new String[] {"stock", "reversed", "reversed_carplay"},
                new String[] {"Stock", "Reversed", "Reversed in CarPlay only"}, 0).inSection(CENTER_CONTROL);
        this.options = new Option[KEY_IDS.length * 2 + 5];
        int n = 0;
        for (int i = 0; i < KEY_IDS.length; i++) {
            if (i == FIRST_CONSOLE_KEY) {
                this.options[n++] = this.swapWheels;
                this.options[n++] = this.reverseLeft;
                this.options[n++] = this.reverseVolume;
            }
            this.keys[i] = new Option(KEY_IDS[i], KEY_LABELS[i], Function.VALUES, Function.LABELS, 0)
                    .inSection(i < FIRST_CONSOLE_KEY ? STEERING_WHEEL : CENTER_CONTROL);
            this.options[n++] = this.keys[i];
        }
        this.options[n++] = this.knob;
        this.options[n++] = this.separateCarPlay;
        for (int i = 0; i < KEY_IDS.length; i++) {
            this.carPlayKeys[i] = new Option(KEY_IDS[i] + "_carplay", KEY_LABELS[i], Function.CARPLAY_VALUES,
                    Function.CARPLAY_LABELS, 0).inSection(IN_CARPLAY).inPage(CARPLAY_PAGE)
                    .requires(this.separateCarPlay);
            this.options[n++] = this.carPlayKeys[i];
        }
    }

    protected String clusterMapOverlap() {
        return "sets the voice, nav and TEL buttons";
    }

    private static int indexOf(String id) {
        for (int i = 0; i < KEY_IDS.length; i++) {
            if (KEY_IDS[i].equals(id)) {
                return i;
            }
        }
        throw new IllegalArgumentException(id);
    }

    public static Buttons get() {
        return INSTANCE;
    }

    public Option[] getOptions() {
        return this.options;
    }

    /** Index of the key with this code and source in the key list, or -1. */
    static int keyIndex(int keyCode, int source) {
        for (int i = 0; i < KEY_CODES.length; i++) {
            if (KEY_CODES[i] == keyCode && KEY_SOURCES[i] == source) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The function of a key now: Function.STOCK while the module is off, the
     * CarPlay setting while CarPlay shows and separate settings are on.
     */
    int function(int keyIndex, boolean inCarPlay) {
        if (!isOn()) {
            return Function.STOCK;
        }
        if (inCarPlay && this.separateCarPlay.getIndex(this) == 1) {
            int index = this.carPlayKeys[keyIndex].getIndex(this);
            if (index != Function.CARPLAY_SAME) {
                return index - 1;
            }
        }
        return this.keys[keyIndex].getIndex(this);
    }

    /** True if the volume wheel and the left wheel are swapped. */
    boolean swapWheels() {
        return isOn() && this.swapWheels.getIndex(this) == 1;
    }

    /** True if turns of the steering wheel wheel with this WheelButtonEvent key code are reversed. */
    boolean reversesWheel(int wheel) {
        Option option = wheel == Function.WHEEL_VOLUME ? this.reverseVolume
                : wheel == Function.WHEEL_LEFT ? this.reverseLeft : null;
        return isOn() && option != null && option.getIndex(this) == 1;
    }

    /**
     * True if the MMI knob's turns are reversed: on the MMI's own screens
     * (HMI wheel events) or in CarPlay (the CarPlay proxy's rotary events).
     */
    public boolean reversesKnob(boolean inCarPlay) {
        int index = this.knob.getIndex(this);
        return isOn() && (index == 1 || (inCarPlay && index == 2));
    }

    /**
     * True if the joker, while it keeps its stock function in CarPlay, also
     * skips there. Stock terminal mode ignores the joker.
     */
    public boolean jokerSkipsInCarPlay() {
        return function(JOKER, true) == Function.STOCK;
    }
}
