package mib2patcher.diag;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.Hashtable;
import java.util.List;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.HMIBundle;
import de.audi.atip.hmi.HMIServiceSM;
import de.audi.atip.hmi.view.Screen;
import de.audi.atip.statemachine.SMInterpreter;
import de.audi.tghu.hmi.view.AbstractLabelWidget;
import de.audi.tghu.hmi.view.AbstractWidget;
import de.audi.tghu.hmi.view.ScreenWidget;
import de.audi.tghu.settings.hmi.Activator;
import de.audi.tghu.settings.hmi.mibhigh3d.MenuDiagSettingsFactory;
import de.audi.tghu.smi.SMI;
import de.audi.tghu.smi.StateMachine;
import de.audi.tghu.smi.StateMachineTerminal;

/**
 * MENUDIAG: tests the MIB2-Patcher v2 menu entry points on the unit. New
 * class, not part of lsd.jxe. Not one of the patches.
 *
 * - SETUP MMI gets a MIB2-Patcher row at the end of its list.
 * - MENU gets a MIB2-Patcher label on the bottom right soft key, and the key
 *   opens the screen.
 * - The MIB2-Patcher screen is the stock SETUP MMI screen with its rows swapped
 *   for test rows: a press counter, a toggle, a shell test and Close.
 * - Logs where the SD card and USB stick are mounted when the HMI starts.
 *
 * The screen comes from MenuDiagBundle, a new HMI bundle with a free ID from
 * 26 to 31 (see MENUSCREEN's findings for why not higher). Texts with IDs of
 * that bundle (bundle ID * 10000 + n) come from this class, so the rows show
 * texts that are not in the language database.
 *
 * Everything goes to /mnt/persist/menudiag.log. Nothing here throws into the
 * HMI: on an error the stock screens stay as they are.
 */
public final class MenuDiag {

    static final String LOG_FILE = "/mnt/persist/menudiag.log";
    static final String EXEC_FILE = "/mnt/persist/menudiag_exec.txt";
    private static final long MAX_LOG_SIZE = 65536;

    static final int SCREEN_MENU = 1;
    // SMEventSystem
    static final int SK_NW = 131;
    public static final int SK_SE = 134;
    static final int HK_RETURN = 121;
    static final int HK_MENU = 1400;

    private static final int FIRST_FREE_BUNDLE_ID = 26;
    private static final int LAST_FREE_BUNDLE_ID = 31;
    private static final String HMI_BUNDLE = "de.audi.atip.hmi.HMIBundle";
    private static final int SYSTEM_BUNDLE_ID = 0;

    // Bitmaps of the stock SETUP MMI rows (SettingsScreenBag2.mainSKSetupMain)
    private static final int[] ROW_BITMAPS = {8047, 8260, 8109, 8110};
    private static final int[] ROW_BITMAPS_RTL = {8047, 9030, 9031, 9032};

    // Text keys (bundle ID * 10000 + key) and row actions
    static final int TEXT_SETUP_ROW = 1;
    static final int TEXT_COUNTER = 2;
    static final int TEXT_TOGGLE = 3;
    static final int TEXT_EXEC = 4;
    static final int TEXT_CLOSE = 5;
    static final int TEXT_TITLE = 6;
    static final int TEXT_OPTION = 7;
    // Options of the test combo, TEXT_OPTION_FIRST + index
    static final int TEXT_OPTION_FIRST = 8;
    private static final String[] OPTIONS = {"Stock", "Reversed", "Volume", "Next track", "Previous track", "Off"};
    private static final int TEXT_LAST = TEXT_OPTION_FIRST + 5;

    // ComboBoxWidget setup of the stock time source row (SettingsScreenBag)
    private static final int COMBO_FONTS = 4;
    private static final int COMBO_COLORS = 8;
    private static final int[] COMBO_BITMAPS = {8132, 8133, 8134, 8206, 8207, 8208, 8209, 8210, 8211, 8212};

    private static final String[] SD_PATHS = {"/fs/sda0", "/fs/sdb0", "/fs/usb0", "/fs/usb1"};

