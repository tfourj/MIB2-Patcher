package mib2patcher.menu;

import java.util.Hashtable;
import java.util.List;
import java.util.Vector;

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
import de.audi.tghu.settings.hmi.mibhigh3d.Mib2PatcherSettingsFactory;
import de.audi.tghu.smi.SMI;
import de.audi.tghu.smi.StateMachine;
import de.audi.tghu.smi.StateMachineTerminal;
import mib2patcher.Log;
import mib2patcher.Patcher;
import mib2patcher.Settings;

/**
 * The MIB2-Patcher menu in the MMI. New class, not part of lsd.jxe.
 *
 * - SETUP MMI gets a MIB2-Patcher row at the end of its list.
 * - MENU gets a MIB2-Patcher soft key at the bottom right, unless Settings
 *   hides it (core.menukey).
 * - core.menu=off (from install.conf) hides both; the key filter and the
 *   modules still run.
 *
 * Both open the main screen. The screens come from MenuBundle, a new HMI
 * bundle with a free ID from 26 to 31, and copy the stock SETUP MMI screen
 * with its rows swapped (see docs/V2/FINDINGS.md). The Settings bundle starts
 * about 50 s after the HMI, so until then the soft key is greyed out.
 *
 * Nothing here throws into the HMI: on an error the stock screens stay as
 * they are.
 */
public final class Menu {

    static final int SCREEN_MENU = 1;
    /** Setting: the soft key shows on MENU. On by default; the SETUP MMI row always shows. */
    static final String MENU_KEY = "core.menukey";
    /**
     * Setting: the menu can be opened. Off hides both the soft key and the
     * SETUP MMI row; the modules still run. Set by install.conf, not in the menu.
     */
    static final String MENU_SHOWN = "core.menu";

    private static final int FIRST_FREE_BUNDLE_ID = 26;
    private static final int LAST_FREE_BUNDLE_ID = 31;
    private static final String HMI_BUNDLE = "de.audi.atip.hmi.HMIBundle";
    private static final int SYSTEM_BUNDLE_ID = 0;

    private static final Vector screens = new Vector();
    private static MenuScreen main = null;
    private static Mib2PatcherSettingsFactory settingsFactory = null;
    private static IFrameworkAccess framework = null;
    private static MenuBundle bundle = null;
    private static MenuFilter filter = null;
    private static AbstractWidget softKey = null;
    private static String systemSkin = null;
    // Terminal the menu shows on. BACK and MENU arrive once per state machine terminal, so the menu acts on this
    // one only: a second back on terminal 1 built and showed the main screen there (about a second)
    private static int menuTerminal = 0;

    // A lock ends by itself after this, in case a command never reports back
    private static final long LOCK_MAX_MS = 10 * 60 * 1000;
    // How long CarPlay may open over the menu after a key asked for it
    private static final long CARPLAY_ALLOW_MS = 2000;

    // Until when the keys are locked, 0 for not locked
    private static volatile long lockedUntil = 0;
    // Until when CarPlay may open over the menu
    private static volatile long carPlayAllowedUntil = 0;

    private Menu() {
    }

    /**
     * Locks the keys while a menu screen shows: only the knob and the volume
     * work, so an update can't be left halfway. Ends by itself after 10 minutes.
     */
    static void setLocked(boolean locked) {
        lockedUntil = locked ? System.currentTimeMillis() + LOCK_MAX_MS : 0;
    }

    /** True while the keys are locked and a menu screen shows. */
    static boolean isLocked() {
        return lockedUntil != 0 && System.currentTimeMillis() < lockedUntil && isShowing();
    }

    /** Lets CarPlay open over the menu for a moment, because a key asked for it. */
    public static void allowCarPlay() {
        carPlayAllowedUntil = System.currentTimeMillis() + CARPLAY_ALLOW_MS;
    }

    static boolean isCarPlayAllowed() {
        return System.currentTimeMillis() < carPlayAllowedUntil;
    }

    /** The Settings screen factory was created. */
    public static void setSettingsFactory(Mib2PatcherSettingsFactory factory) {
        settingsFactory = factory;
        Log.log("MIB2-Patcher " + Patcher.build() + ": settings ready");
        updateSoftKey();
    }

    /** True unless install.conf hid the menu. */
    static boolean menuShown() {
        return Settings.isOn(MENU_SHOWN, true);
    }

    /** True if the soft key shows on MENU. */
    static boolean softKeyShown() {
        return menuShown() && Settings.isOn(MENU_KEY, true);
    }

    /** Shows or hides the soft key on MENU, at once. */
    static void setSoftKeyShown(boolean shown) {
        Settings.setOn(MENU_KEY, shown);
        updateSoftKey();
    }

    static Mib2PatcherSettingsFactory settingsFactory() {
        return settingsFactory;
    }

    /**
     * Starts the event filter when the System screen factory is created at
     * HMI start, so key remaps work before MENU or SETUP MMI first shows.
     * Never throws.
     */
    public static void start(IFrameworkAccess fw) {
        framework = fw;
        Patcher.setFramework(fw);
        ensureFilter();
    }

