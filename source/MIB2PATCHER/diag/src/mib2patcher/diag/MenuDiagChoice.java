package mib2patcher.diag;

import de.audi.atip.hmi.modelaccess.ChoiceModelGUI;

/**
 * The model of a MenuDiagCombo: the index of the selected option. New class,
 * not part of lsd.jxe.
 *
 * The stock models live in a model bank and are updated through it. This one
 * is only known to its combo, which asks it for the value when it refreshes.
 */
final class MenuDiagChoice implements ChoiceModelGUI {

    // de.audi.atip.hmi.event.ModelUpdateEvent.CHOICE_MODEL, HMIModelApp.STATUS_OK
    static final int CHOICE_MODEL = 2;
    private static final int STATUS_OK = 1;

    private final String name;
    private int value;
    private boolean changed = false;

    MenuDiagChoice(String name, int value) {
        this.name = name;
        this.value = value;
    }

    public int getValue() {
        return this.value;
    }

    /** The combo was closed on the option at index. Runs on the HMI thread. */
    public void itemSelected(int index, int terminalId) {
        if (index != this.value) {
            this.value = index;
            this.changed = true;
        }
        MenuDiag.log("choice " + this.name + " selected " + index);
    }

    /** True once after the value changed. */
    boolean takeChanged() {
        boolean was = this.changed;
        this.changed = false;
        return was;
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
        return CHOICE_MODEL;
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
        return this.name;
    }

    public int getStatus() {
        return STATUS_OK;
    }

    public int getHints() {
        return 0;
    }

    public String dumpContent() {
        return this.name + " value " + this.value;
    }

    public int getTerminalID() {
        return 0;
    }
}