    private static final Hashtable texts = new Hashtable();
    private static MenuDiagSettingsFactory settingsFactory = null;
    // The MENU soft key, greyed out until the Settings bundle has started
    private static AbstractWidget menuSoftKey = null;
    private static IFrameworkAccess framework = null;
    private static MenuDiagBundle bundle = null;
    private static String systemSkin = null;
    private static boolean filterAdded = false;
    private static boolean treeLogged = false;
    private static int terminalId = -1;
    private static int pressCount = 0;
    private static boolean toggle = false;
    private static final MenuDiagChoice option = new MenuDiagChoice("testOption", 0);

    static {
        setText(TEXT_SETUP_ROW, "MIB2-Patcher");
        setText(TEXT_COUNTER, "Press counter: 0");
        setText(TEXT_TOGGLE, "Test toggle: Off");
        setText(TEXT_EXEC, "Shell test (on -f rcc)");
        setText(TEXT_CLOSE, "Close");
        setText(TEXT_TITLE, "MIB2-Patcher");
        setText(TEXT_OPTION, "Test option");
        for (int i = 0; i < OPTIONS.length; i++) {
            setText(TEXT_OPTION_FIRST + i, OPTIONS[i]);
        }
    }

    private MenuDiag() {
    }

    public static void setSettingsFactory(MenuDiagSettingsFactory factory) {
        settingsFactory = factory;
        logMounts("settings factory");
        updateSoftKey();
    }

    // The screen is built from the Settings factory, so the key works once it exists
    private static void updateSoftKey() {
        AbstractWidget key = menuSoftKey;
        if (key == null) {
            return;
        }
        try {
            boolean ready = settingsFactory != null;
            if (key.isEnabled() != ready) {
                key.setEnabled(ready);
                key.setCompositeDirty(0);
                log("MENU: soft key " + (ready ? "enabled" : "greyed out"));
            }
        } catch (Throwable t) {
            log("MENU: soft key update failed", t);
        }
    }

    /** Adds the MIB2-Patcher row to a new SETUP MMI screen. Never throws. */
    public static void addSetupRow(IFrameworkAccess fw, Screen screen, int terminal) {
        try {
            framework = fw;
            ensureFilter();
            if (!ensureBundle()) {
                return;
            }
            AbstractWidget menu = find((AbstractWidget) screen, "menu");
            if (menu == null) {
                log("SETUP: no menu widget, row not added");
                return;
            }
            MenuDiagRow row = new MenuDiagRow(TEXT_SETUP_ROW);
            row.setWidgetName("mib2patcher");
            row.setBitmaps(ROW_BITMAPS);
            row.setBitmapsRtl(ROW_BITMAPS_RTL);
            menu.add(row);
            log("SETUP: row added on terminal " + terminal + ", label " + labelId(TEXT_SETUP_ROW));
            logMounts("SETUP screen built");
        } catch (Throwable t) {
            log("SETUP: adding the row failed", t);
        }
    }

    /** Adds the MIB2-Patcher soft key next to the hidden MENU soft key skSE. Never throws. */
    public static void patchMenuScreen(IFrameworkAccess fw, Screen screen, AbstractWidget softKey) {
        try {
            framework = fw;
            ensureFilter();
            AbstractWidget stock = find((AbstractWidget) screen, "skSE");
            AbstractWidget parent = stock == null ? null : stock.getParent();
            if (parent == null) {
                log("MENU: no skSE widget or parent");
                return;
            }
            parent.add(softKey);
            menuSoftKey = softKey;
            softKey.setEnabled(true);
            updateSoftKey();
            log("MENU: soft key added to " + parent.getWidgetName() + ", skSE visible " + stock.isVisible());
        } catch (Throwable t) {
            log("MENU: adding the soft key failed", t);
        }
    }

