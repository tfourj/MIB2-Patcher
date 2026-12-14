package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Modules;
import mib2patcher.Patcher;
import mib2patcher.Versions;

/** Versions, and each module with a box ticked while it is on. New class, not part of lsd.jxe. */
final class StatusScreen extends MenuScreen {

    private Row installed;

    StatusScreen(MenuScreen parent) {
        super("Status", parent);
    }

    protected void createRows(int terminal) {
        add(new Row("Menu version: " + Patcher.VERSION, null));
        this.installed = new Row("", null);
        add(this.installed);
        Module[] all = Modules.all();
        for (int i = 0; i < all.length; i++) {
            final Module module = all[i];
            add(new CheckRow(module.getName(), new TickModel.Ticked() {
                public boolean ticked() {
                    return module.isOn();
                }
            }, null));
        }
        update();
    }

    protected void update() {
        if (this.installed == null) {
            return;
        }
        String version = Versions.installed();
        this.installed.setText("Installed: " + (version != null ? version : "not found"));
    }
}
