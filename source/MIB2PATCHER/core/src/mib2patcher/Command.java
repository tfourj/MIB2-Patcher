package mib2patcher;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

/**
 * Runs a patcher.sh action from the HMI in the background. New class, not
 * part of lsd.jxe.
 *
 * The output goes to /mnt/persist/mib2-patcher/menu-command.log; patcher.sh
 * also writes its own log. The HMI never waits for the command. lastLine()
 * reads the newest line of the output while it runs, and cancel() asks
 * patcher.sh to stop: it checks for the cancel file while an update copies.
 */
public final class Command implements Runnable {

    /** Told when the command has finished. Runs on the command's thread. */
    public interface Done {
        void finished(int exitCode);
    }

    public static final String LOG = Patcher.DATA_DIR + "/menu-command.log";
    /** The exit code of an update that was cancelled before it changed anything. */
    public static final int EXIT_CANCELLED = 130;

    private static final String CANCEL_FILE = Patcher.DATA_DIR + "/cancel";
    // The end of the output that lastLine() reads
    private static final int TAIL = 512;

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
        new File(CANCEL_FILE).delete();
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
        new File(CANCEL_FILE).delete();
        this.done.finished(code);
    }

    /** Asks the running update to stop. False if the request could not be written. */
    public static boolean cancel() {
        try {
            new FileOutputStream(CANCEL_FILE).close();
            Log.log("cancel requested");
            return true;
        } catch (Throwable t) {
            Log.log("cancel not requested", t);
            return false;
        }
    }

    /** The last line of the output so far, or null. Never throws. */
    public static String lastLine() {
        RandomAccessFile file = null;
        try {
            file = new RandomAccessFile(LOG, "r");
            long start = Math.max(0, file.length() - TAIL);
            byte[] bytes = new byte[(int) (file.length() - start)];
            file.seek(start);
            file.readFully(bytes);
            String text = new String(bytes).trim();
            int newline = Math.max(text.lastIndexOf('\n'), text.lastIndexOf('\r'));
            String line = text.substring(newline + 1).trim();
            return line.length() > 0 ? line : null;
        } catch (Throwable t) {
            return null;
        } finally {
            try {
                if (file != null) {
                    file.close();
                }
            } catch (Throwable t) {
                // Closed or never opened
            }
        }
    }
}
