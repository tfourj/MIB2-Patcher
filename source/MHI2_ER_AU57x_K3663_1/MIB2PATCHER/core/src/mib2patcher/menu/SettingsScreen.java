package mib2patcher.menu;

/** Settings of the whole patcher, not of one module, and the Debug screen. New class, not part of lsd.jxe. */
final class SettingsScreen extends MenuScreen {

    private final MenuScreen debug;

    SettingsScreen(MenuScreen parent) {
        super("Settings", parent);
        this.debug = new DebugScreen(this);
    }

    protected void createRows(int terminal) {
        add(CheckRow.onOff("Show on MENU screen", new ChoiceListener() {
            public int current() {
                return Menu.softKeyShown() ? 1 : 0;
            }

            public void selected(int index) {
                Menu.setSoftKeyShown(index == 1);
            }
        }, this));
        add(MainScreen.opener("Debug", this.debug));
    }
}
