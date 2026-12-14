package de.audi.atip.hmi.modelaccess;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface ChoiceModelGUI extends ButtonModelGUI {
    int getValue();

    void itemSelected(int index, int terminalId);
}
