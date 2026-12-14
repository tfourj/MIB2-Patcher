package mib2patcher.menu;

import mib2patcher.Settings;

/** Tools for finding problems. New class, not part of lsd.jxe. */
final class DebugScreen extends MenuScreen {

    DebugScreen(MenuScreen parent) {
        super("Debug", parent);
    }

    protected void createRows(int terminal) {
        add(CheckRow.onOff("Key log", new ChoiceListener() {
            public int current() {
                return Settings.isOn(MenuFilter.KEY_LOG, false) ? 1 : 0;
            }

            public void selected(int index) {
                MenuFilter.setKeyLog(index == 1);
            }
        }, this));
    }
}
