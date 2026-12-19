package mib2patcher.menu;

import mib2patcher.Command;
import mib2patcher.LogSaver;
import mib2patcher.Tools;
import mib2patcher.Versions;

/**
 * Check for updates, force an update from the card, uninstall. New class, not
 * part of lsd.jxe.
 *
 * Every action asks first, showing the installed version and the one on the
 * card, then runs patcher.sh in the background and reports how it ended. The
 * update runs the patcher on the card, uninstall the copy on the unit.
 *
 * While patcher.sh runs, a greyed line shows its newest output and the keys
 * are locked (Menu.setLocked): only the knob and the volume work, so the
 * screen can't be left halfway. Cancel asks patcher.sh to stop; an update
 * stops while it still copies and changes nothing (exit code 130), later it
 * finishes first.
 *
 * After every run the logs are saved to the SD card, as Debug's Save logs
 * does, and the screen says where. A run that finished offers Reboot now and
 * Exit without reboot.
 *
 * The versions are read in the background too: reading the SD card on the HMI
 * thread froze the screen.
 */
final class UpdateScreen extends MenuScreen {

    // How often the status line reads the command's output
    private static final long STATUS_MS = 1000;
    // The cancel row while there is nothing to cancel
    private static final RowAction WAIT = new RowAction() {
        public void pressed(int terminal) {
        }
    };

    private final PromptScreen prompt;
    // Only one patcher.sh at a time, from the start until the logs are saved
    private boolean running = false;
    // While the command itself runs; the status line follows its output
    private volatile boolean commandRunning = false;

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

    private void askUpdate(final boolean force, int terminal) {
        final String title = force ? "Force update" : "Update";
        if (this.running) {
            showRunning(title, terminal);
            return;
        }
        this.prompt.ask(title, new String[] {"Checking SD1, SD2 and USB..."}, null, null, "Back", true);
        Menu.open(this.prompt, terminal);
        inBackground(new Runnable() {
            public void run() {
                final String installed = Versions.installed();
                final String installedBuild = Versions.installedBuild();
                final String script = Versions.cardScript();
                final String card = Versions.read(script);
                final String cardBuild = Versions.readBuild(script);
                Menu.post(new Runnable() {
                    public void run() {
                        showUpdate(title, force, new String[] {installed, installedBuild, card, cardBuild}, script);
                    }
                });
            }
        });
    }

    // Runs on the HMI thread with the versions and builds read in the background: installed, its build, the
    // card's version and its build
    private void showUpdate(String title, boolean force, String[] versions, final String script) {
        String installed = versions[0];
        String card = versions[2];
        String installedLine = "Installed: " + (installed != null ? withBuild(installed, versions[1]) : "none");
        if (script == null || card == null) {
            this.prompt.ask(title, new String[] {installedLine, "No mib2-patcher folder on SD1, SD2 or USB"},
                    null, null, "Back", false);
        } else {
            String cardLine = "On " + Versions.cardName(script) + ": " + withBuild(card, versions[3]);
            final String action = force ? "update-force" : "update";
            RowAction run = new RowAction() {
                public void pressed(int terminal) {
                    run(script, action, terminal);
                }
            };
            if (force) {
                this.prompt.ask(title, new String[] {installedLine, cardLine}, "Install " + card, run, "Cancel",
                        false);
            } else if (Versions.isNewer(card, installed)) {
                this.prompt.ask(title, new String[] {installedLine, cardLine}, "Update to " + card, run, "Cancel",
                        false);
            } else if (Versions.isOtherBuild(card, versions[3], installed, versions[1])) {
                this.prompt.ask(title, new String[] {installedLine, cardLine, "Same version, another build"},
                        "Update to " + withBuild(card, versions[3]), run, "Cancel", false);
            } else {
                this.prompt.ask(title, new String[] {installedLine, cardLine, "Already up to date"}, null, null,
                        "Back", false);
            }
        }
    }

    // "2.0.0 (a7cb75c)", or the version alone when the build is not known
    private static String withBuild(String version, String build) {
        return build != null ? version + " (" + build + ")" : version;
    }

    private void askUninstall(int terminal) {
        if (this.running) {
            showRunning("Uninstall", terminal);
            return;
        }
        this.prompt.ask("Uninstall", new String[] {"Checking the installed version..."}, null, null, "Back", true);
        Menu.open(this.prompt, terminal);
        inBackground(new Runnable() {
            public void run() {
                final String installed = Versions.installed();
                Menu.post(new Runnable() {
                    public void run() {
                        showUninstall(installed);
                    }
                });
            }
        });
    }

