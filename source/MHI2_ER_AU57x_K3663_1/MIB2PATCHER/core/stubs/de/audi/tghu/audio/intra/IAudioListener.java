package de.audi.tghu.audio.intra;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface IAudioListener {
    void updateConnStatus(int connection, int status, int terminalId);

    void updateAMAvailable(boolean available);

    void updateActiveConnection(int connection, int terminalId);
}
