package de.audi.atip.hmi.modelaccess;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface HMIModelBase {
    int getID();

    String getName();

    int getStatus();

    int getHints();

    String dumpContent();

    int getTerminalID();
}
