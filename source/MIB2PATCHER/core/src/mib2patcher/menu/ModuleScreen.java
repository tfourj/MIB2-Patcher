package mib2patcher.menu;

import java.util.Hashtable;

import de.audi.tghu.hmi.view.AbstractWidget;
import mib2patcher.Module;
import mib2patcher.Option;

/**
 * A module's switch and options, or one page of its options. New class, not
 * part of lsd.jxe.
 *
 * An Off/On option is a checkbox row; other options open a list of their
 * values. On the module screen, options are grouped under greyed out section
 * headings, and the options of a page are one row that opens the page. An
 * option that requires another one is greyed out while that one is off. The
 * last row, greyed out, says when a change works, if not at once.
 *
 * Turning on a module that overlaps the installed Cluster Map asks first.
 */
final class ModuleScreen extends MenuScreen {

    private final Module module;
    // The page this screen shows, or null for the module screen
    private final String page;
    // Screens of the module's pages by name, on the module screen
    private final Hashtable pages = new Hashtable();
    // Asks before a module that overlaps Cluster Map turns on, null on a page
    private final PromptScreen prompt;
    private AbstractWidget[] rows;

    ModuleScreen(Module module, MenuScreen parent) {
        this(module, null, parent);
        Option[] options = module.getOptions();
        for (int i = 0; i < options.length; i++) {
            String name = options[i].getPage();
            if (name != null && !this.pages.containsKey(name)) {
                this.pages.put(name, new ModuleScreen(module, name, this));
            }
        }
    }

    private ModuleScreen(Module module, String page, MenuScreen parent) {
        super(page != null ? page : module.getName(), parent);
        this.module = module;
        this.page = page;
        this.prompt = page == null ? new PromptScreen(this) : null;
    }

    Module getModule() {
        return this.module;
    }

    protected void createRows(int terminal) {
        if (this.page == null) {
            add(new CheckRow(this.module.getName(), new TickModel.Ticked() {
                public boolean ticked() {
                    return module.isSwitchedOn();
                }
            }, new RowAction() {
                public void pressed(int terminal) {
                    if (!module.isSwitchedOn() && module.getOverlap() != null) {
                        askOverlap(terminal);
                    } else {
                        module.setSwitchedOn(!module.isSwitchedOn());
                        shown();
                    }
                }
            }));
        }
        Option[] options = this.module.getOptions();
        this.rows = new AbstractWidget[options.length];
        String section = null;
        Hashtable opened = new Hashtable();
        for (int i = 0; i < options.length; i++) {
            final Option option = options[i];
            String name = option.getPage();
            boolean otherPage = name == null ? this.page != null : !name.equals(this.page);
            // The module screen has one row per page, where its first option is
            if (otherPage && (this.page != null || opened.containsKey(name))) {
                continue;
            }
            // A heading row where the section changes; a page has its name as title instead
            if (this.page == null && option.getSection() != null && !option.getSection().equals(section)) {
                section = option.getSection();
                add(Row.heading(section));
            }
            if (otherPage) {
                opened.put(name, name);
                add(MainScreen.opener(name, (MenuScreen) this.pages.get(name)));
                continue;
            }
            ChoiceListener listener = new ChoiceListener() {
                public int current() {
                    int locked = option.lockedIndex();
                    return locked >= 0 ? locked : option.getIndex(module);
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
        if (this.page != null) {
            return;
        }
        String[] description = this.module.getDescription();
        for (int i = 0; description != null && i < description.length; i++) {
            add(Row.heading(description[i]));
        }
        if (this.module.getOverlap() != null) {
            add(Row.heading("Cluster Map is installed, it also"));
            add(Row.heading(this.module.getOverlap()));
        }
        if (this.module.getApply() == Module.APPLY_CARPLAY) {
            add(Row.heading("Changes work after the phone reconnects"));
        } else if (this.module.getApply() == Module.APPLY_REBOOT) {
            add(Row.heading("Changes work after an MMI reboot"));
        }
    }

    private void askOverlap(int terminal) {
        this.prompt.ask(this.module.getName(), new String[] {"Cluster Map is installed, it also",
            this.module.getOverlap(), "Both on can interfere with each other"}, "Turn on anyway",
            new RowAction() {
                public void pressed(int terminal) {
                    module.setSwitchedOn(true);
                    Menu.back(terminal);
                }
            }, "Cancel", false);
        Menu.open(this.prompt, terminal);
    }

    private static boolean isOffOn(String[] labels) {
        return labels.length == 2 && "Off".equals(labels[0]) && "On".equals(labels[1]);
    }

    // Greys out options whose required switch is off or whose value is locked
    protected void update() {
        Option[] options = this.module.getOptions();
        for (int i = 0; this.rows != null && i < this.rows.length && i < options.length; i++) {
            if (this.rows[i] != null) {
                this.rows[i].setEnabled(options[i].isAvailable(this.module));
            }
        }
    }
}
