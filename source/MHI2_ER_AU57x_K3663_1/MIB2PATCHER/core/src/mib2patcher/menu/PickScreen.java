package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Option;

/**
 * The values of a long option, one row each. New class, not part of lsd.jxe.
 *
 * The ComboBox list of a ChoiceRow holds at most ChoiceRow.MAX_ENTRIES
 * values: stock lists never have more, and one with 11 turned the screen
 * black. Longer options open this screen instead. The current value is
 * marked; pressing a row picks it and goes back.
 */
final class PickScreen extends MenuScreen {

    private static final String MARK = "> ";

    private final Module module;
    private final Option option;
    private Row[] rows;

    PickScreen(Module module, Option option, MenuScreen parent) {
        super(option.getLabel(), parent);
        this.module = module;
        this.option = option;
    }

    protected void createRows(int terminal) {
        String[] labels = this.option.getLabels();
        this.rows = new Row[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            this.rows[i] = new Row(labels[i], new RowAction() {
                public void pressed(int terminal) {
                    option.setIndex(module, index);
                    module.optionChanged();
                    Menu.back(terminal);
                }
            });
            add(this.rows[i]);
        }
        update();
    }

    protected void update() {
        if (this.rows == null) {
            return;
        }
        String[] labels = this.option.getLabels();
        int current = this.option.getIndex(this.module);
        for (int i = 0; i < this.rows.length; i++) {
            this.rows[i].setText(i == current ? MARK + labels[i] : labels[i]);
        }
    }

    /** Row text of the option on the module screen: label and current value. */
    String summary() {
        return this.option.getLabel() + ": " + this.option.getLabels()[this.option.getIndex(this.module)];
    }
}
