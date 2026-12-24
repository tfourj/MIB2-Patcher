package mib2patcher;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.Calendar;
import java.util.Date;

import de.audi.atip.metrics.AbstractMetrics;
import de.audi.atip.metrics.DateMetric;

/**
 * Copies the logs to the SD card or USB stick. New class, not part of
 * lsd.jxe.
 *
 * Runs in its own thread. It takes the first card with a mib2-patcher folder,
 * else the first card that is in (SD1, SD2, USB), makes it writable as
 * patcher.sh does (mount -uw), and copies into mib2-patcher/logs/<date>-<n>/
 * on it, like 20261214-003:
 * - the logs, settings and lsd.txt in /mnt/persist/mib2-patcher and its folders,
 * - the v1 patch logs in /mnt/persist,
 * - the system log (sloginfo).
 *
 * Every line goes through Redactor first, so the VIN, SIM numbers and
 * Bluetooth addresses never reach the card.
 *
 * The date is the MMI's clock, the one the screen shows: the unit's own clock
 * is not set. <n> is one more than the highest number of that date already on
 * the card, so a deleted folder never gets its number back.
 */
public final class LogSaver implements Runnable {

    /** Told how the copy ended. Runs on the copy's thread. */
    public interface Done {
        /**
         * @param copied number of files copied, 0 if it failed
         * @param where e.g. "SD1: mib2-patcher/logs/20261214-003", or why it failed
         */
        void finished(int copied, String where);
    }

    private static final String FOLDER = "mib2-patcher/logs";
    /** Used in a folder name while the MMI has no date yet. */
    private static final String NO_DATE = "nodate";
    /** A clock before this year is not set. */
    private static final int FIRST_YEAR = 2015;
    private static final String PERSIST = "/mnt/persist";
    // One byte per character, so a log's bytes stay as they are
    private static final String ENCODING = "ISO-8859-1";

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
                exec("mount -uw " + card);
                File logs = new File(card + "/" + FOLDER);
                logs.mkdirs();
                String name = FOLDER + "/" + nextName(logs.list(), date());
                File dir = new File(card + "/" + name);
                if (!dir.mkdirs()) {
                    where = "Can't write to " + Versions.cardName(card);
                } else {
                    copied = copyLogs(new File(Patcher.DATA_DIR), dir, "");
                    copied += copyLogs(new File(PERSIST), dir, "persist-");
                    if (saveSystemLog(new File(dir, "sloginfo.txt"))) {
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

    // The first card with a mib2-patcher folder, else the first card that is in: its folder exists and can be listed
    static String findCard() {
        for (int i = 0; i < Patcher.CARDS.length; i++) {
            if (new File(Patcher.CARDS[i] + "/mib2-patcher").isDirectory()) {
                return Patcher.CARDS[i];
            }
        }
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
            copyRedacted(new FileInputStream(from), to);
            return true;
        } catch (Throwable t) {
            Log.log("copying " + from + " failed", t);
            return false;
        }
    }

    private static boolean saveSystemLog(File to) {
        try {
            Process process = Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", "sloginfo 2>&1"});
            copyRedacted(process.getInputStream(), to);
            process.waitFor();
        } catch (Throwable t) {
            Log.log("system log not saved", t);
        }
        return to.length() > 0;
    }

    // Copies text line by line through Redactor, and closes in
    private static void copyRedacted(InputStream in, File to) throws IOException {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, ENCODING));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(to), ENCODING));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    writer.write(Redactor.redact(line));
                    writer.write('\n');
                }
            } finally {
                writer.close();
            }
        } finally {
            in.close();
        }
    }

    static void exec(String command) {
        try {
            Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", command}).waitFor();
        } catch (Throwable t) {
            Log.log("running " + command + " failed", t);
        }
    }

    /**
     * The name of the next folder of the day in a logs folder with these names: the date, then one more than the
     * highest number of that date there, at least 3 digits. 20261214-001, 20261214-003 give 20261214-004.
     */
    static String nextName(String[] names, String date) {
        String prefix = (date != null ? date : NO_DATE) + "-";
        int last = 0;
        for (int i = 0; names != null && i < names.length; i++) {
            int number = number(names[i], prefix);
            if (number > last) {
                last = number;
            }
        }
        String number = String.valueOf(last + 1);
        while (number.length() < 3) {
            number = "0" + number;
        }
        return prefix + number;
    }

    // The number after the prefix, 0 if the name is not prefix and digits
    private static int number(String name, String prefix) {
        if (!name.startsWith(prefix) || name.length() == prefix.length() || name.length() > prefix.length() + 6) {
            return 0;
        }
        int value = 0;
        for (int i = prefix.length(); i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') {
                return 0;
            }
            value = value * 10 + (c - '0');
        }
        return value;
    }

    /** Today as YYYYMMDD from the MMI's clock, else from the unit's, null if neither is set. */
    static String date() {
        String date = format(mmiDate());
        return date != null ? date : format(new Date());
    }

    // The date the MMI shows, as the firmware's screenshot names take it, or null
    private static Date mmiDate() {
        try {
            AbstractMetrics metric = Patcher.framework().getSysApp().getClock().getMetric();
            if (metric instanceof DateMetric) {
                return ((DateMetric) metric).getDate();
            }
            Log.log("no MMI date, the clock has " + metric);
        } catch (Throwable t) {
            Log.log("no MMI date", t);
        }
        return null;
    }

    // YYYYMMDD, or null for no date or one before FIRST_YEAR
    private static String format(Date date) {
        if (date == null) {
            return null;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        if (calendar.get(Calendar.YEAR) < FIRST_YEAR) {
            return null;
        }
        return calendar.get(Calendar.YEAR) + two(calendar.get(Calendar.MONTH) + 1)
                + two(calendar.get(Calendar.DAY_OF_MONTH));
    }

    private static String two(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
