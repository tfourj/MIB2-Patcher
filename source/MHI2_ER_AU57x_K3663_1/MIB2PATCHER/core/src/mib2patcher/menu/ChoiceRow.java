package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.ComboBoxWidget;
import de.audi.tghu.hmi.view.ICell;
import de.audi.tghu.hmi.view.ScreenWidget;
import mib2patcher.Log;

/**
 * A stock settings combo row: the label, and the selected value in a box. New
 * class, not part of lsd.jxe.
 *
 * The knob press opens a PickScreen with every value instead of the combo
 * box's own list: that list holds at most 6 values (stock lists never have
 * more, and one with 11 turned the screen black), and one way to pick keeps
 * every option the same.
 *
 * Its model is a ChoiceModel instead of a model from a model bank. The row
 * shows the stored value again whenever its screen opens.
 */
public final class ChoiceRow extends ComboBoxWidget implements Marquee.Host {

    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;
    // ComboBoxWidget setup of the stock time source row (SettingsScreenBag)
    private static final int FONTS = 4;
    private static final int COLORS = 8;
    private static final int[] BITMAPS = {8132, 8133, 8134, 8206, 8207, 8208, 8209, 8210, 8211, 8212};

    // The MMI knob press, as in SubmenuWidget.keyPressed
    private static final int KEY_KNOB = 17;

    private final ChoiceModel choice;
    private final MenuScreen owner;
    private final String label;
    private final String[] options;
    private final ChoiceListener listener;
    private final int labelKey;

    /** A row of owner, the screen it is on, that picks one of options. */
    public ChoiceRow(MenuScreen owner, String label, String[] options, ChoiceListener listener, int terminal) {
        super();
        this.owner = owner;
        this.label = label;
        this.options = options;
        this.listener = listener;
        this.choice = new ChoiceModel(listener);
        super.setModel(this.choice);
        setWidgetName("mib2patcherChoice" + label);
        this.labelKey = Texts.add(label);
        setLabelId(Texts.id(this.labelKey));
        int[] content = new int[options.length];
        for (int i = 0; i < options.length; i++) {
            content[i] = Texts.id(Texts.add(options[i]));
        }
        setContent(content);
        setFonts(Menu.settingsFactory().fonts(FONTS, terminal));
        setColors(Menu.settingsFactory().colors(COLORS));
        setBitmaps(BITMAPS);
    }

    /** Keeps the ChoiceModel: the screen would set the bank model of model ID 0. */
    public void setModel(HMIModelGUI model) {
        super.setModel(this.choice);
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            if (isEnabled()) {
                int terminalId = this.terminal == null ? 0 : this.terminal.getTerminalID();
                Menu.open(this.owner.picker(this.label, this.options, this.listener), terminalId);
            }
            return;
        }
        super.keyPressed(e);
    }

    // The combo box opens its own list on the knob release too
    public void keyReleased(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            return;
        }
        super.keyReleased(e);
    }

    /** Shows the stored value again, e.g. after another row changed it. */
    public void refresh() {
        if (this.choice.reload()) {
            update();
        }
    }

    private void update() {
        try {
            ModelUpdateEvent event = new ModelUpdateEvent(null, MODEL_UPDATED);
            event.setModelType(ChoiceModel.CHOICE_MODEL);
            event.setUpdateType(VALUE_UPDATED);
            processModelUpdateEvent(event);
        } catch (Throwable t) {
            Log.log("choice refresh failed", t);
        }
    }

    /** Scrolls the label while the row is focused, if it doesn't fit. */
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        Marquee.focusChanged(this, this.labelKey, focused);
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
}
