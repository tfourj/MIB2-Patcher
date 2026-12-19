/*
 * Ported from MediaText.java of mib-cluster-map
 * (https://github.com/MacsInSpace/mib-cluster-map).
 *
 * Copyright (c) 2026 MacsInSpace and contributors
 * Copyright (c) 2026 TfourJ
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See LICENSE.
 */
package mib2patcher.clustermedia;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.IHMIServiceApp;
import de.audi.atip.hmi.modelaccess.LabelModelApp;
import de.audi.atip.hmi.view.Screen;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import mib2patcher.Log;

/**
 * The cockpit's smartphone media screen, changed on the HMI thread. New
 * class, not part of lsd.jxe. After MediaText of mib-cluster-map
 * (github.com/MacsInSpace/mib-cluster-map, GPLv3), car-tested there on this
 * firmware (MU1425, lsd.jxe 44688282 bytes).
 *
 * The stock screen is CombiScreenFactory.kombiTerminalModePlay, id 190222:
 *   tab     CombiLabel, text 190961 "Media", updated by model 1140 (the title)
 *           but its text has no "%1", so the title never shows;
 *   header  CombiChoiceLabel, model 1122, texts 190978-80 ("Audi smartphone
 *           interface", "Apple CarPlay", "Android Auto");
 *   rows    three CombiMultiline, 190962 "Track: %1" (1140), 190963
 *           "Artist: %1" (1137) and 190964 "Album: %1" (1136).
 * The title shows when the tab uses stock text 190004 "%1"; the rows lose
 * their prefixes the same way, and the header goes blank with 190002 " ".
 * setTextId only stores the id, so the models are written back with the text
 * they hold, which makes the HMI update their widgets as for a new track.
 *
 * "Artist - Title" has no stock text, so the tab gets it with setText and is
 * taken out of the screen's routing table (replacementWidgets) meanwhile, or
 * the next write of the title would put "%1" back.
 *
 * A screen that left the cockpit keeps our text ids while the module is on,
 * as the HMI may show the same screen object again. It gets its stock texts
 * back when the module goes off or another media screen is built.
 */
final class MediaTab {

    static final int FORMAT_TITLE = 0;
    static final int FORMAT_ARTIST_TITLE = 1;

    private static final int SCREEN = 190222;
    private static final int TXT_MEDIA = 190961;
    private static final int TXT_PLAIN = 190004;
    private static final int TXT_BLANK = 190002;
    private static final int TXT_TRACK = 190962;
    private static final int TXT_ARTIST = 190963;
    private static final int TXT_ALBUM = 190964;
    private static final int[] HEADER_STOCK = {190978, 190979, 190980};
    private static final int[] HEADER_BLANK = {TXT_BLANK, TXT_BLANK, TXT_BLANK};
    private static final int M_TITLE = 1140;
    private static final int M_ARTIST = 1137;
    private static final int M_ALBUM = 1136;
    private static final int M_SOURCE = 1122;
    private static final String SEPARATOR = " - ";

    private static final String DDP2 = "de.audi.tghu.hmi.view.combi.ddp2.";
    private static final String LABEL = DDP2 + "CombiLabel";
    private static final String ROW = DDP2 + "CombiMultiline";
    private static final String CHOICE = DDP2 + "CombiChoiceLabel";
    private static final String WIDGET = "de.audi.tghu.hmi.view.AbstractWidget";

    /** The widgets of one media screen and what was changed on them. */
    private static final class Widgets {
        Object screen;
        Object tab;
        Object header;
        Object row1;
        Object row2;
        Object row3;
        // The screen's routing table, and the index of model 1140's widgets in it
        Object[][] slots;
        int titleIndex;
        boolean headerRouted;
        boolean headerFailed;
        // Our own text on the tab (null: a stock text), and the slots the tab was taken out of
        String own;
        int[] detached;
    }

    private final IFrameworkAccess framework;
    private Method activeScreens;
    private Object screenSource;
    private boolean noScreensNoted;
    private volatile Widgets widgets;
    private Object badScreen;

    MediaTab(IFrameworkAccess framework) {
        this.framework = framework;
    }

    /** True while a media screen may hold something of ours. */
    boolean isChanged() {
        return this.widgets != null;
    }

