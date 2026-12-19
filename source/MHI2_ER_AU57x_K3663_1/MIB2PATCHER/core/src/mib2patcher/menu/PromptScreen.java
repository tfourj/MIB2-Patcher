package mib2patcher.menu;

import de.audi.tghu.hmi.view.DecoratorWidgetAnimated;
import de.audi.tghu.hmi.view.ScreenWidget;

/**
 * A question with up to three lines of text, a confirm row and a cancel row.
 * New class, not part of lsd.jxe. The cancel row goes back unless it is given
 * an action of its own.
 *
 * One screen serves every prompt: ask() sets its title, lines and rows before
 * it opens, and the rows can change while it shows, e.g. to report progress.
 * While the prompt waits for something, a busy icon turns at the end of the
 * first line, and a greyed status line can stand in for the last line.
 */
final class PromptScreen extends MenuScreen {

    private static final int LINES = 3;
    // The rotating icon of the stock software update screen (SettingsScreenBag1.mainSKSetupUpdateProgress)
    private static final int BUSY_BITMAP = 8222;
    private static final int BUSY_SIZE = 38;
    private static final int BUSY_TIME = 1333;
    private static final int BUSY_STEPS = 16;
    // End of the first row of the SETUP MMI list (79, 73, 607 wide, 60 high rows)
    private static final int BUSY_X = 79 + 607 - BUSY_SIZE - 12;
    private static final int BUSY_Y = 73 + (60 - BUSY_SIZE) / 2;

    private final Row[] lines = new Row[LINES];
    private Row confirm;
    private Row cancel;
    private DecoratorWidgetAnimated busyIcon;

    // What ask() set, applied when the rows exist
    private String[] pendingLines = new String[0];
    private String pendingConfirm = null;
    private RowAction pendingAction = null;
    private String pendingCancel = "Cancel";
    private RowAction pendingCancelAction = null;
    private boolean pendingBusy = false;
    private String pendingStatus = null;

    PromptScreen(MenuScreen parent) {
        super("", parent);
    }

    protected void createRows(int terminal) {
        for (int i = 0; i < LINES; i++) {
            this.lines[i] = new Row("", null);
            add(this.lines[i]);
        }
        this.confirm = new Row("", null);
        add(this.confirm);
        this.cancel = new Row("", new RowAction() {
            public void pressed(int terminal) {
                RowAction action = pendingCancelAction;
                if (action != null) {
                    action.pressed(terminal);
                } else {
                    Menu.back(terminal);
                }
            }
        });
        add(this.cancel);
        apply();
    }

    protected void addWidgets(ScreenWidget screen) {
        DecoratorWidgetAnimated icon = new DecoratorWidgetAnimated(BUSY_X, BUSY_Y, BUSY_SIZE, BUSY_SIZE);
        icon.setWidgetName("busyIcon");
        icon.setModulateColor(-1);
        icon.setAnimationStyle(DecoratorWidgetAnimated.ANIMATION_STYLE_ROTATE);
        icon.setTime(BUSY_TIME);
        icon.setSteps(BUSY_STEPS);
        icon.setBitmaps(new int[] {BUSY_BITMAP, -1, -1, -1});
        icon.setVisible(this.pendingBusy);
        screen.add(icon);
        this.busyIcon = icon;
    }

    /**
     * Sets the prompt: title, lines, a confirm row (none if confirmText is
     * null), the text of the row that goes back, and whether the busy icon
     * turns. Runs on the HMI thread.
     */
    void ask(String title, String[] lines, String confirmText, RowAction action, String cancelText, boolean busy) {
        ask(title, lines, confirmText, action, cancelText, null, busy);
    }

    /** The same, with an action for the cancel row in place of going back. */
    void ask(String title, String[] lines, String confirmText, RowAction action, String cancelText,
            RowAction cancelAction, boolean busy) {
        setTitle(title);
        this.pendingStatus = null;
        this.pendingCancelAction = cancelAction;
        this.pendingBusy = busy;
        if (this.busyIcon != null) {
            this.busyIcon.setVisible(busy);
        }
        this.pendingLines = lines;
        this.pendingConfirm = confirmText;
        this.pendingAction = action;
        this.pendingCancel = cancelText;
        apply();
    }

    /**
     * Shows a greyed line in place of the last line, e.g. the newest output of
     * a command, until the next ask(). Runs on the HMI thread.
     */
    void setStatus(String status) {
        this.pendingStatus = status;
        apply();
    }

    private void apply() {
        if (this.confirm == null) {
            return;
        }
        for (int i = 0; i < LINES; i++) {
            boolean status = i == LINES - 1 && this.pendingStatus != null;
            String line = i < this.pendingLines.length ? this.pendingLines[i] : "";
            this.lines[i].setEnabled(!status);
            this.lines[i].setText(status ? this.pendingStatus : line);
        }
        // The action first: it can change the arrow, and setText redraws the row
        this.confirm.setAction(this.pendingConfirm != null ? this.pendingAction : null);
        this.confirm.setText(this.pendingConfirm != null ? this.pendingConfirm : "");
        this.cancel.setText(this.pendingCancel);
    }
}
