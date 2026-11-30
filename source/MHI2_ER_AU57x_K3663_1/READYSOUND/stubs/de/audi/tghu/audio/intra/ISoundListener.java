package de.audi.tghu.audio.intra;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface ISoundListener {
    void updateActiveAmplifiers(int amplifiers);

    void updateActiveAmplifierCapabilities(int capabilities);

    void updateVolumeRange(int min, int max);

    void updateVolume(int connection, int terminalId, int volume);

    void updateSpecialRange(int range, int a, int b, int c);
}
