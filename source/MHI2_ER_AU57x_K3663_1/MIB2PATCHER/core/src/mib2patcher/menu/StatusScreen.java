package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Modules;
import mib2patcher.Patcher;
import mib2patcher.Versions;

/** Versions and module states. New class, not part of lsd.jxe. */
final class StatusScreen extends MenuScreen {

    private Row installed;
    private Row[] modules;

    StatusScreen(MenuScreen parent) {
        super("Status", parent);
    }

    protected void createRows(int terminal) {
        add(new Row("Menu version: " + Patcher.VERSION, null));
        this.installed = new Row("", null);
        add(this.installed);
        Module[] all = Modules.all();
        this.modules = new Row[all.length];
        for (int i = 0; i < all.length; i++) {
            this.modules[i] = new Row("", null);
            add(this.modules[i]);
        }
        update();
    }

    protected void update() {
        if (this.installed == null) {
            return;
        }
        String version = Versions.installed();
        this.installed.setText("Installed: " + (version != null ? version : "not found"));
        Module[] all = Modules.all();
        for (int i = 0; i < all.length && i < this.modules.length; i++) {
            this.modules[i].setText(all[i].getName() + ": " + (all[i].isOn() ? "On" : "Off"));
        }
    }
}
