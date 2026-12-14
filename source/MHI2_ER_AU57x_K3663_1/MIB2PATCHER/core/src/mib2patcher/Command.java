package mib2patcher;

/**
 * Runs a patcher.sh action from the HMI in the background. New class, not
 * part of lsd.jxe.
 *
 * The output goes to /mnt/persist/mib2-patcher/menu-command.log; patcher.sh
 * also writes its own log. The HMI never waits for the command.
 */
public final class Command implements Runnable {

    /** Told when the command has finished. Runs on the command's thread. */
    public interface Done {
        void finished(int exitCode);
    }

    public static final String LOG = Patcher.DATA_DIR + "/menu-command.log";

    private final String script;
    private final String action;
    private final Done done;

    private Command(String script, String action, Done done) {
        this.script = script;
        this.action = action;
        this.done = done;
    }

    /** Runs "sh script action" in a new thread. */
    public static void start(String script, String action, Done done) {
        Thread thread = new Thread(new Command(script, action, done), "MIB2PatcherCommand");
        thread.setDaemon(true);
        thread.start();
    }

    public void run() {
        int code = -1;
        try {
            Log.log("running " + this.script + " " + this.action);
            String line = "/bin/sh '" + this.script + "' " + this.action + " > " + LOG + " 2>&1";
            Process process = Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", line});
            code = process.waitFor();
            Log.log(this.action + " finished with exit code " + code);
        } catch (Throwable t) {
            Log.log(this.action + " failed", t);
        }
        this.done.finished(code);
    }
}
