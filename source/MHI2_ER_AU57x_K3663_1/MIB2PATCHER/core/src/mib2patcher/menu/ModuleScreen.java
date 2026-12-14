package mib2patcher.menu;

import mib2patcher.Module;
import mib2patcher.Option;

/**
 * A module's switch and options. New class, not part of lsd.jxe.
 *
 * The last row says when a change works, if not at once.
 */
final class ModuleScreen extends MenuScreen {

    private static final String[] OFF_ON = {"Off", "On"};

    private final Module module;

    ModuleScreen(Module module, MenuScreen parent) {
        super(module.getName(), parent);
        this.module = module;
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
        String section = null;
        for (int i = 0; i < options.length; i++) {
            final Option option = options[i];
            // A heading row where the section changes
            if (option.getSection() != null && !option.getSection().equals(section)) {
                section = option.getSection();
                add(new Row(section, null));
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
        if (this.module.getApply() == Module.APPLY_CARPLAY) {
            add(new Row("Changes work after CarPlay reconnects", null));
        } else if (this.module.getApply() == Module.APPLY_REBOOT) {
            add(new Row("Changes work after an MMI reboot", null));
        }
    }
}
