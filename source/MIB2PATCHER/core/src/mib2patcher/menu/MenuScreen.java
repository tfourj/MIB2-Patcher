package mib2patcher.menu;

import java.util.Hashtable;
import java.util.Vector;

import de.audi.tghu.hmi.view.AbstractLabelWidget;
import de.audi.tghu.hmi.view.AbstractWidget;
import de.audi.tghu.hmi.view.ScreenWidget;

/**
 * A screen of the menu: a title and a list of rows. New class, not part of
 * lsd.jxe.
 *
 * The HMI builds a screen once and keeps it, so the rows are fixed. What
 * changes is their text and value, which shown() refreshes every time the
 * screen opens.
 */
public abstract class MenuScreen {

    private String title;
    private AbstractLabelWidget titleLabel = null;
    private final MenuScreen parent;
    private final int index;
    private final Vector rows = new Vector();
    private int builds = 0;
    // PickScreens of this screen's ChoiceRows by label. Screens are registered for good, so each is made once
    private final Hashtable pickers = new Hashtable();

    /** A screen with this title. BACK goes to parent, or closes the menu if it is null. */
    protected MenuScreen(String title, MenuScreen parent) {
        this.title = title;
        this.parent = parent;
        this.index = Menu.register(this);
    }

    public final String getTitle() {
        return this.title;
    }

    /** Changes the title, e.g. of a prompt. */
    public final void setTitle(String title) {
        this.title = title;
        AbstractLabelWidget label = this.titleLabel;
        if (label != null) {
            label.setText(title);
        }
    }

    final void setTitleLabel(AbstractLabelWidget label) {
        this.titleLabel = label;
        label.setText(this.title);
    }

    public final MenuScreen getParent() {
        return this.parent;
    }

    final int getIndex() {
        return this.index;
    }

    /** Creates the rows, in order. Called when the HMI builds the screen. */
    protected abstract void createRows(int terminal);

    /** Adds a row; for createRows. */
    protected final void add(AbstractWidget row) {
        this.rows.addElement(row);
    }

    /**
     * Creates the rows anew. The HMI can drop a built screen and build it
     * again, so the rows of the last build go first.
     */
    final Vector buildRows(int terminal) {
        this.rows.removeAllElements();
        createRows(terminal);
        return this.rows;
    }

    /** The PickScreen for a ChoiceRow of this screen, made on first use. */
    final PickScreen picker(String label, String[] labels, ChoiceListener listener) {
        PickScreen screen = (PickScreen) this.pickers.get(label);
        if (screen == null) {
            screen = new PickScreen(label, labels, listener, this);
            this.pickers.put(label, screen);
        }
        screen.setListener(listener);
        return screen;
    }

    /** Counts a build of the screen; returns how many there were. */
    final int countBuild() {
        return ++this.builds;
    }

    final Vector getRows() {
        return this.rows;
    }

    /** Adds widgets outside the list to the built screen, e.g. a busy icon. */
    protected void addWidgets(ScreenWidget screen) {
    }

    /** The screen Menu.open shows for this one; a prompt picks one of its two. */
    MenuScreen target() {
        return this;
    }

    /** Called before the screen opens: update the row texts here. */
    protected void update() {
    }

    /** Updates and redraws the rows. Runs on the HMI thread. */
    final void shown() {
        update();
        for (int i = 0; i < this.rows.size(); i++) {
            Object row = this.rows.elementAt(i);
            if (row instanceof Row) {
                ((Row) row).refresh();
            } else if (row instanceof ChoiceRow) {
                ((ChoiceRow) row).refresh();
            } else if (row instanceof CheckRow) {
                ((CheckRow) row).refresh();
            } else if (row instanceof ModuleRow) {
                ((ModuleRow) row).refresh();
            }
        }
    }
}
