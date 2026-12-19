package mib2patcher;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;

/**
 * The core log, /mnt/persist/mib2-patcher/hmi.log. New class, not part of
 * lsd.jxe.
 *
 * A log bigger than 64 KB moves to hmi.log.old, so it can't fill
 * /mnt/persist. Logging never throws into the HMI.
 */
public final class Log {

    private static final String FILE = Patcher.DATA_DIR + "/hmi.log";
    private static final long MAX_SIZE = 65536;

    private Log() {
    }

    /** Appends a line. */
    public static synchronized void log(String message) {
        try {
            File file = new File(FILE);
            if (file.length() > MAX_SIZE) {
                File old = new File(FILE + ".old");
                old.delete();
                file.renameTo(old);
            }
            FileOutputStream out = new FileOutputStream(FILE, true);
            try {
                out.write((System.currentTimeMillis() + " " + message + "\n").getBytes("ISO-8859-1"));
            } finally {
                out.close();
            }
        } catch (Throwable t) {
            // Logging is best effort
        }
    }

    /** Appends a line and the stack trace. */
    public static synchronized void log(String message, Throwable t) {
        log(message + ": " + t);
        try {
            PrintStream out = new PrintStream(new FileOutputStream(FILE, true));
            try {
                t.printStackTrace(out);
            } finally {
                out.close();
            }
        } catch (Throwable ignored) {
            // Logging is best effort
        }
    }
}
