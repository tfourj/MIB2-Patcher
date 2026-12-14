package de.audi.atip.hmi.modelaccess;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface HMIModelGUI extends HMIModelBase {
    int getModelType();

    void addReference();

    void removeReference();

    int getChangeState();
}
