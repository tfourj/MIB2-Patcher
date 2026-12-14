package de.audi.atip.interapp.def;

import de.audi.atip.log.LogChannel;
import de.audi.tghu.waveplayer.RingTonePlayer;
import de.audi.tghu.waveplayer.WavePlayerListener;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class NullRingTonePlayer implements RingTonePlayer {
    public NullRingTonePlayer(LogChannel log) {
    }

    public void playTone(int mode, int toneId) {
    }

    public void abort() {
    }

    public void setListener(WavePlayerListener listener) {
    }
}
