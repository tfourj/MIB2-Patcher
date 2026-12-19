package mib2patcher.diag;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.tghu.hmi.view.ComboBoxWidget;

/**
 * A stock settings combo row: shows the selected option, opens a list of the
 * options on the knob press, scrolls with the knob and closes on the next
 * press. New class, not part of lsd.jxe.
 *
 * Its model is a MenuDiagChoice instead of a model from a model bank, and the
 * combo is told about a new value right after the press that selected it.
 */
final class MenuDiagCombo extends ComboBoxWidget {

    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;

    private final MenuDiagChoice choice;

    MenuDiagCombo(MenuDiagChoice choice) {
        super();
        this.choice = choice;
        super.setModel(choice);
    }

    /** Keeps the MenuDiagChoice: the screen would set the bank model of model ID 0. */
    public void setModel(HMIModelGUI model) {
        super.setModel(this.choice);
    }

    public void keyPressed(KeyEvent e) {
        super.keyPressed(e);
        try {
            if (this.choice.takeChanged()) {
                ModelUpdateEvent update = new ModelUpdateEvent(null, MODEL_UPDATED);
                update.setModelType(MenuDiagChoice.CHOICE_MODEL);
                update.setUpdateType(VALUE_UPDATED);
                processModelUpdateEvent(update);
            }
        } catch (Throwable t) {
            MenuDiag.log("combo refresh failed", t);
        }
    }
}