    /** One round. on false puts the stock screen back. Never throws. */
    void round(boolean on, int format, boolean plainRows, boolean blankHeader) {
        try {
            Object shown = shownMediaScreen();
            Widgets w = this.widgets;
            if (w != null && w.screen != shown && (shown != null || !on)) {
                // Replaced by a new screen, or off while it is not shown
                restore(w, false);
                this.widgets = w = null;
            }
            if (!on) {
                if (w != null) {
                    restore(w, true);
                    this.widgets = null;
                    Log.log("clustermedia: media screen back to stock");
                }
                return;
            }
            if (shown == null) {
                if (w != null) {
                    showOwn(w, null, false);
                }
                return;
            }
            if (w == null) {
                if (shown == this.badScreen) {
                    return;
                }
                w = find(shown);
                if (w == null) {
                    this.badScreen = shown;
                    Log.log("clustermedia: media screen is not the expected layout, left as stock");
                    return;
                }
                this.widgets = w;
                Log.log("clustermedia: media screen shown");
            }
            apply(w, format, plainRows, blankHeader);
        } catch (Throwable t) {
            Log.log("clustermedia: round failed", t);
        }
    }

    private void apply(Widgets w, int format, boolean plainRows, boolean blankHeader) {
        String title = modelText(M_TITLE);
        boolean hasTitle = title != null && title.trim().length() > 0;
        setTexts(w, hasTitle ? TXT_PLAIN : TXT_MEDIA, plainRows, blankHeader ? HEADER_BLANK : HEADER_STOCK, true);
        String full = null;
        if (format == FORMAT_ARTIST_TITLE && hasTitle) {
            full = join(modelText(M_ARTIST), title);
        }
        showOwn(w, full, true);
    }

    /** The stock texts on w. shown: the screen is on the cockpit now. */
    private void restore(Widgets w, boolean shown) {
        showOwn(w, null, shown);
        setTexts(w, TXT_MEDIA, false, HEADER_STOCK, shown);
    }

    /**
     * Sets the text ids of the tab, the rows and the header. On a shown screen
     * the models are written back so the cockpit gets the new texts; on a
     * hidden one the widgets read their texts again and show them when the
     * screen does.
     */
    private void setTexts(Widgets w, int tab, boolean plainRows, int[] header, boolean shown) {
        boolean title = false;
        boolean artist = false;
        boolean album = false;
        try {
            try {
                title |= setTextId(w.tab, tab, shown);
                title |= setTextId(w.row1, plainRows ? TXT_PLAIN : TXT_TRACK, shown);
                artist = setTextId(w.row2, plainRows ? TXT_PLAIN : TXT_ARTIST, shown);
                album = setTextId(w.row3, plainRows ? TXT_PLAIN : TXT_ALBUM, shown);
            } catch (Throwable t) {
                Log.log("clustermedia: tab or rows not changed", t);
            }
            if (!w.headerFailed) {
                try {
                    if (!same((int[]) Reflect.get(w.header, "textIds"), header)) {
                        // Model 1122 hardly ever changes: the header joins the widgets that model 1140
                        // updates, so writing the title back refreshes it too
                        if (!w.headerRouted) {
                            route(w);
                        }
                        Reflect.call(w.header, "setContent", new Class[] {Class.forName("[I")},
                                new Object[] {copy(header)});
                        title = true;
                    }
                } catch (Throwable t) {
                    w.headerFailed = true;
                    Log.log("clustermedia: header not changed, left as it is on this screen", t);
                }
            }
        } finally {
            if (shown) {
                if (title) {
                    nudge(M_TITLE);
                }
                if (artist) {
                    nudge(M_ARTIST);
                }
                if (album) {
                    nudge(M_ALBUM);
                }
            }
        }
    }

    /** True if the text id changed. On a hidden screen the widget reads its text again. */
    private static boolean setTextId(Object widget, int textId, boolean shown) throws Exception {
        if (Reflect.getInt(widget, "textId") == textId) {
            return false;
        }
        Reflect.callInt(widget, "setTextId", textId);
        if (!shown) {
            Reflect.call(widget, "updateText");
        }
        return true;
    }

