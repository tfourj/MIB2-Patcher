package de.audi.atip.hmi;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface KbdService {
    void setHKIlluminationExclusive(int terminalId, int hardkey, boolean on);

    boolean setRecognizerMode(int mode, KbdGenericSettings settings);
}
