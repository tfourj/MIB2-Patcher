package mib2patcher.readysound;

import mib2patcher.Module;

/**
 * Readiness Sound: plays the vehicle readiness sound (the heartbeat) also
 * when the MMI starts with the ignition already on. New class, not part of
 * lsd.jxe. Replaces the v1 READYSOUND patch.
 *
 * The work is done by the replaced WelcomeSound listeners and ReadySound in
 * de.audi.tghu.audio.earlyapp. They only act when the readiness sound is
 * turned on in the adaptation, and a change works at the next ignition on.
 */
public final class ReadinessSound extends Module {

    private static final ReadinessSound INSTANCE = new ReadinessSound();

    private ReadinessSound() {
        super("readysound", "Readiness Sound", false, APPLY_NOW);
    }

    public static ReadinessSound get() {
        return INSTANCE;
    }
}
