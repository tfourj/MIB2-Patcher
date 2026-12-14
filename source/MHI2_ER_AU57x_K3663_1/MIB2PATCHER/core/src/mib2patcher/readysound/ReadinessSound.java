package mib2patcher.readysound;

import mib2patcher.Log;
import mib2patcher.Module;
import mib2patcher.Option;

/**
 * Readiness Sound: plays the vehicle readiness sound (the heartbeat) also
 * when the MMI starts with the ignition already on, and can turn the sound
 * on without the adaptation. New class, not part of lsd.jxe. Replaces the v1
 * READYSOUND patch.
 *
 * The retry is done by the replaced WelcomeSound listeners and ReadySound in
 * de.audi.tghu.audio.earlyapp. They only run when the sound is on: the audio
 * management asks AudioEnv.isWelcomeSoundEnabled() once at MMI start (the
 * Vehicle Readiness Sound adaptation, SysConst 121), and the replaced
 * AudioEnv asks soundEnabled() here. So changes work after an MMI reboot.
 */
public final class ReadinessSound extends Module {

    private static final int UNKNOWN = -1;
    private static final int OFF = 0;
    private static final int ON = 1;

    private static final ReadinessSound INSTANCE = new ReadinessSound();

    // What the adaptation said at MMI start
    private static volatile int adaptation = UNKNOWN;

    private final Option adaptationRow;
    private final Option sound;
    private final Option[] options;

    private ReadinessSound() {
        super("readysound", "Readiness Sound", false, APPLY_REBOOT);
        // Shows the Vehicle Readiness Sound adaptation, ticked while it is on. Always greyed out
        this.adaptationRow = new Option("adaptation", "Adaptation", new String[] {"off", "on"},
                new String[] {"Off", "On"}, OFF).lockedBy(new Option.Lock() {
                    public int lockedIndex() {
                        return adaptation == ON ? ON : OFF;
                    }
                });
        this.sound = new Option("sound", "Turn on the sound", new String[] {"off", "on"},
                new String[] {"Off", "On"}, OFF).lockedBy(new Option.Lock() {
                    // Ticked and greyed out while the adaptation has the sound on already
                    public int lockedIndex() {
                        return adaptation == ON ? ON : UNKNOWN;
                    }
                });
        this.options = new Option[] {this.adaptationRow, this.sound};
    }

    public static ReadinessSound get() {
        return INSTANCE;
    }

    public Option[] getOptions() {
        return this.options;
    }

    public String[] getDescription() {
        return new String[] {
            "Plays the heartbeat at ignition on,",
            "also when the MMI starts with it on",
            "Turn on the sound skips the adaptation"
        };
    }

    /**
     * Whether the audio management should load the readiness sound, given what
     * the adaptation says. Never throws: on an error it follows the adaptation.
     */
    public static boolean soundEnabled(boolean adapted) {
        adaptation = adapted ? ON : OFF;
        try {
            boolean turnedOn = !adapted && INSTANCE.isOn() && INSTANCE.sound.getIndex(INSTANCE) == ON;
            Log.log("readysound: adaptation " + (adapted ? "on" : "off")
                    + (turnedOn ? ", sound turned on by the module" : ""));
            return adapted || turnedOn;
        } catch (Throwable t) {
            Log.log("readysound: sound check failed, the adaptation decides", t);
            return adapted;
        }
    }
}