    /** Adds the MIB2-Patcher row to a new SETUP MMI screen. Never throws. */
    public static void addSetupRow(IFrameworkAccess fw, Screen screen) {
        try {
            framework = fw;
            Patcher.setFramework(fw);
            ensureFilter();
            if (!menuShown()) {
                Log.log("SETUP MMI: the menu is hidden (" + MENU_SHOWN + "=off), row not added");
                return;
            }
            if (!ensureBundle()) {
                return;
            }
            AbstractWidget list = find((AbstractWidget) screen, "menu");
            if (list == null) {
                Log.log("SETUP MMI: no menu widget, row not added");
                return;
            }
            list.add(new Row("MIB2-Patcher", new RowAction() {
                public void pressed(int terminal) {
                    openMain(terminal);
                }
            }));
        } catch (Throwable t) {
            Log.log("SETUP MMI: adding the row failed", t);
        }
    }

    /** Adds the MIB2-Patcher soft key next to the hidden MENU soft key skSE. Never throws. */
    public static void addMenuSoftKey(IFrameworkAccess fw, Screen screen, AbstractWidget key) {
        try {
            framework = fw;
            Patcher.setFramework(fw);
            ensureFilter();
            AbstractWidget stock = find((AbstractWidget) screen, "skSE");
            AbstractWidget parent = stock == null ? null : stock.getParent();
            if (parent == null) {
                Log.log("MENU: no skSE widget, soft key not added");
                return;
            }
            parent.add(key);
            softKey = key;
            key.setEnabled(true);
            updateSoftKey();
        } catch (Throwable t) {
            Log.log("MENU: adding the soft key failed", t);
        }
    }

    // Shown unless Settings hides it. The screens are built from the Settings factory, so the key works once it exists
    private static void updateSoftKey() {
        AbstractWidget key = softKey;
        if (key == null) {
            return;
        }
        try {
            boolean shown = softKeyShown();
            boolean ready = settingsFactory != null;
            if (key.isVisible() != shown || key.isEnabled() != ready) {
                key.setVisible(shown);
                key.setEnabled(ready);
                key.setCompositeDirty(0);
            }
        } catch (Throwable t) {
            Log.log("MENU: soft key update failed", t);
        }
    }

    /** Registers a screen and returns its index. MenuScreen calls this. */
    static int register(MenuScreen screen) {
        synchronized (screens) {
            screens.addElement(screen);
            return screens.size() - 1;
        }
    }

    private static synchronized MenuScreen main() {
        if (main == null) {
            main = new MainScreen();
        }
        return main;
    }

    static void openMain(int terminal) {
        open(main(), terminal);
    }

    /** Shows a menu screen. Never throws. */
    static void open(MenuScreen screen, int terminal) {
        try {
            if (framework == null || !ensureBundle()) {
                Log.log("menu not ready");
                return;
            }
            screen = screen.target();
            menuTerminal = terminal;
            long start = System.currentTimeMillis();
            screen.shown();
            long shown = System.currentTimeMillis();
            int id = bundle.getId() * 10000 + screen.getIndex();
            HMIServiceSM sm = (HMIServiceSM) framework.getHMIService();
            sm.showScreen(terminal, 0, id, false, false, new int[] {id}, false, new int[0]);
            long end = System.currentTimeMillis();
            if (end - start > SLOW_MS) {
                Log.log("opening " + screen.getTitle() + " took " + (end - start) + " ms: " + (shown - start)
                        + " ms updating rows, " + (end - shown) + " ms in showScreen");
            }
        } catch (Throwable t) {
            Log.log("opening " + screen.getTitle() + " failed", t);
        }
    }

    /** BACK: the parent screen, or out of the menu. */
    static void back(int terminal) {
        MenuScreen current = current();
        if (current != null && current.getParent() != null) {
            open(current.getParent(), terminal);
        } else {
            close(terminal);
        }
    }

    /**
     * Leaves the menu for the screen of the state machine's current state
     * (MENU or SETUP MMI), the way MENUSCREEN does. Never throws.
     */
    static void close(int terminal) {
        try {
            if (current() == null) {
                return;
            }
            SMInterpreter smi = framework.getSMInterpreter();
            StateMachineTerminal smTerminal = smi instanceof SMI ? ((SMI) smi).getSMTerminal(terminal) : null;
            StateMachine sm = smTerminal == null ? null : smTerminal.getActiveSubterminalStateMachine();
            if (sm != null) {
                sm.reactivateUI();
            }
        } catch (Throwable t) {
            Log.log("closing the menu failed", t);
        }
    }

    // The HMI thread must not wait: anything slower than this goes to the log. A first open takes 250-400 ms
    private static final long SLOW_MS = 500;
    // ScreenCacheImpl: 0 keeps a screen until the whole cache is cleared, 1 (the default) keeps the last 8 per
    // application and trims to 3 when another application shows, 2 never keeps it
    private static final int CACHE_KEEP = 0;

