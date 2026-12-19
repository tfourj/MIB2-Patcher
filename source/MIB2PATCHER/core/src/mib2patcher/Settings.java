package mib2patcher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

/**
 * The settings of the core and every module, one key=value per line in
 * /mnt/persist/mib2-patcher/settings.conf. New class, not part of lsd.jxe.
 *
 * Keys are "<module>.<setting>", e.g. "buttons.joker=next". The file is read
 * once and written on every change: to a temporary file first, then renamed,
 * so a reset in the middle never leaves half a file. Lines starting with #
 * are comments.
 *
 * A change works in memory at once. The file is written by a background
 * thread, because a write to /mnt/persist sometimes takes seconds and the
 * menu would wait for it. Changes made while one is written are saved
 * together right after it.
 */
public final class Settings {

    private static final String FILE = Patcher.DATA_DIR + "/settings.conf";

    private static Hashtable values = null;

    // The file's next contents, null when nothing waits; guarded by SAVE_LOCK
    private static final Object SAVE_LOCK = new Object();
    private static String unsaved = null;
    private static boolean writerStarted = false;

    private Settings() {
    }

    /** The value of key, or def when the file doesn't set it. */
    public static synchronized String get(String key, String def) {
        load();
        String value = (String) values.get(key);
        return value != null ? value : def;
    }

    /** True if key is "on"; def when the file doesn't set it. */
    public static boolean isOn(String key, boolean def) {
        return "on".equals(get(key, def ? "on" : "off"));
    }

    /** Sets key and writes the file. */
    public static synchronized void set(String key, String value) {
        load();
        if (value.equals(values.get(key))) {
            return;
        }
        values.put(key, value);
        Log.log("setting " + key + "=" + value);
        save(text());
    }

    public static void setOn(String key, boolean on) {
        set(key, on ? "on" : "off");
    }

    private static void load() {
        if (values != null) {
            return;
        }
        values = new Hashtable();
        File file = new File(FILE);
        if (!file.exists()) {
            return;
        }
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "ISO-8859-1"));
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    int eq = line.indexOf('=');
                    if (line.length() == 0 || line.charAt(0) == '#' || eq <= 0) {
                        continue;
                    }
                    values.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
                }
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            Log.log("settings not read", t);
        }
    }

    // The file's contents for the current values
    private static String text() {
        StringBuffer text = new StringBuffer();
        text.append("# MIB2-Patcher ").append(Patcher.VERSION).append(" settings, changed from the MMI menu\n");
        Enumeration keys = sortedKeys();
        while (keys.hasMoreElements()) {
            String key = (String) keys.nextElement();
            text.append(key).append('=').append(values.get(key)).append('\n');
        }
        return text.toString();
    }

    // Hands the contents to the writer thread, starting it on first use
    private static void save(String text) {
        synchronized (SAVE_LOCK) {
            unsaved = text;
            SAVE_LOCK.notify();
            if (writerStarted) {
                return;
            }
            writerStarted = true;
        }
        try {
            Thread writer = new Thread(new Runnable() {
                public void run() {
                    writeLoop();
                }
            }, "MIB2PatcherSettings");
            writer.setDaemon(true);
            writer.start();
        } catch (Throwable t) {
            Log.log("settings writer not started, saving here", t);
            synchronized (SAVE_LOCK) {
                writerStarted = false;
                unsaved = null;
            }
            write(text);
        }
    }

    private static void writeLoop() {
        while (true) {
            String text;
            try {
                synchronized (SAVE_LOCK) {
                    while (unsaved == null) {
                        SAVE_LOCK.wait();
                    }
                    text = unsaved;
                    unsaved = null;
                }
            } catch (InterruptedException e) {
                return;
            }
            write(text);
        }
    }

    private static void write(String text) {
        try {
            new File(Patcher.DATA_DIR).mkdirs();
            File tmp = new File(FILE + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(text.getBytes("ISO-8859-1"));
            } finally {
                out.close();
            }
            File file = new File(FILE);
            file.delete();
            if (!tmp.renameTo(file)) {
                Log.log("settings not saved: rename failed");
            }
        } catch (Throwable t) {
            Log.log("settings not saved", t);
        }
    }

    // Sorted, so the file reads module by module
    private static Enumeration sortedKeys() {
        Vector sorted = new Vector();
        Enumeration keys = values.keys();
        while (keys.hasMoreElements()) {
            String key = (String) keys.nextElement();
            int i = 0;
            while (i < sorted.size() && ((String) sorted.elementAt(i)).compareTo(key) < 0) {
                i++;
            }
            sorted.insertElementAt(key, i);
        }
        return sorted.elements();
    }
}
