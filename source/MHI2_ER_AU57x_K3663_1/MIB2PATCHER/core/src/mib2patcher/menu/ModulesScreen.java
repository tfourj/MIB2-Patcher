package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Modules;

/** One row per module, each opening the module's screen. New class, not part of lsd.jxe. */
final class ModulesScreen extends MenuScreen {

    private final ModuleScreen[] screens;

    ModulesScreen(MenuScreen parent) {
        super("Modules", parent);
        Module[] all = Modules.all();
        this.screens = new ModuleScreen[all.length];
        for (int i = 0; i < all.length; i++) {
            this.screens[i] = new ModuleScreen(all[i], this);
        }
    }

    protected void createRows(int terminal) {
        if (this.screens.length == 0) {
            add(new Row("No modules in this version", null));
        }
        for (int i = 0; i < this.screens.length; i++) {
            add(MainScreen.opener(this.screens[i].getModule().getName(), this.screens[i]));
        }
    }
}
