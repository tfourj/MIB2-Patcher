package mib2patcher.buttons;

import de.audi.tghu.fwkbd.KeyMap;
import mib2patcher.Log;
import mib2patcher.Module;
import mib2patcher.Option;

/**
 * BUTTONS: remaps steering wheel and console keys. Replaces the v1 patches
 * JOKERBTN and TEL2ACP. New class, not part of lsd.jxe.
 *
 * Steering wheel keys are remapped in KeyMap.tableDSI, the DSI to HMI key
 * table that KbdListener reads on every press: the key's row then produces
 * the chosen HMI key, so every app sees exactly that key, press and release
 * included. The voice button is split into a short and a long press by
 * VoiceKey, because its long press must stay stock. Console keys that open
 * CarPlay are handled in the replaced HardKeyManager.
 *
 * Every option starts at Stock, so the module changes nothing until a row is
 * set. While the module is off or the kill switch is on, the table holds the
 * stock keys again.
 */
public final class Buttons extends Module {

    public static final String ID = "buttons";

    /** No remap: the key does what it does in the stock firmware. */
    public static final int STOCK = -1;

    // de.audi.atip.hmi.event.KeyEvent key codes the buttons can be set to
    private static final int KEY_TUN = 1;
    private static final int KEY_MED = 2;
    private static final int KEY_TEL = 4;
    private static final int KEY_NAV = 5;
    private static final int KEY_PREV = 13;
    private static final int KEY_NEXT = 14;
    private static final int KEY_BACK = 15;
    private static final int INC_ROLLER_RIGHT = 21;
    private static final int KEY_INFO = 49;
    private static final int KEY_RSE_MENU = 59;

    // org.dsi.ifc.keypanel.Constants: steering wheel keys
    private static final int DSI_KEY_MFW_ARROW_RIGHT = 36;
    private static final int DSI_KEY_MFW_ARROW_LEFT = 37;
    private static final int DSI_KEY_MFW_INFO = 52;
    private static final int DSI_KEY_MFW_MUTE = 57;
    private static final int DSI_KEY_MFW_JOKER1 = 58;

    private static final String STEERING_WHEEL = "Steering wheel";
    private static final String CENTER_CONTROL = "Center control";

    // Functions a key can be set to: stored value, menu text, HMI key
    private static final String[] FUNCTIONS = {"stock", "prev", "next", "mute", "radio", "media", "phone", "nav",
        "menu", "back", "navinfo"};
    private static final String[] FUNCTION_LABELS = {"Stock", "Previous", "Next", "Mute", "Radio", "Media", "Phone",
        "Nav", "MENU", "BACK", "Nav announcement"};
    private static final int[] FUNCTION_KEYS = {STOCK, KEY_PREV, KEY_NEXT, INC_ROLLER_RIGHT, KEY_TUN, KEY_MED,
        KEY_TEL, KEY_NAV, KEY_RSE_MENU, KEY_BACK, KEY_INFO};

    /** TEL in CarPlay: open the phone menu, do nothing, or open a CarPlay screen. */
    public static final int TEL_PHONE_MENU = 0;
    public static final int TEL_NOTHING = 1;
    public static final int TEL_CARPLAY_SCREEN = 2;

    // DSICarplay.UI_*: screens the iPhone can be asked to show
    public static final int CARPLAY_UI_HOME = 1;
    public static final int CARPLAY_UI_PHONE = 2;
    public static final int CARPLAY_UI_NAVIGATION = 3;
    public static final int CARPLAY_UI_MEDIA = 4;
    public static final int CARPLAY_UI_MEDIA_NOWPLAYING = 5;

    private static final Buttons INSTANCE = new Buttons();

    // Steering wheel keys remapped in the key table: option and DSI key, same order
    private final Option viewLeft = key("view_left", "View left");
    private final Option viewRight = key("view_right", "View right");
    private final Option volumePress = key("volume_press", "Volume wheel, press");
    private final Option info = key("info", "NAV (nav announcement)");
    private final Option voice = key("voice", "Voice, short press");
    private final Option joker = key("joker", "Joker (star)");
    private final Option[] tableKeys = {this.viewLeft, this.viewRight, this.volumePress, this.info, this.joker};
    private final int[] tableDsiKeys = {DSI_KEY_MFW_ARROW_LEFT, DSI_KEY_MFW_ARROW_RIGHT, DSI_KEY_MFW_MUTE,
        DSI_KEY_MFW_INFO, DSI_KEY_MFW_JOKER1};

    private final Option tel = new Option("tel", "TEL", new String[] {"stock", "carplay"},
            new String[] {"Stock", "CarPlay"}, 0).inSection(CENTER_CONTROL);
    private final Option telInCarPlay = new Option("tel_carplay", "TEL in CarPlay",
            new String[] {"phone", "nothing", "carplay_phone", "carplay_home", "carplay_maps", "carplay_music",
                "carplay_nowplaying"},
            new String[] {"Phone menu", "Nothing", "CarPlay Phone", "CarPlay Home", "CarPlay Maps", "CarPlay Music",
                "CarPlay Now Playing"}, 0).inSection(CENTER_CONTROL);
    private final Option navInCarPlay = carPlayKey("nav_carplay", "NAV in CarPlay", "CarPlay Maps");
    private final Option radioInCarPlay = carPlayKey("radio_carplay", "RADIO in CarPlay", "CarPlay Music");
    private final Option mediaInCarPlay = carPlayKey("media_carplay", "MEDIA in CarPlay", "CarPlay Now Playing");

