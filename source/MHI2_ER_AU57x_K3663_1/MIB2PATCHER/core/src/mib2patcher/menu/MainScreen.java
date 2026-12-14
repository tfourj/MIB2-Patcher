package mib2patcher.menu;

/** The first screen of the menu. New class, not part of lsd.jxe. */
final class MainScreen extends MenuScreen {

    private final MenuScreen status;
    private final MenuScreen modules;
    private final MenuScreen update;
    private final MenuScreen debug;

    MainScreen() {
        super("MIB2-Patcher", null);
        this.status = new StatusScreen(this);
        this.modules = new ModulesScreen(this);
        this.update = new UpdateScreen(this);
        this.debug = new DebugScreen(this);
    }

    protected void createRows(int terminal) {
        add(opener("Status", this.status));
        add(opener("Modules", this.modules));
        add(opener("Update / Uninstall", this.update));
        add(opener("Debug", this.debug));
    }

    /** A row that opens screen. */
    static Row opener(String text, final MenuScreen screen) {
        return new Row(text, new RowAction() {
            public void pressed(int terminal) {
                Menu.open(screen, terminal);
            }
        });
    }
}
