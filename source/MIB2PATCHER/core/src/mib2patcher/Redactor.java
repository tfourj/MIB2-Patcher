package mib2patcher;

/**
 * Takes the VIN, SIM numbers and Bluetooth addresses out of a log line, so
 * saved logs can be shared. New class, not part of lsd.jxe.
 *
 * It knows them by their form, as the system log has no fixed format:
 * - VIN: 17 letters and digits without I, O and Q, or an Audi VIN inside a
 *   longer word,
 * - SIM: 15 digits (IMSI, IMEI) or 18 to 20 digits from 89 (ICCID), and any
 *   10 or more digits on a line that names one of them,
 * - address: six hex pairs with : - or _ between them, or 12 hex digits,
 * - IPv6: link-local (fe80:) or with ff:fe in it, which can hold the
 *   hardware address, also as a reverse DNS name (one hex digit per dot).
 *
 * When in doubt it redacts. A value split over lines or logged as a byte dump
 * with spaces is not found. No java.util.regex: the class is newer than the
 * Java level the core is built for.
 */
public final class Redactor {

    static final String VIN = "[VIN]";
    static final String SIM = "[SIM]";
    static final String ADDRESS = "[ADDRESS]";

    private static final int VIN_LENGTH = 17;
    private static final int VIN_SERIAL_LENGTH = 4;
    private static final String[] AUDI_VINS = {"WAU", "WUA", "WA1", "TRU"};
    private static final String[] SIM_NAMES = {"imsi", "iccid", "imei", "msisdn"};
    private static final String[] ADDRESS_NAMES = {"addr", "bluetooth", "mac", "bt"};
    private static final int PAIRS = 6;
    private static final int SIM_NAMED_DIGITS = 10;
    // Hex digits with dots between them, in the name of a reverse DNS lookup
    private static final int REVERSE_DIGITS = 12;

    private Redactor() {
    }

    /** The line without them. */
    public static String redact(String line) {
        String lower = line.toLowerCase();
        boolean simNamed = containsAny(lower, SIM_NAMES);
        boolean addressNamed = containsAny(lower, ADDRESS_NAMES);
        StringBuffer out = new StringBuffer(line.length());
        int i = 0;
        while (i < line.length()) {
            int end = Math.max(addressEnd(line, i, addressNamed), ipv6End(line, i));
            if (end > i) {
                out.append(ADDRESS);
                i = end;
            } else if (!isWord(line.charAt(i)) || !startsWord(line, i)) {
                out.append(line.charAt(i++));
            } else {
                end = i;
                // An address can start inside a word, e.g. addrAA:BB:CC:DD:EE:FF
                while (end < line.length() && isWord(line.charAt(end))
                        && (end == i || addressEnd(line, end, addressNamed) < 0)) {
                    end++;
                }
                out.append(word(line.substring(i, end), simNamed, addressNamed));
                i = end;
            }
        }
        return out.toString();
    }

    private static String word(String word, boolean simNamed, boolean addressNamed) {
        int digits = count(word, true);
        int length = word.length();
        if (digits == length && (length == 15 || length >= 18 && length <= 20 && word.startsWith("89"))) {
            return SIM;
        }
        if (simNamed && digits >= SIM_NAMED_DIGITS) {
            return SIM;
        }
        if (length == VIN_LENGTH && isVin(word, 0) && digits > 0 && digits < length) {
            return VIN;
        }
        String hex = word.startsWith("0x") || word.startsWith("0X") ? word.substring(2) : word;
        if (hex.length() == PAIRS * 2 && count(hex, false) == hex.length()
                && (addressNamed || count(hex, true) < hex.length())) {
            return ADDRESS;
        }
        return withoutAudiVins(word);
    }

    // An Audi VIN inside a longer word: a known start, 17 VIN characters, digits at the end
    private static String withoutAudiVins(String word) {
        String upper = word.toUpperCase();
        for (int i = 0; i + VIN_LENGTH <= word.length(); i++) {
            for (int j = 0; j < AUDI_VINS.length; j++) {
                String serial = word.substring(i + VIN_LENGTH - VIN_SERIAL_LENGTH, i + VIN_LENGTH);
                if (upper.startsWith(AUDI_VINS[j], i) && isVin(word, i) && count(serial, true) == serial.length()) {
                    return word.substring(0, i) + VIN + withoutAudiVins(word.substring(i + VIN_LENGTH));
                }
            }
        }
        return word;
    }

    private static boolean isVin(String text, int start) {
        for (int i = start; i < start + VIN_LENGTH; i++) {
            if ("IOQioq".indexOf(text.charAt(i)) >= 0) {
                return false;
            }
        }
        return true;
    }

    // The end of the address that starts at start, or -1. With - or _ it can also be a date and time, so it has to
    // start a word and have a letter, unless the line names an address
    private static int addressEnd(String line, int start, boolean addressNamed) {
        int first = start + 2;
        if (first >= line.length() || ":-_".indexOf(line.charAt(first)) < 0) {
            return -1;
        }
        char separator = line.charAt(first);
        int end = start;
        for (int pair = 0; pair < PAIRS; pair++) {
            if (pair > 0) {
                if (end >= line.length() || line.charAt(end) != separator) {
                    return -1;
                }
                end++;
            }
            if (end + 2 > line.length() || !isHex(line.charAt(end)) || !isHex(line.charAt(end + 1))) {
                return -1;
            }
            end += 2;
        }
        if (separator != ':') {
            boolean ends = end == line.length() || !isWord(line.charAt(end));
            String text = line.substring(start, end);
            boolean letter = count(text, true) < PAIRS * 2;
            if (!startsWord(line, start) || !ends || !letter && !addressNamed) {
                return -1;
            }
        }
        return end;
    }

    // The end of the IPv6 address with a hardware address in it that starts at start, or -1
    private static int ipv6End(String line, int start) {
        if (!startsWord(line, start)) {
            return -1;
        }
        int end = start;
        while (end + 1 < line.length() && isHex(line.charAt(end)) && line.charAt(end + 1) == '.') {
            end += 2;
        }
        if (end - start >= REVERSE_DIGITS * 2) {
            return end - 1;
        }
        end = start;
        while (end < line.length() && (isHex(line.charAt(end)) || line.charAt(end) == ':')) {
            end++;
        }
        if (end < line.length() && isWord(line.charAt(end))) {
            return -1;
        }
        String text = line.substring(start, end).toLowerCase();
        return text.startsWith("fe80:") || text.indexOf("ff:fe") > 0 && text.indexOf(':') < text.indexOf("ff:fe")
                ? end : -1;
    }

    // How many characters are digits, or hex digits
    private static int count(String text, boolean decimal) {
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (decimal ? c >= '0' && c <= '9' : isHex(c)) {
                n++;
            }
        }
        return n;
    }

    private static boolean containsAny(String text, String[] names) {
        for (int i = 0; i < names.length; i++) {
            if (text.indexOf(names[i]) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean startsWord(String line, int i) {
        return i == 0 || !isWord(line.charAt(i - 1));
    }

    private static boolean isWord(char c) {
        return c >= '0' && c <= '9' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z';
    }

    private static boolean isHex(char c) {
        return c >= '0' && c <= '9' || c >= 'A' && c <= 'F' || c >= 'a' && c <= 'f';
    }
}
