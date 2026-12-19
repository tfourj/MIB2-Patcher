package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.tghu.hmi.view.SubmenuCheckBoxWidget;
import mib2patcher.Log;
import mib2patcher.Module;

/**
 * A module in the Modules list: its name, a box ticked while it is on and the
 * stock arrow. New class, not part of lsd.jxe.
 *
 * The stock row with a box and an arrow (NaviScreenBag5.navRouteplanMain,
 * route options) switches the box on the knob; this one opens the module's
 * screen instead, on the knob's release like Row. The box shows isOn(), so
 * every box is clear while the kill switch is on.
 */
final class ModuleRow extends SubmenuCheckBoxWidget {

    // The MMI knob press, as in SubmenuCheckBoxWidget.keyPressed
    private static final int KEY_KNOB = 17;
    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;
    // Arrow, then the clear and the ticked box, as navRouteplanMain sets them
    private static final int[] BITMAPS = {8047, 8218, 8109, 8110, 8213, 8214};
    private static final int[] BITMAPS_RTL = {8047, 9030, 9031, 9032, 8213, 8214};

    private final TickModel model;
    private final MenuScreen screen;
    // A knob press on this row that its release completes
    private boolean pressed = false;

    ModuleRow(final Module module, MenuScreen screen) {
        super();
        this.model = new TickModel(new TickModel.Ticked() {
            public boolean ticked() {
                return module.isOn();
            }
        });
        this.screen = screen;
        super.setModel(this.model);
        setBitmaps(BITMAPS);
        setBitmapsRtl(BITMAPS_RTL);
        int textKey = Texts.add(module.getName());
        setWidgetName("mib2patcherModule" + textKey);
        setLabelId(Texts.id(textKey));
    }

    /** Keeps the row's model: the screen would set the bank model of model ID 0. */
    public void setModel(HMIModelGUI model) {
        super.setModel(this.model);
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            this.pressed = true;
            return;
        }
        super.keyPressed(e);
    }

    public void keyReleased(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(true);
            if (!this.pressed) {
                return;
            }
            this.pressed = false;
            try {
                Menu.open(this.screen, this.terminal == null ? 0 : this.terminal.getTerminalID());
            } catch (Throwable t) {
                Log.log("module row failed", t);
            }
            return;
        }
        super.keyReleased(e);
    }

    /** Ticks or clears the box to match the module now. */
    void refresh() {
        try {
            ModelUpdateEvent event = new ModelUpdateEvent(null, MODEL_UPDATED);
            event.setModelType(ChoiceModel.CHOICE_MODEL);
            event.setUpdateType(VALUE_UPDATED);
            processModelUpdateEvent(event);
        } catch (Throwable t) {
            Log.log("module row refresh failed", t);
        }
    }
}
