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
 * line the patcher reads. A pre-release adds a suffix, like 2.0.0-beta1.
 * The build is the commit the jar was built from, in
 * trains/<train>/MIB2PATCHER.jar.commit; with the same version, another
 * build still updates, as patcher.sh decides.
 */
public final class Versions {

    private static final String SCRIPT = "patcher.sh";
    private static final String BUILD = "MIB2PATCHER.jar.commit";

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

    /** The commit the installed jar was built from, or null. */
    public static String installedBuild() {
        return readBuild(installedScript());
    }

    /**
     * The commit the jar next to a patcher.sh was built from, for the
     * installed train, or null.
     */
    public static String readBuild(String script) {
        if (script == null) {
            return null;
        }
        String train = firstLine(Patcher.UNIT_DIR + "/train");
        String dir = script.substring(0, script.length() - SCRIPT.length());
        return train == null ? null : firstLine(dir + "trains/" + train + "/" + BUILD);
    }

    /** True if the card has another build of the same version, so update installs it. */
    public static boolean isOtherBuild(String card, String cardBuild, String installed, String installedBuild) {
        return card != null && installed != null && !isNewer(card, installed) && !isNewer(installed, card)
                && cardBuild != null && !cardBuild.equals(installedBuild);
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

    // The first line of a file, trimmed, or null if it has none
    private static String firstLine(String path) {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(path), "ISO-8859-1"));
            try {
                String line = in.readLine();
                return line == null || line.trim().length() == 0 ? null : line.trim();
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * True if version a is newer than b. The dotted numbers decide first (1.10.0 > 1.9.2). With the same numbers,
     * a release is newer than its pre-releases, rc > beta > alpha, then the suffix number (beta2 > beta1).
     * patcher.sh compares the same way.
     */
    public static boolean isNewer(String a, String b) {
        if (a == null) {
            return false;
        }
        if (b == null) {
            return true;
        }
        int[] x = parse(base(a));
        int[] y = parse(base(b));
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0;
            int q = i < y.length ? y[i] : 0;
            if (p != q) {
                return p > q;
            }
        }
        String sa = suffix(a);
        String sb = suffix(b);
        if (sa.length() == 0 || sb.length() == 0) {
            return sa.length() == 0 && sb.length() > 0;
        }
        if (rank(sa) != rank(sb)) {
            return rank(sa) > rank(sb);
        }
        return number(sa) > number(sb);
    }

    /** The numbers of a version, 2.0.0 of 2.0.0-beta1. */
    private static String base(String version) {
        int dash = version.indexOf('-');
        return dash < 0 ? version : version.substring(0, dash);
    }

    /** The pre-release suffix of a version, beta1 of 2.0.0-beta1, empty for a release. */
    private static String suffix(String version) {
        int dash = version.indexOf('-');
        return dash < 0 ? "" : version.substring(dash + 1);
    }

    /** The order of a pre-release suffix: alpha 1, beta 2, rc 3, anything else 0. */
    private static int rank(String suffix) {
        if (suffix.startsWith("alpha")) {
            return 1;
        }
        if (suffix.startsWith("beta")) {
            return 2;
        }
        return suffix.startsWith("rc") ? 3 : 0;
    }

    /** The number at the end of a pre-release suffix, 1 of beta1, 0 if it has none. */
    private static int number(String suffix) {
        int start = suffix.length();
        while (start > 0 && Character.isDigit(suffix.charAt(start - 1))) {
            start--;
        }
        int value = 0;
        for (int i = start; i < suffix.length(); i++) {
            value = value * 10 + (suffix.charAt(i) - '0');
        }
        return value;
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