    /**
     * Our own text on the tab; null gives it its stock text back. The tab is
     * out of the screen's routing while ours shows, and the screen is asked to
     * send it as after a model update.
     */
    private void showOwn(Widgets w, String full, boolean shown) {
        try {
            if (full == null || full.length() == 0) {
                if (w.own != null || w.detached != null) {
                    attach(w);
                    Reflect.call(w.tab, "updateText");
                    if (shown) {
                        Reflect.call(w.screen, "triggerRepaint");
                    }
                }
                w.own = null;
                return;
            }
            if (w.detached == null) {
                detach(w);
            }
            if (!full.equals(Reflect.get(w.tab, "text"))) {
                Reflect.call(w.tab, "setText", new Class[] {Class.forName("java.lang.String")},
                        new Object[] {full});
                Reflect.call(w.tab, "setInvalid", new Class[] {Boolean.TYPE}, new Object[] {Boolean.TRUE});
                Reflect.call(w.screen, "triggerRepaint");
            }
            w.own = full;
        } catch (Throwable t) {
            Log.log("clustermedia: tab text not written", t);
        }
    }

    /** "Artist - Title", or the title alone without an artist. */
    static String join(String artist, String title) {
        StringBuffer b = new StringBuffer(96);
        if (artist != null && artist.trim().length() > 0) {
            b.append(artist.trim()).append(SEPARATOR);
        }
        if (title != null) {
            b.append(title.trim());
        }
        return b.toString();
    }

    /* ---- the screen's widgets ---- */

    /** The widgets of a kombiTerminalModePlay screen, or null if it is not the expected layout. */
    private static Widgets find(Object screen) {
        try {
            int[] rIds = (int[]) Reflect.get(screen, "replacementIDs");
            Object[][] rW = (Object[][]) Reflect.get(screen, "replacementWidgets");
            int[] vIds = (int[]) Reflect.get(screen, "viewModelIDs");
            Object[][] views = (Object[][]) Reflect.get(screen, "views");
            if (rIds == null || rW == null || vIds == null || views == null) {
                return null;
            }
            int t = indexOf(rIds, M_TITLE);
            int a = indexOf(rIds, M_ARTIST);
            int b = indexOf(rIds, M_ALBUM);
            int s = indexOf(vIds, M_SOURCE);
            if (!valid(rW, t) || !valid(rW, a) || !valid(rW, b) || !valid(views, s)) {
                return null;
            }
            Widgets w = new Widgets();
            w.screen = screen;
            w.slots = rW;
            w.titleIndex = t;
            for (int i = 0; i < rW[t].length; i++) {
                if (Reflect.is(rW[t][i], LABEL)) {
                    w.tab = rW[t][i];
                } else if (Reflect.is(rW[t][i], ROW)) {
                    w.row1 = rW[t][i];
                }
            }
            w.row2 = first(rW[a], ROW);
            w.row3 = first(rW[b], ROW);
            w.header = first(views[s], CHOICE);
            if (w.tab == null || w.row1 == null || w.row2 == null || w.row3 == null || w.header == null) {
                return null;
            }
            // Only the stock texts, or ours from an earlier round
            if (!hasText(w.tab, TXT_MEDIA) || !hasText(w.row1, TXT_TRACK) || !hasText(w.row2, TXT_ARTIST)
                    || !hasText(w.row3, TXT_ALBUM)) {
                return null;
            }
            int[] h = (int[]) Reflect.get(w.header, "textIds");
            if (!same(h, HEADER_STOCK) && !same(h, HEADER_BLANK)) {
                return null;
            }
            return w;
        } catch (Throwable t) {
            Log.log("clustermedia: media screen not read", t);
            return null;
        }
    }

    private static boolean hasText(Object widget, int stock) throws Exception {
        int id = Reflect.getInt(widget, "textId");
        return id == stock || id == TXT_PLAIN;
    }

    /** The header joins the widgets model 1140 updates: a new array, put in the table in one store. */
    private static void route(Widgets w) throws Exception {
        Object[] old = w.slots[w.titleIndex];
        Object[] grown = (Object[]) Array.newInstance(Class.forName(WIDGET), old.length + 1);
        System.arraycopy(old, 0, grown, 0, old.length);
        grown[old.length] = w.header;
        Reflect.call(w.header, "setReplacementIDs", new Class[] {Class.forName("[I")},
                new Object[] {new int[] {M_TITLE}});
        w.slots[w.titleIndex] = grown;
        w.headerRouted = true;
    }

