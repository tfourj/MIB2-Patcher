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
 */
public final class Settings {

    private static final String FILE = Patcher.DATA_DIR + "/settings.conf";

    private static Hashtable values = null;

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
        save();
        Log.log("setting " + key + "=" + value);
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

    private static void save() {
        try {
            new File(Patcher.DATA_DIR).mkdirs();
            File tmp = new File(FILE + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(("# MIB2-Patcher " + Patcher.VERSION + " settings, changed from the MMI menu\n")
                        .getBytes("ISO-8859-1"));
                Enumeration keys = sortedKeys();
                while (keys.hasMoreElements()) {
                    String key = (String) keys.nextElement();
                    out.write((key + "=" + values.get(key) + "\n").getBytes("ISO-8859-1"));
                }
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
