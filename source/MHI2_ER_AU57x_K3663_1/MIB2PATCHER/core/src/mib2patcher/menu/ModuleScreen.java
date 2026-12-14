package mib2patcher.menu;

import de.audi.tghu.hmi.view.AbstractWidget;
import mib2patcher.Module;
import mib2patcher.Option;

/**
 * A module's switch and options. New class, not part of lsd.jxe.
 *
 * An Off/On option is a checkbox row; other options open a list of their
 * values. Options are grouped under greyed out section headings. An option that
 * requires another one is greyed out while that one is off. The last row says
 * when a change works, if not at once.
 */
final class ModuleScreen extends MenuScreen {

    private final Module module;
    private AbstractWidget[] rows;

    ModuleScreen(Module module, MenuScreen parent) {
        super(module.getName(), parent);
        this.module = module;
    }

    Module getModule() {
        return this.module;
    }

    protected void createRows(int terminal) {
        add(CheckRow.onOff(this.module.getName(), new ChoiceListener() {
            public int current() {
                return module.isSwitchedOn() ? 1 : 0;
            }

            public void selected(int index) {
                module.setSwitchedOn(index == 1);
            }
        }, this));
        Option[] options = this.module.getOptions();
        this.rows = new AbstractWidget[options.length];
        String section = null;
        for (int i = 0; i < options.length; i++) {
            final Option option = options[i];
            // A heading row where the section changes
            if (option.getSection() != null && !option.getSection().equals(section)) {
                section = option.getSection();
                add(Row.heading(section));
            }
            ChoiceListener listener = new ChoiceListener() {
                public int current() {
                    return option.getIndex(module);
                }

                public void selected(int index) {
                    option.setIndex(module, index);
                    module.optionChanged();
                }
            };
            if (isOffOn(option.getLabels())) {
                this.rows[i] = CheckRow.onOff(option.getLabel(), listener, this);
            } else {
                this.rows[i] = new ChoiceRow(this, option.getLabel(), option.getLabels(), listener, terminal);
            }
            add(this.rows[i]);
        }
        update();
        if (this.module.getApply() == Module.APPLY_CARPLAY) {
            add(new Row("Changes work after CarPlay reconnects", null));
        } else if (this.module.getApply() == Module.APPLY_REBOOT) {
            add(new Row("Changes work after an MMI reboot", null));
        }
    }

    private static boolean isOffOn(String[] labels) {
        return labels.length == 2 && "Off".equals(labels[0]) && "On".equals(labels[1]);
    }

    // Greys out options whose required switch is off
    protected void update() {
        Option[] options = this.module.getOptions();
        for (int i = 0; this.rows != null && i < this.rows.length && i < options.length; i++) {
            this.rows[i].setEnabled(options[i].isAvailable(this.module));
        }
    }
}