    /** The tab out of every routing slot that has it. The slots are kept for attach. */
    private static void detach(Widgets w) {
        int[] found = new int[w.slots.length];
        int n = 0;
        for (int i = 0; i < w.slots.length; i++) {
            Object[] slot = w.slots[i];
            int at = slot == null ? -1 : indexOfRef(slot, w.tab);
            if (at < 0) {
                continue;
            }
            Object[] less = (Object[]) Array.newInstance(slot.getClass().getComponentType(), slot.length - 1);
            System.arraycopy(slot, 0, less, 0, at);
            System.arraycopy(slot, at + 1, less, at, slot.length - at - 1);
            w.slots[i] = less;
            found[n++] = i;
        }
        w.detached = new int[n];
        System.arraycopy(found, 0, w.detached, 0, n);
    }

    /** The tab back into the slots detach took it out of. */
    private static void attach(Widgets w) {
        if (w.detached == null) {
            return;
        }
        for (int k = 0; k < w.detached.length; k++) {
            int i = w.detached[k];
            Object[] slot = i < w.slots.length ? w.slots[i] : null;
            if (slot == null || indexOfRef(slot, w.tab) >= 0) {
                continue;
            }
            Object[] more = (Object[]) Array.newInstance(slot.getClass().getComponentType(), slot.length + 1);
            System.arraycopy(slot, 0, more, 0, slot.length);
            more[slot.length] = w.tab;
            w.slots[i] = more;
        }
        w.detached = null;
    }

    /* ---- the stock HMI ---- */

    /** The media screen the cockpit shows now, or null. */
    private Object shownMediaScreen() throws Exception {
        if (this.activeScreens == null) {
            // FwHMI.getCurrentlyActiveCombiScreens() is not public
            Object[] sources = {this.framework.getHMIService(), this.framework.getHmiServiceApp()};
            for (int i = 0; i < sources.length && this.activeScreens == null; i++) {
                Method m = sources[i] == null ? null
                        : Reflect.method(sources[i].getClass(), "getCurrentlyActiveCombiScreens", Reflect.NONE);
                if (m != null) {
                    this.activeScreens = m;
                    this.screenSource = sources[i];
                }
            }
            if (this.activeScreens == null) {
                if (!this.noScreensNoted) {
                    this.noScreensNoted = true;
                    Log.log("clustermedia: no getCurrentlyActiveCombiScreens, nothing changed");
                }
                return null;
            }
        }
        Object result = this.activeScreens.invoke(this.screenSource, Reflect.NO_ARGS);
        if (!(result instanceof Object[])) {
            return null;
        }
        Object[] screens = (Object[]) result;
        for (int i = 0; i < screens.length; i++) {
            if (screens[i] instanceof Screen && ((Screen) screens[i]).getID() == SCREEN) {
                return screens[i];
            }
        }
        return null;
    }

    private LabelModelApp labelModel(int id) {
        IHMIServiceApp hmi = this.framework.getHmiServiceApp();
        return hmi == null ? null : hmi.getLabelModel(id);
    }

    private String modelText(int id) {
        try {
            LabelModelApp model = labelModel(id);
            return model == null ? null : model.getText();
        } catch (Throwable t) {
            return null;
        }
    }

    /** The model written back with the text it holds: the HMI updates its widgets as for a new track. */
    private void nudge(int id) {
        try {
            LabelModelApp model = labelModel(id);
            if (model != null) {
                model.setText(model.getText());
            }
        } catch (Throwable t) {
            Log.log("clustermedia: model " + id + " not refreshed", t);
        }
    }

    /* ---- helpers ---- */

    private static boolean valid(Object[][] table, int index) {
        return index >= 0 && index < table.length && table[index] != null;
    }

    private static Object first(Object[] a, String className) {
        for (int i = 0; i < a.length; i++) {
            if (Reflect.is(a[i], className)) {
                return a[i];
            }
        }
        return null;
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfRef(Object[] a, Object o) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == o) {
                return i;
            }
        }
        return -1;
    }

    private static boolean same(int[] a, int[] b) {
        if (a == null || b == null || a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        return true;
    }

    private static int[] copy(int[] a) {
        int[] b = new int[a.length];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }
}
