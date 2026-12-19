package de.audi.atip.timer;

import de.audi.atip.log.LogChannel;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class Timer {
    public Timer(String name, int group, LogChannel logChannel, TimerListener listener, long delay, boolean once) {
    }

    public Timer(String name, long delay, boolean singleShot, TimerListener listener) {
    }

    public synchronized void restart() {
    }

    public boolean cancel() {
        return false;
    }

    public final boolean isCanceled() {
        return false;
    }

    public final void setDelay(long delay) {
    }

    public long getDelay() {
        return 0;
    }
}
