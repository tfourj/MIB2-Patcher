package mib2patcher.buttons;

/**
 * The functions a key can be set to. New class, not part of lsd.jxe.
 *
 * A key function is a press and release of another HMI key, sent from the
 * source the firmware expects for it: the firmware ignores Radio, Media,
 * Phone, Nav, MENU and BACK from the steering wheel, and Previous, Next, Mute
 * and Nav announcement are steering wheel keys. The other functions are
 * actions: nothing, open CarPlay, ask the iPhone for a CarPlay screen, play /
 * pause, save a screenshot, or answer / hang up a CarPlay call.
 */
final class Function {

    // de.audi.atip.hmi.event.KeyEvent key codes
    static final int KEY_TUN = 1;
    static final int KEY_MED = 2;
    static final int KEY_TEL = 4;
    static final int KEY_NAV = 5;
    static final int KEY_CAR = 7;
    static final int KEY_PREV = 13;
    static final int KEY_NEXT = 14;
    static final int KEY_BACK = 15;
    static final int KEY_PTT = 18;
    /** INC_ROLLER_LEFT: the left wheel press. */
    static final int KEY_LEFT_WHEEL = 20;
    static final int KEY_PTT_LONGPRESSED = 23;
    static final int KEY_PTT_DOUBLEPRESSED = 28;
    /** INC_ROLLER_RIGHT: the volume wheel press, mute. */
    static final int KEY_MUTE = 21;
    static final int KEY_LEFT = 31;
    static final int KEY_RIGHT = 32;
    static final int KEY_INFO = 49;
    static final int KEY_JOKER1 = 50;
    static final int KEY_RSE_MENU = 59;

    // WheelButtonEvent key codes of the steering wheel's volume wheel and left wheel
    static final int WHEEL_VOLUME = 16;
    static final int WHEEL_LEFT = 20;
    // The MMI knob's turns, from the console (key source 1)
    static final int WHEEL_KNOB = 17;

    static final int STOCK = 0;
    static final int NOTHING = 1;
    static final int MUTE = 4;
    static final int CARPLAY = 12;
    static final int CARPLAY_HOME = 13;
    static final int CARPLAY_PHONE = 14;
    static final int CARPLAY_MAPS = 15;
    static final int CARPLAY_MUSIC = 16;
    static final int CARPLAY_NOW_PLAYING = 17;
    // The iPhone's play/pause while CarPlay is connected, else the mute key
    static final int PLAY_PAUSE = 18;
    // A picture of the main screen, saved to the SD card (Screenshot)
    static final int SCREENSHOT = 19;
    // Answers a ringing CarPlay call, hangs up a running one; with no call the key stays stock
    static final int CALL = 20;

    /** Stored values and menu texts, by function number. */
    static final String[] VALUES = {"stock", "nothing", "prev", "next", "mute", "radio", "media", "phone", "nav",
        "menu", "back", "navinfo", "carplay", "carplay_home", "carplay_phone", "carplay_maps", "carplay_music",
        "carplay_nowplaying", "playpause", "screenshot", "call"};
    static final String[] LABELS = {"Stock", "Nothing", "Previous song", "Next song", "Mute", "Radio", "Media", "Phone",
        "Nav", "MENU", "BACK", "Nav announcement", "CarPlay", "CarPlay Home", "CarPlay Phone", "CarPlay Maps",
        "CarPlay Music", "CarPlay Now Playing", "Play / Pause", "Screenshot", "Answer / hang up call"};

    // The key each key function sends, and its source; 0 for actions
    private static final int[] KEYS = {0, 0, KEY_PREV, KEY_NEXT, KEY_MUTE, KEY_TUN, KEY_MED, KEY_TEL, KEY_NAV,
        KEY_RSE_MENU, KEY_BACK, KEY_INFO, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] SOURCES = {0, 0, Buttons.SOURCE_STEERING_WHEEL, Buttons.SOURCE_STEERING_WHEEL,
        Buttons.SOURCE_STEERING_WHEEL, Buttons.SOURCE_CONSOLE, Buttons.SOURCE_CONSOLE, Buttons.SOURCE_CONSOLE,
        Buttons.SOURCE_CONSOLE, Buttons.SOURCE_CONSOLE, Buttons.SOURCE_CONSOLE, Buttons.SOURCE_STEERING_WHEEL,
        0, 0, 0, 0, 0, 0, 0, 0, 0};

    /** The In CarPlay list: "Same as outside", then every function. Its index - 1 is the function. */
    static final int CARPLAY_SAME = 0;
    static final String[] CARPLAY_VALUES = prepend("same", VALUES);
    static final String[] CARPLAY_LABELS = prepend("Same as outside", LABELS);

    private Function() {
    }

    /** The HMI key a key function sends, or 0 for an action. */
    static int key(int function) {
        return function >= 0 && function < KEYS.length ? KEYS[function] : 0;
    }

    /** The source the key of a key function is sent from. */
    static int source(int function) {
        return function >= 0 && function < SOURCES.length ? SOURCES[function] : 0;
    }

    /** The DSICarplay UI of a CarPlay screen function, or 0. */
    static int carPlayScreen(int function) {
        switch (function) {
            case CARPLAY_HOME:
                return CarPlay.UI_HOME;
            case CARPLAY_PHONE:
                return CarPlay.UI_PHONE;
            case CARPLAY_MAPS:
                return CarPlay.UI_NAVIGATION;
            case CARPLAY_MUSIC:
                return CarPlay.UI_MEDIA;
            case CARPLAY_NOW_PLAYING:
                return CarPlay.UI_MEDIA_NOWPLAYING;
            default:
                return 0;
        }
    }

    private static String[] prepend(String first, String[] rest) {
        String[] all = new String[rest.length + 1];
        all[0] = first;
        System.arraycopy(rest, 0, all, 1, rest.length);
        return all;
    }
}
