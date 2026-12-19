package mib2patcher.menu;

import java.util.Hashtable;

/**
 * The texts of the menu. New class, not part of lsd.jxe.
 *
 * Every row text gets a key from 1 to 9999. Its text ID is the menu bundle's
 * ID * 10000 + key: HMIRegistry asks the menu bundle for those, and the row
 * label cells ask the screen factory, which asks here too.
 */
public final class Texts {

    private static final int LAST_KEY = 9999;

    private static final Hashtable texts = new Hashtable();
    private static int nextKey = 1;

    private Texts() {
    }

    /** A new key with this text. */
    public static synchronized int add(String text) {
        if (nextKey > LAST_KEY) {
            throw new IllegalStateException("out of text keys");
        }
        int key = nextKey++;
        texts.put(new Integer(key), text);
        return key;
    }

    public static synchronized void set(int key, String text) {
        texts.put(new Integer(key), text);
    }

    public static synchronized String get(int key) {
        return (String) texts.get(new Integer(key));
    }

    /** The text ID of a key, 0 before the menu bundle is registered. */
    public static int id(int key) {
        int bundleId = Menu.bundleId();
        return bundleId < 0 ? 0 : bundleId * 10000 + key;
    }

    /** The text of a text ID of the menu bundle, or null for any other ID. */
    public static String forId(int textId) {
        int bundleId = Menu.bundleId();
        if (bundleId < 0 || textId / 10000 != bundleId) {
            return null;
        }
        return get(textId - bundleId * 10000);
    }
}
