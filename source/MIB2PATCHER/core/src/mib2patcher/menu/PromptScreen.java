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
 *
 * The HMI sizes a row's arrow when it builds the screen and never again, so
 * a row can't gain its arrow later. The prompt is two screens: this one, whose
 * confirm row always has the arrow, and a plain one without a confirm row.
 * Menu.open shows the one that fits, and ask() switches while the prompt
 * shows when the confirm row comes or goes.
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

    // Whether this screen has the confirm row; the plain screen doesn't
    private final boolean withConfirm;
    // The plain screen, null on the plain screen itself
    private final PromptScreen plain;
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
        this(parent, true);
    }

    private PromptScreen(MenuScreen parent, boolean withConfirm) {
        super("", parent);
        this.withConfirm = withConfirm;
        this.plain = withConfirm ? new PromptScreen(parent, false) : null;
    }

    /** The screen that fits the prompt: the plain one while it has no confirm row. */
    MenuScreen target() {
        return this.plain != null && this.pendingConfirm == null ? this.plain : this;
    }

    protected void createRows(int terminal) {
        for (int i = 0; i < LINES; i++) {
            this.lines[i] = new Row("", null);
            add(this.lines[i]);
        }
        if (this.withConfirm) {
            // Always with an action, so the HMI builds the row with its arrow
            this.confirm = new Row("", new RowAction() {
                public void pressed(int terminal) {
                    RowAction action = pendingAction;
                    if (action != null) {
                        action.pressed(terminal);
                    }
                }
            });
            add(this.confirm);
        }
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
        if (this.plain == null) {
            return;
        }
        this.plain.ask(title, lines, null, null, cancelText, cancelAction, busy);
        // A prompt that shows switches to the screen that fits it now
        MenuScreen showing = Menu.current();
        MenuScreen target = target();
        if ((showing == this || showing == this.plain) && showing != target) {
            Menu.open(target, Menu.terminal());
        }
    }

    /**
     * Shows a greyed line in place of the last line, e.g. the newest output of
     * a command, until the next ask(). Runs on the HMI thread.
     */
    void setStatus(String status) {
        this.pendingStatus = status;
        apply();
        if (this.plain != null) {
            this.plain.setStatus(status);
        }
    }

    private void apply() {
        if (this.cancel == null) {
            return;
        }
        for (int i = 0; i < LINES; i++) {
            boolean status = i == LINES - 1 && this.pendingStatus != null;
            String line = i < this.pendingLines.length ? this.pendingLines[i] : "";
            this.lines[i].setEnabled(!status);
            this.lines[i].setText(status ? this.pendingStatus : line);
        }
        if (this.confirm != null) {
            this.confirm.setText(this.pendingConfirm != null ? this.pendingConfirm : "");
        }
        this.cancel.setText(this.pendingCancel);
    }
}
