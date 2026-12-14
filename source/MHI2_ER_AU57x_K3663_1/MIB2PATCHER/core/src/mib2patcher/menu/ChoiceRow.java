package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.ModelUpdateEvent;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.tghu.hmi.view.ComboBoxWidget;
import mib2patcher.Log;

/**
 * A stock settings combo row: shows the selected option, opens a list of the
 * options on the knob press, scrolls with the knob and closes on the next
 * press. New class, not part of lsd.jxe.
 *
 * Its model is a ChoiceModel instead of a model from a model bank. The row is
 * told about a new value right after the press that picked it, and when its
 * screen opens.
 */
public final class ChoiceRow extends ComboBoxWidget {

    // de.audi.atip.hmi.event.ModelUpdateEvent.MODELUPDATED and VALUE_UPDATED
    private static final int MODEL_UPDATED = 10301;
    private static final int VALUE_UPDATED = 1;
    // ComboBoxWidget setup of the stock time source row (SettingsScreenBag)
    private static final int FONTS = 4;
    private static final int COLORS = 8;
    /** Most values a ChoiceRow list holds: stock lists have at most 6, and 11 turned the screen black. */
    static final int MAX_ENTRIES = 6;

    private static final int[] BITMAPS = {8132, 8133, 8134, 8206, 8207, 8208, 8209, 8210, 8211, 8212};

    private final ChoiceModel choice;

    public ChoiceRow(String label, String[] options, ChoiceListener listener, int terminal) {
        super();
        this.choice = new ChoiceModel(listener);
        super.setModel(this.choice);
        setWidgetName("mib2patcherChoice" + label);
        setLabelId(Texts.id(Texts.add(label)));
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
        super.keyPressed(e);
        if (this.choice.takeChanged()) {
            update();
        }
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
}
