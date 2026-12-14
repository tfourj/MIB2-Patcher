package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.ChoiceModelGUI;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.CheckBoxWidget;
import de.audi.tghu.hmi.view.ICell;
import de.audi.tghu.hmi.view.ScreenWidget;
import mib2patcher.Log;

/**
 * A stock checkbox row for one value of an option, ticked while it is the
 * selected value. New class, not part of lsd.jxe.
 *
 * Its model gives 1 while its value is selected and 0 otherwise: with no
 * mapping, CheckBoxWidget ticks the box for any value above 0. The knob press
 * runs the action instead of telling the model.
 */
final class CheckRow extends CheckBoxWidget implements Marquee.Host {

    // The MMI knob press, as in CheckBoxWidget.keyPressed
    private static final int KEY_KNOB = 17;
    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;

    private final Model model;
    private final RowAction action;
    private final int textKey;

    /** A row with this text, ticked while ticked() is true, that runs action. */
    CheckRow(String text, Ticked ticked, RowAction action) {
        super();
        this.model = new Model(ticked);
        this.action = action;
        super.setModel(this.model);
        this.textKey = Texts.add(text);
        setWidgetName("mib2patcherCheck" + this.textKey);
        setLabelId(Texts.id(this.textKey));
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
            try {
                this.action.pressed(this.terminal == null ? 0 : this.terminal.getTerminalID());
            } catch (Throwable t) {
                Log.log("check row failed", t);
            }
            return;
        }
        super.keyPressed(e);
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

    /** Scrolls the label while the row is focused, if it doesn't fit. */
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        Marquee.focusChanged(this, this.textKey, focused);
    }

    // Marquee.Host
    public ICell labelCell() {
        ICell[] all = this.cells;
        return all == null || all.length == 0 ? null : all[0];
    }

    // Marquee.Host
    public void repaint() {
        setCompositeDirty(0);
        Screen screen = this.initContext == null ? null : this.initContext.getScreen();
        if (screen instanceof ScreenWidget) {
            ((ScreenWidget) screen).doCheckedRepaint();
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
