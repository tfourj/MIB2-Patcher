package mib2patcher;

/**
 * A MIB2-Patcher module: one feature with an on/off switch and its options.
 * New class, not part of lsd.jxe.
 *
 * The firmware classes a module replaces stay in the jar and ask isOn() at
 * the point where they change something. While it is off, they do what the
 * stock firmware does, so turning a module on or off needs no reinstall.
 */
public abstract class Module {

    /** A change works at once. */
    public static final int APPLY_NOW = 0;
    /** A change works after CarPlay reconnects. */
    public static final int APPLY_CARPLAY = 1;
    /** A change works after an MMI reboot. */
    public static final int APPLY_REBOOT = 2;

    private static final Option[] NO_OPTIONS = new Option[0];

    private final String id;
    private final String name;
    private final boolean defaultOn;
    private final int apply;

    /**
     * @param id lower case name, the prefix of its settings, e.g. "buttons"
     * @param name menu text, e.g. "Button remapper"
     * @param defaultOn whether the module is on before the menu changes it, unless it overlaps Cluster Map
     * @param apply APPLY_NOW, APPLY_CARPLAY or APPLY_REBOOT
     */
    protected Module(String id, String name, boolean defaultOn, int apply) {
        this.id = id;
        this.name = name;
        this.defaultOn = defaultOn;
        this.apply = apply;
    }

    public final String getId() {
        return this.id;
    }

    public final String getName() {
        return this.name;
    }

    public final int getApply() {
        return this.apply;
    }

    /** Short lines that say what the module does, shown greyed out on its screen. None by default. */
    public String[] getDescription() {
        return new String[0];
    }

    /** What Cluster Map does too, e.g. "sets the voice button", or null if the two don't overlap. */
    protected String clusterMapOverlap() {
        return null;
    }

    /** What the installed Cluster Map does too, or null if it isn't installed or doesn't overlap. */
    public final String getOverlap() {
        return ClusterMap.isInstalled() ? clusterMapOverlap() : null;
    }

    /** The module's options, shown under its switch. None by default. */
    public Option[] getOptions() {
        return NO_OPTIONS;
    }

    /**
     * True if the module is switched on, the kill switch is off and Run
     * MIB2-Patcher only when SD card inserted allows it.
     */
    public final boolean isOn() {
        return isSwitchedOn() && !KillSwitch.isActive() && SdCard.allowsModules();
    }

    /**
     * The menu switch, whatever the kill switch and the SD card say. A module
     * that overlaps the installed Cluster Map is off until the menu turns it on.
     */
    public final boolean isSwitchedOn() {
        return Settings.isOn(this.id + ".enabled", this.defaultOn && getOverlap() == null);
    }

    public final void setSwitchedOn(boolean on) {
        Settings.setOn(this.id + ".enabled", on);
        changed();
    }

    /** Called by the menu after an option changed. */
    public final void optionChanged() {
        changed();
    }

    /** Called after the switch, an option, the kill switch or the SD card changed. */
    protected void changed() {
    }
}
