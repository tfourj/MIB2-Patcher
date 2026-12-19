package mib2patcher.menu;

import de.audi.atip.hmi.modelaccess.ChoiceModelGUI;

/**
 * The model of a checkbox row: 1 while ticked() is true and 0 otherwise. With
 * no mapping, the stock checkbox ticks its box for any value above 0. New
 * class, not part of lsd.jxe.
 */
final class TickModel implements ChoiceModelGUI {

    /** Whether the row is ticked. */
    interface Ticked {
        boolean ticked();
    }

    // HMIModelApp.STATUS_OK
    private static final int STATUS_OK = 1;

    private final Ticked ticked;

    TickModel(Ticked ticked) {
        this.ticked = ticked;
    }

    public int getValue() {
        return this.ticked.ticked() ? 1 : 0;
    }

    public void itemSelected(int index, int terminalId) {
    }

    public boolean getPressed() {
        return false;
    }

    public void keyPressed(int keyCode, int terminalId) {
    }

    public void keyReleased(int keyCode, int terminalId) {
    }

    public void keyTyped(int keyCode, int terminalId) {
    }

    public int getModelType() {
        return ChoiceModel.CHOICE_MODEL;
    }

    public void addReference() {
    }

    public void removeReference() {
    }

    public int getChangeState() {
        return 0;
    }

    public int getID() {
        return 0;
    }

    public String getName() {
        return "mib2patcherCheck";
    }

    public int getStatus() {
        return STATUS_OK;
    }

    public int getHints() {
        return 0;
    }

    public String dumpContent() {
        return "value " + getValue();
    }

    public int getTerminalID() {
        return 0;
    }
}
