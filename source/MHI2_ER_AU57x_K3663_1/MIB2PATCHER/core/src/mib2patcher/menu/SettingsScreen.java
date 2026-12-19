package mib2patcher.menu;

import mib2patcher.SdCard;

/** Settings of the whole patcher, not of one module, and the Debug screen. New class, not part of lsd.jxe. */
final class SettingsScreen extends MenuScreen {

    private final MenuScreen debug;
    private final PromptScreen prompt;

    SettingsScreen(MenuScreen parent) {
        super("Settings", parent);
        this.debug = new DebugScreen(this);
        this.prompt = new PromptScreen(this);
    }

    protected void createRows(int terminal) {
        add(CheckRow.onOff("Show on MENU screen", new ChoiceListener() {
            public int current() {
                return Menu.softKeyShown() ? 1 : 0;
            }

            public void selected(int index) {
                Menu.setSoftKeyShown(index == 1);
            }
        }, this));
        // Turning it on asks first: without a card the next MMI start has no menu to turn it off again
        add(new CheckRow("Run MIB2-Patcher only when SD card inserted", new TickModel.Ticked() {
            public boolean ticked() {
                return SdCard.isRequired();
            }
        }, new RowAction() {
            public void pressed(int terminal) {
                if (SdCard.isRequired()) {
                    SdCard.setRequired(false);
                    shown();
                } else {
                    askSdCard(terminal);
                }
            }
        }));
        add(MainScreen.opener("Debug", this.debug));
    }

    private void askSdCard(int terminal) {
        this.prompt.ask("SD card", new String[] {"Without an SD card in SD1 or SD2,",
            "MIB2-Patcher doesn't load at the MMI", "start and this menu doesn't show"}, "Turn on",
            new RowAction() {
                public void pressed(int terminal) {
                    SdCard.setRequired(true);
                    Menu.back(terminal);
                }
            }, "Cancel", false);
        Menu.open(this.prompt, terminal);
    }
}
