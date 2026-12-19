package mib2patcher.menu;

/**
 * The values of an option, one checkbox row each. New class, not part of
 * lsd.jxe.
 *
 * A ChoiceRow opens it. The first row is the option's full label, greyed
 * out: the ChoiceRow cuts a long one short. The current value is ticked;
 * pressing a row picks it and goes back.
 */
final class PickScreen extends MenuScreen {

    private final String title;
    private final String[] labels;
    private ChoiceListener listener;
    private CheckRow[] rows;

    PickScreen(String title, String[] labels, ChoiceListener listener, MenuScreen parent) {
        super(title, parent);
        this.title = title;
        this.labels = labels;
        this.listener = listener;
    }

    /** The listener of the row that opens the screen now: a rebuilt row brings a new one. */
    void setListener(ChoiceListener listener) {
        this.listener = listener;
    }

    protected void createRows(int terminal) {
        add(Row.heading(this.title));
        this.rows = new CheckRow[this.labels.length];
        for (int i = 0; i < this.labels.length; i++) {
            final int index = i;
            this.rows[i] = new CheckRow(this.labels[i], new TickModel.Ticked() {
                public boolean ticked() {
                    return listener.current() == index;
                }
            }, new RowAction() {
                public void pressed(int terminal) {
                    listener.selected(index);
                    update();
                    Menu.back(terminal);
                }
            });
            add(this.rows[i]);
        }
    }

    protected void update() {
        for (int i = 0; this.rows != null && i < this.rows.length; i++) {
            this.rows[i].refresh();
        }
    }
}
