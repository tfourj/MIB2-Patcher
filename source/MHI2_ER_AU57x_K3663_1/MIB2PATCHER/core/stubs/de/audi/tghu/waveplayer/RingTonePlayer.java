package de.audi.tghu.waveplayer;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface RingTonePlayer {
    void playTone(int mode, int toneId);

    void abort();

    void setListener(WavePlayerListener listener);
}
