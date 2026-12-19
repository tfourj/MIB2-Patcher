package de.audi.atip.start;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface IStartupManager {
    void requestStartBundle(String bundleName);

    void logStartupEvent(String event);
}
