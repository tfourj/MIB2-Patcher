package mib2patcher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;

/**
 * The installed MIB2-Patcher and the one on an SD card or USB stick. New
 * class, not part of lsd.jxe.
 *
 * Both versions are the VERSION="x.y.z" line of their patcher.sh, the same
 * line the patcher reads.
 */
public final class Versions {

    private static final String SCRIPT = "patcher.sh";

    private Versions() {
    }

    /** patcher.sh of the copy on the unit. */
    public static String installedScript() {
        return Patcher.UNIT_DIR + "/" + SCRIPT;
    }

    /** The installed version, or null. */
    public static String installed() {
        return read(installedScript());
    }

    /** patcher.sh of the first card or stick with a mib2-patcher folder, or null. */
    public static String cardScript() {
        for (int i = 0; i < Patcher.CARDS.length; i++) {
            String script = Patcher.CARDS[i] + "/mib2-patcher/" + SCRIPT;
            if (new File(script).exists()) {
                return script;
            }
        }
        return null;
    }

    /** The name of the card a path is on, e.g. "SD1", or the path. */
    public static String cardName(String path) {
        if (path.startsWith("/fs/sda0")) {
            return "SD1";
        }
        if (path.startsWith("/fs/sdb0")) {
            return "SD2";
        }
        if (path.startsWith("/fs/usb")) {
            return "USB";
        }
        return path;
    }

    /** The VERSION of a patcher.sh, or null. */
    public static String read(String script) {
        if (script == null) {
            return null;
        }
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(script), "ISO-8859-1"));
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("VERSION=\"") && line.endsWith("\"") && line.length() > 10) {
                        return line.substring(9, line.length() - 1);
                    }
                }
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            Log.log("version of " + script + " not read", t);
        }
        return null;
    }

    /** True if version a is newer than b (dotted numbers, like 1.10.0 > 1.9.2). */
    public static boolean isNewer(String a, String b) {
        if (a == null) {
            return false;
        }
        if (b == null) {
            return true;
        }
        int[] x = parse(a);
        int[] y = parse(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0;
            int q = i < y.length ? y[i] : 0;
            if (p != q) {
                return p > q;
            }
        }
        return false;
    }

    private static int[] parse(String version) {
        java.util.Vector parts = new java.util.Vector();
        int start = 0;
        while (start <= version.length()) {
            int dot = version.indexOf('.', start);
            int end = dot < 0 ? version.length() : dot;
            int value = 0;
            for (int i = start; i < end && Character.isDigit(version.charAt(i)); i++) {
                value = value * 10 + (version.charAt(i) - '0');
            }
            parts.addElement(new Integer(value));
            if (dot < 0) {
                break;
            }
            start = dot + 1;
        }
        int[] numbers = new int[parts.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = ((Integer) parts.elementAt(i)).intValue();
        }
        return numbers;
    }
}
