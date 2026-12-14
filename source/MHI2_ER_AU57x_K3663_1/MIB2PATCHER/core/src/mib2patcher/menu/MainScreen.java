package mib2patcher.menu;

import mib2patcher.Patcher;

/** The first screen of the menu. New class, not part of lsd.jxe. */
final class MainScreen extends MenuScreen {

    MainScreen() {
        super("MIB2-Patcher", null);
    }

    protected void createRows(int terminal) {
        add(new Row("Version " + Patcher.VERSION, null));
    }
}