    private final Option[] options = {this.viewLeft, this.viewRight, this.volumePress, this.info, this.voice,
        this.joker, this.tel, this.telInCarPlay, this.navInCarPlay, this.radioInCarPlay, this.mediaInCarPlay};

    // Stock HMI key of each table key, read from the table before the first change
    private int[] stockKeys = null;

    private Buttons() {
        super(ID, "Buttons", true, APPLY_NOW);
    }

    public static Buttons get() {
        return INSTANCE;
    }

    public Option[] getOptions() {
        return this.options;
    }

    protected void changed() {
        applyKeyTable();
    }

    /**
     * Writes the chosen keys into the key table, or the stock keys while the
     * module is off. Called at HMI start and after every change. Never throws.
     */
    public synchronized void applyKeyTable() {
        try {
            int[][] table = KeyMap.tableDSI;
            if (this.stockKeys == null) {
                this.stockKeys = new int[this.tableDsiKeys.length];
                for (int i = 0; i < this.tableDsiKeys.length; i++) {
                    this.stockKeys[i] = find(table, this.tableDsiKeys[i]);
                }
            }
            boolean on = isOn();
            for (int i = 0; i < this.tableDsiKeys.length; i++) {
                if (this.stockKeys[i] == STOCK) {
                    continue;
                }
                int key = on ? functionKey(this.tableKeys[i]) : STOCK;
                set(table, this.tableDsiKeys[i], key == STOCK ? this.stockKeys[i] : key);
            }
        } catch (Throwable t) {
            Log.log("buttons: key table not changed", t);
        }
    }

    /** HMI key for a short voice button press, or STOCK. */
    public int voiceKey() {
        return isOn() ? functionKey(this.voice) : STOCK;
    }

    /** True if TEL opens CarPlay. */
    public boolean telOpensCarPlay() {
        return isOn() && this.tel.getIndex(this) == 1;
    }

    /** What TEL does while CarPlay shows: TEL_PHONE_MENU, TEL_NOTHING or TEL_CARPLAY_SCREEN. */
    public int telInCarPlay() {
        int index = this.telInCarPlay.getIndex(this);
        return index == 0 ? TEL_PHONE_MENU : index == 1 ? TEL_NOTHING : TEL_CARPLAY_SCREEN;
    }

    /** The CarPlay screen TEL opens in TEL_CARPLAY_SCREEN mode. */
    public int telCarPlayScreen() {
        int[] screens = {CARPLAY_UI_PHONE, CARPLAY_UI_HOME, CARPLAY_UI_NAVIGATION, CARPLAY_UI_MEDIA,
            CARPLAY_UI_MEDIA_NOWPLAYING};
        int index = this.telInCarPlay.getIndex(this) - 2;
        return index >= 0 && index < screens.length ? screens[index] : CARPLAY_UI_PHONE;
    }

    /** True if NAV, RADIO or MEDIA opens its CarPlay screen while CarPlay shows. */
    public boolean navOpensCarPlay() {
        return isOn() && this.navInCarPlay.getIndex(this) == 1;
    }

    public boolean radioOpensCarPlay() {
        return isOn() && this.radioInCarPlay.getIndex(this) == 1;
    }

    public boolean mediaOpensCarPlay() {
        return isOn() && this.mediaInCarPlay.getIndex(this) == 1;
    }

    /**
     * True if the joker, while it keeps its stock function, also skips in
     * CarPlay. Stock terminal mode ignores the joker.
     */
    public boolean jokerSkipsInCarPlay() {
        return isOn() && functionKey(this.joker) == STOCK;
    }

    private int functionKey(Option option) {
        int index = option.getIndex(this);
        return index >= 0 && index < FUNCTION_KEYS.length ? FUNCTION_KEYS[index] : STOCK;
    }

    private static Option key(String key, String label) {
        return new Option(key, label, FUNCTIONS, FUNCTION_LABELS, 0).inSection(STEERING_WHEEL);
    }

    private static Option carPlayKey(String key, String label, String carPlay) {
        return new Option(key, label, new String[] {"stock", "carplay"}, new String[] {"Stock", carPlay}, 0)
                .inSection(CENTER_CONTROL);
    }

    // The HMI key of the first row of a DSI key, or STOCK if the table has none
    private static int find(int[][] table, int dsiKey) {
        for (int i = 0; i < table.length; i++) {
            if (table[i].length >= 2 && table[i][0] == dsiKey) {
                return table[i][1];
            }
        }
        return STOCK;
    }

    // Points every row of a DSI key at an HMI key
    private static void set(int[][] table, int dsiKey, int hmiKey) {
        for (int i = 0; i < table.length; i++) {
            if (table[i].length >= 2 && table[i][0] == dsiKey) {
                table[i][1] = hmiKey;
            }
        }
    }
}