    /** Runs work on the HMI thread, e.g. row updates from a background thread. */
    static void post(Runnable work) {
        MenuFilter current = filter;
        if (current != null) {
            current.post(work);
        }
    }

    /** The menu screen that shows, or null. */
    static MenuScreen current() {
        int id = currentScreenId();
        if (bundle == null || id / 10000 != bundle.getId()) {
            return null;
        }
        int index = id - bundle.getId() * 10000;
        synchronized (screens) {
            return index >= 0 && index < screens.size() ? (MenuScreen) screens.elementAt(index) : null;
        }
    }

    /** The terminal the menu shows on. */
    static int terminal() {
        return menuTerminal;
    }

    /** True while a menu screen shows. */
    static boolean isShowing() {
        return current() != null;
    }

    /** True while a menu screen shows and terminal is the one it shows on. */
    static boolean isShowing(int terminal) {
        return terminal == menuTerminal && isShowing();
    }

    static int currentScreenId() {
        try {
            return framework == null ? -1 : framework.getHMIService().getCurrentScreenID();
        } catch (Throwable t) {
            return -1;
        }
    }

    /** The menu bundle's ID, or -1 before it is registered. */
    static int bundleId() {
        MenuBundle current = bundle;
        return current == null ? -1 : current.getId();
    }

    /** Builds a menu screen from a stock SETUP MMI screen, null on failure. MenuBundle calls this. */
    static Screen buildScreen(int index, int screenId, int terminal) {
        try {
            MenuScreen menuScreen;
            synchronized (screens) {
                menuScreen = index >= 0 && index < screens.size() ? (MenuScreen) screens.elementAt(index) : null;
            }
            if (menuScreen == null || settingsFactory == null) {
                return null;
            }
            long start = System.currentTimeMillis();
            Screen screen = settingsFactory.newSetupMainScreen(terminal);
            ScreenWidget widget = (ScreenWidget) screen;
            widget.setID(screenId);
            // Showing a new screen object costs about a second, building it only a few ms
            widget.setCacheBehaviour(CACHE_KEEP);
            AbstractWidget list = find(widget, "menu");
            if (list == null) {
                Log.log("building " + menuScreen.getTitle() + ": no menu widget");
                return null;
            }
            Object[] children = list.getChildren().toArray();
            for (int i = 0; i < children.length; i++) {
                AbstractWidget child = (AbstractWidget) children[i];
                String name = child.getWidgetName();
                if (!"scrollBar".equals(name) && !"cursorBar".equals(name)) {
                    list.remove(child);
                }
            }
            Vector rows = menuScreen.buildRows(terminal);
            for (int i = 0; i < rows.size(); i++) {
                list.add((AbstractWidget) rows.elementAt(i));
            }
            AbstractWidget title = find(widget, "title");
            if (title instanceof AbstractLabelWidget) {
                menuScreen.setTitleLabel((AbstractLabelWidget) title);
            }
            menuScreen.addWidgets(widget);
            Overlay.attach(widget, settingsFactory, terminal);
            long took = System.currentTimeMillis() - start;
            if (menuScreen.countBuild() > 1) {
                // Kept screens should not be built again: say who asked
                Log.log("built " + menuScreen.getTitle() + " again in " + took + " ms", new Throwable("rebuild"));
            } else if (took > SLOW_MS) {
                Log.log("built " + menuScreen.getTitle() + " in " + took + " ms");
            }
            return screen;
        } catch (Throwable t) {
            Log.log("building screen " + index + " failed", t);
            return null;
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

    private static synchronized void ensureFilter() {
        if (filter != null || framework == null) {
            return;
        }
        try {
            MenuFilter newFilter = new MenuFilter();
            framework.getHMIService().getEventDispatcherAdmin().addEventFilter(newFilter);
            filter = newFilter;
        } catch (Throwable t) {
            Log.log("menu event filter not added", t);
        }
    }

    private static synchronized boolean ensureBundle() {
        if (bundle != null) {
            return true;
        }
        if (framework != null && settingsFactory == null) {
            try {
                Activator.createScreenFactory();
            } catch (Throwable t) {
                Log.log("settings factory not created", t);
            }
        }
        if (framework == null || settingsFactory == null) {
            return false;
        }
        try {
            BundleContext bc = framework.getBundleCxt();
            int id = freeBundleId(bc);
            if (id < 0) {
                Log.log("menu: no free HMI bundle ID from " + FIRST_FREE_BUNDLE_ID + " to " + LAST_FREE_BUNDLE_ID);
                return false;
            }
            String skin = systemSkin != null ? systemSkin : System.getProperty("variant.skin", "MIBHigh3D");
            MenuBundle newBundle = new MenuBundle(settingsFactory, skin, id);
            Hashtable properties = new Hashtable();
            properties.put("ApplicationName", "MIB2Patcher");
            properties.put("Skin", skin);
            bc.registerService(HMI_BUNDLE, newBundle, properties);
            bundle = newBundle;
            Log.log("menu bundle " + id + " registered");
            return true;
        } catch (Throwable t) {
            Log.log("menu bundle registration failed", t);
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
}