    /** Shows the MIB2-Patcher screen. Never throws. */
    static void open(int terminal, String from) {
        try {
            if (framework == null || !ensureBundle()) {
                log("open from " + from + ": not ready");
                return;
            }
            terminalId = terminal;
            int screen = bundle.getId() * 10000;
            HMIServiceSM sm = (HMIServiceSM) framework.getHMIService();
            sm.showScreen(terminal, 0, screen, false, false, new int[] {screen}, false, new int[0]);
            log("open from " + from + ": screen " + screen + " on terminal " + terminal);
        } catch (Throwable t) {
            log("open from " + from + " failed", t);
        }
    }

    /** Builds the MIB2-Patcher screen from a stock SETUP MMI screen, null on failure. */
    static Screen buildScreen(int screenId, int terminal) {
        try {
            if (settingsFactory == null) {
                log("build: no settings factory");
                return null;
            }
            Screen screen = settingsFactory.newSetupMainScreen(terminal);
            ScreenWidget widget = (ScreenWidget) screen;
            if (!treeLogged) {
                treeLogged = true;
                log("build: stock SETUP MMI widget tree:");
                logTree(widget, 0);
            }
            widget.setID(screenId);
            AbstractWidget menu = find(widget, "menu");
            if (menu == null) {
                log("build: no menu widget");
                return null;
            }
            Object[] children = menu.getChildren().toArray();
            for (int i = 0; i < children.length; i++) {
                AbstractWidget child = (AbstractWidget) children[i];
                String name = child.getWidgetName();
                if (!"scrollBar".equals(name) && !"cursorBar".equals(name)) {
                    menu.remove(child);
                }
            }
            menu.add(newRow(TEXT_COUNTER));
            menu.add(newRow(TEXT_TOGGLE));
            menu.add(newCombo(terminal));
            menu.add(newRow(TEXT_EXEC));
            menu.add(newRow(TEXT_CLOSE));
            retitle(widget);
            logRows(menu);
            log("build: screen " + screenId + " built for terminal " + terminal);
            return screen;
        } catch (Throwable t) {
            log("build failed", t);
            return null;
        }
    }

    /** A row of the MIB2-Patcher screen was pressed (knob). Runs on the HMI thread. */
    static void rowPressed(MenuDiagRow row, int terminal) {
        int key = row.getTextKey();
        log("row " + key + " pressed on terminal " + terminal);
        if (key == TEXT_SETUP_ROW) {
            open(terminal, "SETUP row");
            return;
        }
        if (key == TEXT_COUNTER) {
            pressCount++;
            setText(TEXT_COUNTER, "Press counter: " + pressCount);
        } else if (key == TEXT_TOGGLE) {
            toggle = !toggle;
            setText(TEXT_TOGGLE, "Test toggle: " + (toggle ? "On" : "Off"));
        } else if (key == TEXT_EXEC) {
            setText(TEXT_EXEC, "Shell test: running");
            MenuDiagShell.start();
        } else if (key == TEXT_CLOSE) {
            close(terminal, "Close row");
            return;
        }
        row.refresh();
    }

    /** True while the MIB2-Patcher screen shows on the terminal. Never throws. */
    static boolean isShowing(int terminal) {
        try {
            return bundle != null && terminal == terminalId && currentScreen() == bundle.getId() * 10000;
        } catch (Throwable t) {
            return false;
        }
    }

    static int currentScreen() {
        try {
            return framework == null ? -1 : framework.getHMIService().getCurrentScreenID();
        } catch (Throwable t) {
            return -1;
        }
    }

    /**
     * Leaves the screen for the screen of the state machine's current state
     * (MENU or SETUP MMI), the way MENUSCREEN does. Never throws.
     */
    static void close(int terminal, String key) {
        try {
            if (!isShowing(terminal)) {
                return;
            }
            SMInterpreter smi = framework.getSMInterpreter();
            StateMachineTerminal smTerminal = smi instanceof SMI ? ((SMI) smi).getSMTerminal(terminal) : null;
            StateMachine sm = smTerminal == null ? null : smTerminal.getActiveSubterminalStateMachine();
            if (sm == null) {
                log(key + ": no state machine for terminal " + terminal);
                return;
            }
            sm.reactivateUI();
            log(key + ": screen closed");
        } catch (Throwable t) {
            log(key + " failed", t);
        }
    }

