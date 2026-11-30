package de.audi.tghu.audio.earlyapp;

import de.audi.atip.power.PowerEventListener;

/**
 * Replacement for de.audi.tghu.audio.earlyapp.WelcomeSound$AudioPowerEventListener
 * from lsd.jxe (MHI2_ER_AU57x_K3663_1, MU1425).
 *
 * Rebuilt 1:1 from the original bytecode, plus one call: every clamp update
 * also goes to ReadySound, which retries the readiness sound until it plays.
 *
 * Written as a top-level class with the inner class's binary name, because
 * WelcomeSound itself stays the firmware's class. Loaded ahead of lsd.jxe with
 * -Xbootclasspath/p:, so fields and method signatures must stay identical.
 * WelcomeSound only registers this listener when the vehicle readiness sound
 * is turned on in the adaptation.
 */
public class WelcomeSound$AudioPowerEventListener implements PowerEventListener {

    private final WelcomeSound this$0;

    public WelcomeSound$AudioPowerEventListener(WelcomeSound outer) {
        this$0 = outer;
    }

    public void notifyPowerListenerOnEnterState(int state, int terminalId) {
    }

    public void notifyPowerListenerOnExitState(int state, int terminalId) {
    }

    public void notifyPowerTriggerAction(int action, int terminalId) {
    }

    public void updateClampState(boolean clampS, boolean clamp15, boolean clampX, boolean clamp50) {
        this$0.updateClamp15(clamp15);
        ReadySound.clampChanged(this$0, clamp15);
    }

    public void notifyOnSpecialPowerEvent(int event, int terminalId) {
    }
}
