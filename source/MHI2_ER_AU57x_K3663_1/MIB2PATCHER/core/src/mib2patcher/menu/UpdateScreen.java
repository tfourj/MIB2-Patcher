package mib2patcher.menu;

import mib2patcher.Command;
import mib2patcher.Versions;

/**
 * Check for updates, force an update from the card, uninstall. New class, not
 * part of lsd.jxe.
 *
 * Every action asks first, showing the installed version and the one on the
 * card, then runs patcher.sh in the background and reports how it ended. The
 * update runs the patcher on the card, uninstall the copy on the unit.
 */
final class UpdateScreen extends MenuScreen {

    private final PromptScreen prompt;
    // Only one patcher.sh at a time
    private boolean running = false;

    UpdateScreen(MenuScreen parent) {
        super("Update / Uninstall", parent);
        this.prompt = new PromptScreen(this);
    }

    protected void createRows(int terminal) {
        add(new Row("Check for updates", new RowAction() {
            public void pressed(int terminal) {
                askUpdate(false, terminal);
            }
        }));
        add(new Row("Force update from SD card", new RowAction() {
            public void pressed(int terminal) {
                askUpdate(true, terminal);
            }
        }));
        add(new Row("Uninstall", new RowAction() {
            public void pressed(int terminal) {
                askUninstall(terminal);
            }
        }));
    }

    private void askUpdate(boolean force, int terminal) {
        String title = force ? "Force update" : "Update";
        if (this.running) {
            showRunning(title, terminal);
            return;
        }
        String installed = Versions.installed();
        final String script = Versions.cardScript();
        String card = Versions.read(script);
        String installedLine = "Installed: " + (installed != null ? installed : "none");
        if (script == null || card == null) {
            this.prompt.ask(title, new String[] {installedLine, "No mib2-patcher folder on SD1, SD2 or USB"},
                    null, null, "Back");
        } else {
            String cardLine = "On " + Versions.cardName(script) + ": " + card;
            final String action = force ? "update-force" : "update";
            RowAction run = new RowAction() {
                public void pressed(int terminal) {
                    run(script, action, terminal);
                }
            };
            if (force) {
                this.prompt.ask(title, new String[] {installedLine, cardLine}, "Install " + card, run, "Cancel");
            } else if (Versions.isNewer(card, installed)) {
                this.prompt.ask(title, new String[] {installedLine, cardLine}, "Update to " + card, run, "Cancel");
            } else {
                this.prompt.ask(title, new String[] {installedLine, cardLine, "Already up to date"}, null, null,
                        "Back");
            }
        }
        Menu.open(this.prompt, terminal);
    }

    private void askUninstall(int terminal) {
        if (this.running) {
            showRunning("Uninstall", terminal);
            return;
        }
        final String installed = Versions.installed();
        if (installed == null) {
            this.prompt.ask("Uninstall", new String[] {"MIB2-Patcher is not installed"}, null, null, "Back");
        } else {
            this.prompt.ask("Uninstall", new String[] {"Removes MIB2-Patcher " + installed,
                "and every module from the unit"}, "Uninstall", new RowAction() {
                    public void pressed(int terminal) {
                        run(Versions.installedScript(), "uninstall", terminal);
                    }
                }, "Cancel");
        }
        Menu.open(this.prompt, terminal);
    }

    private void showRunning(String title, int terminal) {
        this.prompt.ask(title, new String[] {"patcher.sh is still running"}, null, null, "Back");
        Menu.open(this.prompt, terminal);
    }

    // Runs on the HMI thread; the command reports back through Menu.post
    private void run(String script, final String action, int terminal) {
        if (this.running) {
            return;
        }
        this.running = true;
        final String title = this.prompt.getTitle();
        this.prompt.ask(title, new String[] {"Running " + action + "...", "This can take a few minutes"}, null, null,
                "Back");
        Command.start(script, action, new Command.Done() {
            public void finished(final int exitCode) {
                Menu.post(new Runnable() {
                    public void run() {
                        running = false;
                        String[] lines = exitCode == 0
                            ? new String[] {"Finished", "Reboot the MMI to finish", "Log: " + Command.LOG}
                            : new String[] {"Failed (exit code " + exitCode + ")", "Nothing to reboot for",
                                "Log: " + Command.LOG};
                        prompt.ask(title, lines, null, null, "Back");
                    }
                });
            }
        });
    }
}
