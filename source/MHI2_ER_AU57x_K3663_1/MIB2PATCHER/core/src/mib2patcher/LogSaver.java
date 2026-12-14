package mib2patcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Calendar;

/**
 * Copies the logs to the SD card or USB stick. New class, not part of
 * lsd.jxe.
 *
 * Runs in its own thread. It takes the first card that is in (SD1, SD2, USB),
 * makes it writable as patcher.sh does (mount -uw), and copies into
 * mib2-patcher-logs/<date>-<time>/ on it:
 * - the logs, settings and lsd.txt in /mnt/persist/mib2-patcher and its folders,
 * - the v1 patch logs in /mnt/persist,
 * - the system log (sloginfo).
 */
public final class LogSaver implements Runnable {

    /** Told how the copy ended. Runs on the copy's thread. */
    public interface Done {
        /**
         * @param copied number of files copied, 0 if it failed
         * @param where e.g. "SD1: mib2-patcher-logs/20261214-153000", or why it failed
         */
        void finished(int copied, String where);
    }

    private static final String FOLDER = "mib2-patcher-logs";
    private static final String PERSIST = "/mnt/persist";
    private static final int BUFFER = 8192;

    private final Done done;

    private LogSaver(Done done) {
        this.done = done;
    }

    /** Starts the copy in a new thread. */
    public static void start(Done done) {
        Thread thread = new Thread(new LogSaver(done), "MIB2PatcherLogSaver");
        thread.setDaemon(true);
        thread.start();
    }

    public void run() {
        int copied = 0;
        String where;
        try {
            String card = findCard();
            if (card == null) {
                where = "No SD card or USB stick found";
            } else {
                String name = FOLDER + "/" + stamp();
                File dir = new File(card + "/" + name);
                exec("mount -uw " + card);
                if (!dir.isDirectory() && !dir.mkdirs()) {
                    where = "Can't write to " + Versions.cardName(card);
                } else {
                    copied = copyLogs(new File(Patcher.DATA_DIR), dir, "");
                    copied += copyLogs(new File(PERSIST), dir, "persist-");
                    exec("sloginfo > '" + dir.getPath() + "/sloginfo.txt' 2>&1");
                    if (new File(dir, "sloginfo.txt").length() > 0) {
                        copied++;
                    }
                    where = Versions.cardName(card) + ": " + name;
                }
            }
        } catch (Throwable t) {
            Log.log("saving logs failed", t);
            copied = 0;
            where = "Copy failed: " + t.getMessage();
        }
        Log.log("saved " + copied + " log files to " + where);
        this.done.finished(copied, where);
    }

    // The first card that is in: its folder exists and can be listed
    private static String findCard() {
        for (int i = 0; i < Patcher.CARDS.length; i++) {
            File card = new File(Patcher.CARDS[i]);
            if (card.isDirectory() && card.list() != null) {
                return Patcher.CARDS[i];
            }
        }
        return null;
    }

    // Copies the logs and settings of a folder, and of the folders in it for the data folder
    private static int copyLogs(File from, File to, String prefix) {
        String[] names = from.list();
        if (names == null) {
            return 0;
        }
        int copied = 0;
        boolean data = prefix.length() == 0;
        for (int i = 0; i < names.length; i++) {
            File file = new File(from, names[i]);
            if (data && file.isDirectory()) {
                copied += copyLogs(file, to, names[i] + "-");
            } else if (file.isFile() && isLog(names[i], data) && copy(file, new File(to, prefix + names[i]))) {
                copied++;
            }
        }
        return copied;
    }

    private static boolean isLog(String name, boolean data) {
        return name.endsWith(".log") || name.endsWith(".log.old")
                || (data && (name.endsWith(".conf") || name.endsWith(".txt")));
    }

    private static boolean copy(File from, File to) {
        try {
            InputStream in = new FileInputStream(from);
            try {
                OutputStream out = new FileOutputStream(to);
                try {
                    byte[] buffer = new byte[BUFFER];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        out.write(buffer, 0, n);
                    }
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
            return true;
        } catch (Throwable t) {
            Log.log("copying " + from + " failed", t);
            return false;
        }
    }

    private static void exec(String command) {
        try {
            Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", command}).waitFor();
        } catch (Throwable t) {
            Log.log("running " + command + " failed", t);
        }
    }

    // e.g. 20261214-153000, from the unit's clock
    private static String stamp() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.YEAR) + two(now.get(Calendar.MONTH) + 1) + two(now.get(Calendar.DAY_OF_MONTH)) + "-"
                + two(now.get(Calendar.HOUR_OF_DAY)) + two(now.get(Calendar.MINUTE)) + two(now.get(Calendar.SECOND));
    }

    private static String two(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