    // Runs on the HMI thread with the version read in the background
    private void showUninstall(final String installed) {
        if (installed == null) {
            this.prompt.ask("Uninstall", new String[] {"MIB2-Patcher is not installed"}, null, null, "Back", false);
        } else {
            this.prompt.ask("Uninstall", new String[] {"Removes MIB2-Patcher " + installed,
                "and every module from the unit"}, "Uninstall", new RowAction() {
                    public void pressed(int terminal) {
                        run(Versions.installedScript(), "uninstall", terminal);
                    }
                }, "Cancel", false);
        }
    }

    private static void inBackground(Runnable work) {
        Thread thread = new Thread(work, "MIB2PatcherUpdate");
        thread.setDaemon(true);
        thread.start();
    }

    private void showRunning(String title, int terminal) {
        this.prompt.ask(title, new String[] {"patcher.sh is still running"}, null, null, "Back", false);
        Menu.open(this.prompt, terminal);
    }

    // Runs on the HMI thread; the command and the log copy report back through Menu.post
    private void run(String script, final String action, int terminal) {
        if (this.running) {
            return;
        }
        this.running = true;
        this.commandRunning = true;
        Menu.setLocked(true);
        final String title = this.prompt.getTitle();
        this.prompt.ask(title, new String[] {"Running " + action + "...", "This can take a few minutes"}, null, null,
                "Cancel", new RowAction() {
                    public void pressed(int terminal) {
                        cancel(title);
                    }
                }, true);
        watchOutput();
        Command.start(script, action, new Command.Done() {
            public void finished(final int exitCode) {
                commandRunning = false;
                Menu.post(new Runnable() {
                    public void run() {
                        prompt.ask(title, new String[] {result(exitCode), "Saving the logs to the SD card..."},
                                null, null, "Please wait", WAIT, true);
                    }
                });
                LogSaver.start(new LogSaver.Done() {
                    public void finished(final int copied, final String where) {
                        Menu.post(new Runnable() {
                            public void run() {
                                running = false;
                                Menu.setLocked(false);
                                showResult(title, exitCode, copied > 0, where);
                            }
                        });
                    }
                });
            }
        });
    }

    // Runs on the HMI thread: asks patcher.sh to stop, the command reports back when it has
    private void cancel(String title) {
        if (!Command.cancel()) {
            this.prompt.setStatus("Could not cancel");
            return;
        }
        this.prompt.ask(title, new String[] {"Cancelling...", "Stops after the file it copies"}, null, null,
                "Please wait", WAIT, true);
    }

    // Shows the newest line of the command's output in the status line, once a second while it runs
    private void watchOutput() {
        inBackground(new Runnable() {
            public void run() {
                String shown = null;
                while (commandRunning) {
                    try {
                        Thread.sleep(STATUS_MS);
                    } catch (InterruptedException e) {
                        return;
                    }
                    final String line = Command.lastLine();
                    if (line != null && !line.equals(shown)) {
                        shown = line;
                        Menu.post(new Runnable() {
                            public void run() {
                                if (commandRunning) {
                                    prompt.setStatus(line);
                                }
                            }
                        });
                    }
                }
            }
        });
    }

    private static String result(int exitCode) {
        if (exitCode == Command.EXIT_CANCELLED) {
            return "Cancelled, nothing changed";
        }
        return exitCode == 0 ? "Finished" : "Failed (exit code " + exitCode + ")";
    }

    // Runs on the HMI thread
    private void showResult(final String title, int exitCode, boolean saved, String where) {
        if (exitCode == Command.EXIT_CANCELLED) {
            String logs = saved ? "Logs: " + where : "Logs not saved: " + where;
            this.prompt.ask(title, new String[] {result(exitCode), logs}, null, null, "Back", false);
            return;
        }
        if (exitCode != 0) {
            String[] lines = saved
                ? new String[] {result(exitCode), "The logs are on the SD card:", where}
                : new String[] {result(exitCode), "Logs not saved: " + where, "Log: " + Command.LOG};
            this.prompt.ask(title, lines, null, null, "Back", false);
            return;
        }
        String logs = saved ? "Logs: " + where : "Logs not saved: " + where;
        this.prompt.ask(title, new String[] {result(exitCode), "Reboot the MMI to finish", logs}, "Reboot now",
                new RowAction() {
                    public void pressed(int terminal) {
                        reboot(title);
                    }
                }, "Exit without reboot", new RowAction() {
                    public void pressed(int terminal) {
                        Menu.close(terminal);
                    }
                }, false);
    }

    // Runs on the HMI thread; the reboot command runs in the background
    private void reboot(final String title) {
        this.prompt.ask(title, new String[] {"Rebooting the MMI..."}, null, null, "Back", true);
        inBackground(new Runnable() {
            public void run() {
                final String failed = Tools.reboot();
                if (failed == null) {
                    return;
                }
                Menu.post(new Runnable() {
                    public void run() {
                        prompt.ask(title, new String[] {failed, "Reboot the MMI by hand"}, null, null, "Back", false);
                    }
                });
            }
        });
    }
}