    static String text(int key) {
        return (String) texts.get(new Integer(key));
    }

    static void setText(int key, String value) {
        texts.put(new Integer(key), value);
    }

    /** The text ID of a text key, routed to this bundle by HMIRegistry.getText. */
    static int labelId(int key) {
        return bundle == null ? 0 : bundle.getId() * 10000 + key;
    }

    /** Text of a MIB2-Patcher text ID for the screen factory, or null. */
    public static String factoryText(int textId) {
        MenuDiagBundle current = bundle;
        if (current == null) {
            return null;
        }
        int key = textId - current.getId() * 10000;
        return isOwnTextKey(key) ? text(key) : null;
    }

    static boolean isOwnTextKey(int key) {
        return key >= 1 && key <= TEXT_LAST;
    }

    static MenuDiagSettingsFactory getSettingsFactory() {
        return settingsFactory;
    }

    /** Logs which SD and USB mount points exist. */
    static void logMounts(String when) {
        StringBuffer line = new StringBuffer("mounts at " + when + ":");
        for (int i = 0; i < SD_PATHS.length; i++) {
            line.append(' ').append(SD_PATHS[i]).append(new File(SD_PATHS[i]).exists() ? "=yes" : "=no");
        }
        log(line.toString());
    }

    private static MenuDiagCombo newCombo(int terminal) {
        MenuDiagCombo combo = new MenuDiagCombo(option);
        combo.setWidgetName("mib2patcherOption");
        combo.setLabelId(labelId(TEXT_OPTION));
        int[] content = new int[OPTIONS.length];
        for (int i = 0; i < content.length; i++) {
            content[i] = labelId(TEXT_OPTION_FIRST + i);
        }
        combo.setContent(content);
        combo.setFonts(settingsFactory.fonts(COMBO_FONTS, terminal));
        combo.setColors(settingsFactory.colors(COMBO_COLORS));
        combo.setBitmaps(COMBO_BITMAPS);
        return combo;
    }

    private static MenuDiagRow newRow(int key) {
        MenuDiagRow row = new MenuDiagRow(key);
        row.setWidgetName("mib2patcherRow" + key);
        row.setBitmaps(ROW_BITMAPS);
        row.setBitmapsRtl(ROW_BITMAPS_RTL);
        return row;
    }

    // Labels named like a title get our title, the rest of the tree is logged once
    private static void retitle(AbstractWidget widget) {
        String name = widget.getWidgetName();
        if (widget instanceof AbstractLabelWidget && name != null
                && (name.toLowerCase().indexOf("title") >= 0 || name.toLowerCase().indexOf("breadcrumb") >= 0)) {
            ((AbstractLabelWidget) widget).setText(text(TEXT_TITLE));
            log("build: retitled label " + name);
        }
        List children = widget.getChildren();
        for (int i = 0; children != null && i < children.size(); i++) {
            retitle((AbstractWidget) children.get(i));
        }
    }

