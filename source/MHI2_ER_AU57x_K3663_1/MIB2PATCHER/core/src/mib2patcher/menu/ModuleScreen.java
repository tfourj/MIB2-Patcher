package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Option;

/**
 * A module's switch and options. New class, not part of lsd.jxe.
 *
 * The last row says when a change works, if not at once. An option with more
 * values than a ChoiceRow list holds gets a row that opens a PickScreen.
 */
final class ModuleScreen extends MenuScreen {

    private static final String[] OFF_ON = {"Off", "On"};

    private final Module module;
    // PickScreen of each option, or null where a ChoiceRow is enough. Built once: screens are registered for good
    private final PickScreen[] pickScreens;
    private Row[] pickRows;

    ModuleScreen(Module module, MenuScreen parent) {
        super(module.getName(), parent);
        this.module = module;
        Option[] options = module.getOptions();
        this.pickScreens = new PickScreen[options.length];
        for (int i = 0; i < options.length; i++) {
            if (options[i].getLabels().length > ChoiceRow.MAX_ENTRIES) {
                this.pickScreens[i] = new PickScreen(module, options[i], this);
            }
        }
    }

    Module getModule() {
        return this.module;
    }

    protected void createRows(int terminal) {
        add(new ChoiceRow(this.module.getName(), OFF_ON, new ChoiceListener() {
            public int current() {
                return module.isSwitchedOn() ? 1 : 0;
            }

            public void selected(int index) {
                module.setSwitchedOn(index == 1);
            }
        }, terminal));
        Option[] options = this.module.getOptions();
        this.pickRows = new Row[options.length];
        String section = null;
        for (int i = 0; i < options.length; i++) {
            final Option option = options[i];
            // A heading row where the section changes
            if (option.getSection() != null && !option.getSection().equals(section)) {
                section = option.getSection();
                add(new Row(section, null));
            }
            if (this.pickScreens[i] != null) {
                this.pickRows[i] = MainScreen.opener(this.pickScreens[i].summary(), this.pickScreens[i]);
                add(this.pickRows[i]);
                continue;
            }
            add(new ChoiceRow(option.getLabel(), option.getLabels(), new ChoiceListener() {
                public int current() {
                    return option.getIndex(module);
                }

                public void selected(int index) {
                    option.setIndex(module, index);
                    module.optionChanged();
                }
            }, terminal));
        }
        update();
        if (this.module.getApply() == Module.APPLY_CARPLAY) {
            add(new Row("Changes work after CarPlay reconnects", null));
        } else if (this.module.getApply() == Module.APPLY_REBOOT) {
            add(new Row("Changes work after an MMI reboot", null));
        }
    }

    // The picked values, after coming back from a PickScreen
    protected void update() {
        for (int i = 0; this.pickRows != null && i < this.pickRows.length; i++) {
            if (this.pickRows[i] != null) {
                this.pickRows[i].setText(this.pickScreens[i].summary());
            }
        }
    }
}
