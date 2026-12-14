package mib2patcher.menu;

import mib2patcher.KillSwitch;
import mib2patcher.LogSaver;
import mib2patcher.Patcher;
import mib2patcher.Settings;
import mib2patcher.Tools;

/** Tools for finding problems, and the version with the commit it was built from. New class, not part of lsd.jxe. */
final class DebugScreen extends MenuScreen {

    // Only one copy at a time; set on the HMI thread, cleared by the copy's thread
    private volatile boolean saving = false;

    DebugScreen(MenuScreen parent) {
        super("Debug", parent);
    }

    protected void createRows(int terminal) {
        // Ticked while a card or stick has mib2-patcher.disable. Only the file switches it, so always greyed out
        CheckRow killSwitch = new CheckRow("Kill switch", new TickModel.Ticked() {
            public boolean ticked() {
                return KillSwitch.foundOn() != null;
            }
        }, new RowAction() {
            public void pressed(int terminal) {
            }
        });
        killSwitch.setEnabled(false);
        add(killSwitch);
        add(CheckRow.onOff("Key log", new ChoiceListener() {
            public int current() {
                return Settings.isOn(MenuFilter.KEY_LOG, false) ? 1 : 0;
            }

            public void selected(int index) {
                MenuFilter.setKeyLog(index == 1);
            }
        }, this));
        add(CheckRow.onOff("Show on MENU screen", new ChoiceListener() {
            public int current() {
                return Menu.softKeyShown() ? 1 : 0;
            }

            public void selected(int index) {
                Menu.setSoftKeyShown(index == 1);
            }
        }, this));
        add(new Row("Save logs to SD card", new RowAction() {
            public void pressed(int terminal) {
                saveLogs();
            }
        }));
        add(new Row("Open GEM", new RowAction() {
            public void pressed(int terminal) {
                Overlay.message(Tools.openGem(terminal), null);
            }
        }));
        add(new Row("Open REM", new RowAction() {
            public void pressed(int terminal) {
                Overlay.message(Tools.openRem(terminal), null);
            }
        }));
        add(new Row("Restart CarPlay", new RowAction() {
            public void pressed(int terminal) {
                Overlay.message(Tools.restartCarPlay(), null);
            }
        }));
        add(Row.heading("Version: " + Patcher.build()));
    }

    private void saveLogs() {
        if (this.saving) {
            return;
        }
        this.saving = true;
        Overlay.busy("Copying logs...");
        LogSaver.start(new LogSaver.Done() {
            public void finished(int copied, String where) {
                saving = false;
                Overlay.message(copied > 0 ? "Copied " + copied + " log files" : "Logs not copied", where);
            }
        });
    }
}
