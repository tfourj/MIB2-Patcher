package de.audi.atip.hmi.modelaccess;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface ButtonModelGUI extends HMIModelGUI {
    boolean getPressed();

    void keyPressed(int keyCode, int terminalId);

    void keyReleased(int keyCode, int terminalId);

    void keyTyped(int keyCode, int terminalId);
}
