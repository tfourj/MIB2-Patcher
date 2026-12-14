package mib2patcher.menu;

import de.audi.atip.hmi.modelaccess.ChoiceModelGUI;

/**
 * The model of a ChoiceRow: the index of the selected option. New class, not
 * part of lsd.jxe.
 *
 * The stock models live in a model bank. This one is only known to its row,
 * which asks it for the value when it refreshes.
 */
final class ChoiceModel implements ChoiceModelGUI {

    // de.audi.atip.hmi.event.ModelUpdateEvent.CHOICE_MODEL, HMIModelApp.STATUS_OK
    static final int CHOICE_MODEL = 2;
    private static final int STATUS_OK = 1;

    private final ChoiceListener listener;
    private int value;
    private boolean changed = false;

    ChoiceModel(ChoiceListener listener) {
        this.listener = listener;
        this.value = listener.current();
    }

    public int getValue() {
        return this.value;
    }

    /** The row's list was closed on the option at index. Runs on the HMI thread. */
    public void itemSelected(int index, int terminalId) {
        if (index != this.value) {
            this.value = index;
            this.changed = true;
            this.listener.selected(index);
        }
    }

    /** Reads the value again; true if it changed. */
    boolean reload() {
        int current = this.listener.current();
        if (current == this.value) {
            return false;
        }
        this.value = current;
        return true;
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
        return "mib2patcherChoice";
    }

    public int getStatus() {
        return STATUS_OK;
    }

    public int getHints() {
        return 0;
    }

    public String dumpContent() {
        return "value " + this.value;
    }

    public int getTerminalID() {
        return 0;
    }
}
