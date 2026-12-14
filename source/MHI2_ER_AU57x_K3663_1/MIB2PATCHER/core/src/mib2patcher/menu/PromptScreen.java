package mib2patcher.menu;

/**
 * A question with up to three lines of text, a confirm row and a cancel row.
 * New class, not part of lsd.jxe.
 *
 * One screen serves every prompt: ask() sets its title, lines and rows before
 * it opens, and the rows can change while it shows, e.g. to report progress.
 */
final class PromptScreen extends MenuScreen {

    private static final int LINES = 3;

    private final Row[] lines = new Row[LINES];
    private Row confirm;
    private Row cancel;

    // What ask() set, applied when the rows exist
    private String[] pendingLines = new String[0];
    private String pendingConfirm = null;
    private RowAction pendingAction = null;
    private String pendingCancel = "Cancel";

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
                Menu.back(terminal);
            }
        });
        add(this.cancel);
        apply();
    }

    /**
     * Sets the prompt: title, lines, a confirm row (none if confirmText is
     * null) and the text of the row that goes back. Runs on the HMI thread.
     */
    void ask(String title, String[] lines, String confirmText, RowAction action, String cancelText) {
        setTitle(title);
        this.pendingLines = lines;
        this.pendingConfirm = confirmText;
        this.pendingAction = action;
        this.pendingCancel = cancelText;
        apply();
    }

    private void apply() {
        if (this.confirm == null) {
            return;
        }
        for (int i = 0; i < LINES; i++) {
            this.lines[i].setText(i < this.pendingLines.length ? this.pendingLines[i] : "");
        }
        this.confirm.setText(this.pendingConfirm != null ? this.pendingConfirm : "");
        this.confirm.setAction(this.pendingConfirm != null ? this.pendingAction : null);
        this.cancel.setText(this.pendingCancel);
    }
}
