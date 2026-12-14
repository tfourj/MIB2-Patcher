package de.audi.atip.power;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface PowerEventListener {
    void notifyPowerListenerOnEnterState(int state, int terminalId);

    void notifyPowerListenerOnExitState(int state, int terminalId);

    void notifyPowerTriggerAction(int action, int terminalId);

    void updateClampState(boolean clampS, boolean clamp15, boolean clampX, boolean clamp50);

    void notifyOnSpecialPowerEvent(int event, int terminalId);
}