    private static AbstractWidget find(AbstractWidget widget, String name) {
        if (widget == null) {
            return null;
        }
        if (name.equals(widget.getWidgetName())) {
            return widget;
        }
        List children = widget.getChildren();
        for (int i = 0; children != null && i < children.size(); i++) {
            AbstractWidget found = find((AbstractWidget) children.get(i), name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // Visibility and text of the rows, to see why a row draws blank
    private static void logRows(AbstractWidget menu) {
        List children = menu.getChildren();
        for (int i = 0; children != null && i < children.size(); i++) {
            AbstractWidget child = (AbstractWidget) children.get(i);
            String text = child instanceof MenuDiagRow ? ((MenuDiagRow) child).getText() : "-";
            log("build: row " + i + " " + child.getWidgetName() + " visible " + child.isVisible() + " text " + text);
        }
    }

    private static void logTree(AbstractWidget widget, int depth) {
        StringBuffer line = new StringBuffer();
        for (int i = 0; i < depth; i++) {
            line.append("  ");
        }
        line.append(widget.getClass().getName()).append(' ').append(widget.getWidgetName());
        log(line.toString());
        List children = widget.getChildren();
        for (int i = 0; children != null && i < children.size() && depth < 12; i++) {
            logTree((AbstractWidget) children.get(i), depth + 1);
        }
    }

    private static synchronized void ensureFilter() {
        if (filterAdded || framework == null) {
            return;
        }
        try {
            framework.getHMIService().getEventDispatcherAdmin().addEventFilter(new MenuDiagFilter());
            filterAdded = true;
            log("event filter added");
        } catch (Throwable t) {
            log("event filter not added", t);
        }
    }

    private static synchronized boolean ensureBundle() {
        if (bundle != null) {
            return true;
        }
        if (framework != null && settingsFactory == null) {
            try {
                if (Activator.createScreenFactory()) {
                    log("bundle: settings factory created for the MENU soft key");
                }
            } catch (Throwable t) {
                log("bundle: settings factory not created", t);
            }
        }
        if (framework == null || settingsFactory == null) {
            log("bundle: not ready (framework " + (framework != null) + ", settings " + (settingsFactory != null) + ")");
            return false;
        }
        try {
            BundleContext bc = framework.getBundleCxt();
            int id = freeBundleId(bc);
            if (id < 0) {
                log("bundle: no free ID from " + FIRST_FREE_BUNDLE_ID + " to " + LAST_FREE_BUNDLE_ID);
                return false;
            }
            String skin = systemSkin != null ? systemSkin : System.getProperty("variant.skin", "MIBHigh3D");
            MenuDiagBundle newBundle = new MenuDiagBundle(settingsFactory, skin, id);
            Hashtable properties = new Hashtable();
            properties.put("ApplicationName", "MenuDiag");
            properties.put("Skin", skin);
            bc.registerService(HMI_BUNDLE, newBundle, properties);
            bundle = newBundle;
            log("bundle " + id + " registered for skin " + skin);
            return true;
        } catch (Throwable t) {
            log("bundle registration failed", t);
            return false;
        }
    }

    // Highest bundle ID from 26 to 31 that no registered HMI bundle uses, or -1
    private static int freeBundleId(BundleContext bc) {
        boolean[] used = new boolean[LAST_FREE_BUNDLE_ID + 1];
        ServiceReference[] refs = bc.getServiceReferences(HMI_BUNDLE, null);
        for (int i = 0; refs != null && i < refs.length; i++) {
            Object service = bc.getService(refs[i]);
            if (service instanceof HMIBundle) {
                int id = ((HMIBundle) service).getId();
                if (id >= 0 && id < used.length) {
                    used[id] = true;
                }
                if (id == SYSTEM_BUNDLE_ID) {
                    systemSkin = ((HMIBundle) service).getSkin();
                }
            }
            bc.ungetService(refs[i]);
        }
        for (int id = LAST_FREE_BUNDLE_ID; id >= FIRST_FREE_BUNDLE_ID; id--) {
            if (!used[id]) {
                return id;
            }
        }
        return -1;
    }

    /** Appends a message and the stack trace to the log. Never throws. */
    static void log(String message, Throwable t) {
        log(message + ": " + t);
        try {
            PrintStream out = new PrintStream(new FileOutputStream(LOG_FILE, true));
            try {
                t.printStackTrace(out);
            } finally {
                out.close();
            }
        } catch (Throwable ignored) {
            // Logging is best effort
        }
    }

    /** Appends a line to /mnt/persist/menudiag.log. Never throws. */
    public static void log(String message) {
        try {
            File file = new File(LOG_FILE);
            boolean append = file.length() < MAX_LOG_SIZE;
            FileOutputStream out = new FileOutputStream(LOG_FILE, append);
            try {
                out.write((System.currentTimeMillis() + " " + message + "\n").getBytes("ISO-8859-1"));
            } finally {
                out.close();
            }
        } catch (Throwable t) {
            // Logging is best effort
        }
    }
}
