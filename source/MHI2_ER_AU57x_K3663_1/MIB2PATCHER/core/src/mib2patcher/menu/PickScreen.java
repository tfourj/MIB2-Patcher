package mib2patcher.menu;

/**
 * The values of an option, one row each. New class, not part of lsd.jxe.
 *
 * A ChoiceRow opens it. The current value is marked; pressing a row picks it
 * and goes back.
 */
final class PickScreen extends MenuScreen {

    private static final String MARK = "> ";

    private final String[] labels;
    private ChoiceListener listener;
    private Row[] rows;

    PickScreen(String title, String[] labels, ChoiceListener listener, MenuScreen parent) {
        super(title, parent);
        this.labels = labels;
        this.listener = listener;
    }

    /** The listener of the row that opens the screen now: a rebuilt row brings a new one. */
    void setListener(ChoiceListener listener) {
        this.listener = listener;
    }

    protected void createRows(int terminal) {
        this.rows = new Row[this.labels.length];
        for (int i = 0; i < this.labels.length; i++) {
            final int index = i;
            this.rows[i] = new Row(this.labels[i], new RowAction() {
                public void pressed(int terminal) {
                    listener.selected(index);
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
        int current = this.listener.current();
        for (int i = 0; i < this.rows.length; i++) {
            this.rows[i].setText(i == current ? MARK + this.labels[i] : this.labels[i]);
        }
    }
}
