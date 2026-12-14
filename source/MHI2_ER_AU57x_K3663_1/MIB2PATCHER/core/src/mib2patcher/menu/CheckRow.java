package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.ChoiceModelGUI;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.tghu.hmi.view.CheckBoxWidget;
import mib2patcher.Log;

/**
 * A stock checkbox row, ticked while ticked() is true: one value of an option
 * in a PickScreen, or an Off/On option of its own (onOff). New class, not
 * part of lsd.jxe.
 *
 * Its model gives 1 while its value is selected and 0 otherwise: with no
 * mapping, CheckBoxWidget ticks the box for any value above 0. The knob runs
 * the action instead of telling the model, on its release: the MMI reboot combo
 * (MENU, knob and the top right button held) presses the knob but never lets
 * go, so it doesn't switch the row that has the focus.
 */
final class CheckRow extends CheckBoxWidget {

    // The MMI knob press, as in CheckBoxWidget.keyPressed
    private static final int KEY_KNOB = 17;
    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;

    private final Model model;
    private final RowAction action;
    // A knob press on this row that its release completes
    private boolean pressed = false;

    /** A row with this text, ticked while ticked() is true, that runs action. */
    CheckRow(String text, Ticked ticked, RowAction action) {
        super();
        this.model = new Model(ticked);
        this.action = action;
        super.setModel(this.model);
        int textKey = Texts.add(text);
        setWidgetName("mib2patcherCheck" + textKey);
        setLabelId(Texts.id(textKey));
    }

    /**
     * An Off/On row of owner: ticked while listener's value is 1, the knob
     * press switches it. Its label has the whole row, unlike a ChoiceRow's.
     */
    static CheckRow onOff(String text, final ChoiceListener listener, final MenuScreen owner) {
        return new CheckRow(text, new Ticked() {
            public boolean ticked() {
                return listener.current() == 1;
            }
        }, new RowAction() {
            public void pressed(int terminal) {
                listener.selected(listener.current() == 1 ? 0 : 1);
                // The owner's other rows may depend on this one
                owner.shown();
            }
        });
    }

    /** Whether a CheckRow is ticked. */
    interface Ticked {
        boolean ticked();
    }

    /** Keeps the row's model: the screen would set the bank model of model ID 0. */
    public void setModel(HMIModelGUI model) {
        super.setModel(this.model);
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            this.pressed = isEnabled();
            return;
        }
        super.keyPressed(e);
    }

    public void keyReleased(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            // true: the screen repaints after the release, so the box shows its new state at once
            e.consume(true);
            if (!this.pressed || !isEnabled()) {
                return;
            }
            this.pressed = false;
            try {
                this.action.pressed(this.terminal == null ? 0 : this.terminal.getTerminalID());
            } catch (Throwable t) {
                Log.log("check row failed", t);
            }
            return;
        }
        super.keyReleased(e);
    }

    /** Ticks or clears the box to match the value now. */
    void refresh() {
        try {
            ModelUpdateEvent event = new ModelUpdateEvent(null, MODEL_UPDATED);
            event.setModelType(ChoiceModel.CHOICE_MODEL);
            event.setUpdateType(VALUE_UPDATED);
            processModelUpdateEvent(event);
        } catch (Throwable t) {
            Log.log("check row refresh failed", t);
        }
    }

    private static final class Model implements ChoiceModelGUI {

        // HMIModelApp.STATUS_OK
        private static final int STATUS_OK = 1;

        private final Ticked ticked;

        Model(Ticked ticked) {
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
}
