package mib2patcher;

/**
 * A setting of a module with a fixed list of values, shown in the menu as a
 * row that opens the list. New class, not part of lsd.jxe.
 *
 * The value is stored as "<module>.<key>=<value>" in the settings file.
 */
public final class Option {

    /** Says when something outside the menu fixes an option's value. */
    public interface Lock {
        /** The index the option is fixed at, or -1 while the menu decides. */
        int lockedIndex();
    }

    private final String key;
    private final String label;
    private final String[] values;
    private final String[] labels;
    private final int defaultIndex;
    private String section = null;
    private String page = null;
    private Option requires = null;
    private Lock lock = null;

    /**
     * @param key setting name within the module, e.g. "joker"
     * @param label row text, e.g. "Joker button"
     * @param values the stored values, e.g. {"stock", "next"}
     * @param labels the menu texts of the values, same order
     * @param defaultIndex the value used until the menu changes it
     */
    public Option(String key, String label, String[] values, String[] labels, int defaultIndex) {
        this.key = key;
        this.label = label;
        this.values = values;
        this.labels = labels;
        this.defaultIndex = defaultIndex;
    }

    /** Puts the option under a section heading, e.g. "Steering wheel". Returns this option. */
    public Option inSection(String section) {
        this.section = section;
        return this;
    }

    /** Greys the option out while the on/off option requires is off. Returns this option. */
    public Option requires(Option requires) {
        this.requires = requires;
        return this;
    }

    /** Shows the value lock gives, greyed out, while lock fixes one. Returns this option. */
    public Option lockedBy(Lock lock) {
        this.lock = lock;
        return this;
    }

    /** The index something outside the menu fixes, or -1. Never throws. */
    public int lockedIndex() {
        try {
            int index = this.lock == null ? -1 : this.lock.lockedIndex();
            return index >= 0 && index < this.values.length ? index : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** True unless the option it requires is off or its value is locked. */
    public boolean isAvailable(Module module) {
        return (this.requires == null || this.requires.getIndex(module) == 1) && lockedIndex() < 0;
    }

    /**
     * Puts the option on a page of its own, e.g. "Separate CarPlay settings":
     * the module screen has one row that opens the page. Returns this option.
     */
    public Option inPage(String page) {
        this.page = page;
        return this;
    }

    /** The page, or null for the module screen itself. */
    public String getPage() {
        return this.page;
    }

    /** The section heading, or null. */
    public String getSection() {
        return this.section;
    }

    public String getKey() {
        return this.key;
    }

    public String getLabel() {
        return this.label;
    }

    public String[] getLabels() {
        return this.labels;
    }

    /** Index of the stored value of module, or the default if it is unknown. */
    public int getIndex(Module module) {
        String value = Settings.get(settingKey(module), this.values[this.defaultIndex]);
        for (int i = 0; i < this.values.length; i++) {
            if (this.values[i].equals(value)) {
                return i;
            }
        }
        return this.defaultIndex;
    }

    /** The stored value of module, or the default. */
    public String getValue(Module module) {
        return this.values[getIndex(module)];
    }

    public void setIndex(Module module, int index) {
        if (index >= 0 && index < this.values.length) {
            Settings.set(settingKey(module), this.values[index]);
        }
    }

    private String settingKey(Module module) {
        return module.getId() + "." + this.key;
    }
}
