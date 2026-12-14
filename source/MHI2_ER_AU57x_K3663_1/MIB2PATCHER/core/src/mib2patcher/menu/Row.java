package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.ICell;
import de.audi.tghu.hmi.view.ScreenWidget;
import de.audi.tghu.hmi.view.SubmenuWidget;
import mib2patcher.Log;

/**
 * A row like the stock SETUP MMI rows. New class, not part of lsd.jxe.
 *
 * With an action it shows the stock arrow and runs the action on the knob
 * press instead of firing a state machine event. Without one it is a line of
 * text, e.g. a status value. A heading is a text line greyed out like a
 * disabled stock row, so it doesn't read as something to pick.
 */
public final class Row extends SubmenuWidget implements Marquee.Host {

    // The MMI knob press, as in SubmenuWidget.keyPressed
    private static final int KEY_KNOB = 17;
    // Arrow bitmaps of the stock SETUP MMI rows (SettingsScreenBag2.mainSKSetupMain)
    private static final int[] ARROW = {8047, 8260, 8109, 8110};
    private static final int[] ARROW_RTL = {8047, 9030, 9031, 9032};

    private final int textKey;
    private RowAction action;

    /** A row with this text that runs action, or a text line if action is null. */
    public Row(String text, RowAction action) {
        super();
        this.textKey = Texts.add(text);
        this.action = action;
        setWidgetName("mib2patcherRow" + this.textKey);
        if (action != null) {
            setBitmaps(ARROW);
            setBitmapsRtl(ARROW_RTL);
        }
        setLabelId(Texts.id(this.textKey));
    }

    /** A greyed out section heading, e.g. "Steering wheel". */
    public static Row heading(String text) {
        Row row = new Row(text, null);
        row.setEnabled(false);
        return row;
    }

    public void setText(String text) {
        Marquee.release(this);
        Texts.set(this.textKey, text);
        refresh();
    }

    public String getText() {
        String text = Texts.get(this.textKey);
        return text != null ? text : super.getText();
    }

    /** Changes what the knob press does; null makes it a text line. */
    public void setAction(RowAction action) {
        this.action = action;
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            RowAction current = this.action;
            if (current != null) {
                try {
                    current.pressed(this.terminal == null ? 0 : this.terminal.getTerminalID());
                } catch (Throwable t) {
                    Log.log("row " + getText() + " failed", t);
                }
            }
            return;
        }
        super.keyPressed(e);
    }

    /** Redraws the row text. setTextId drops the cached text of the label cell. */
    public void refresh() {
        try {
            setLabelId(Texts.id(this.textKey));
            repaint();
        } catch (Throwable t) {
            Log.log("row refresh failed", t);
        }
    }

    /** Scrolls the label while the row is focused, if it doesn't fit. */
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        Marquee.focusChanged(this, this.textKey, focused);
    }

    // Marquee.Host
    public ICell labelCell() {
        ICell[] all = this.cells;
        return all == null || all.length == 0 ? null : all[0];
    }

    // Marquee.Host
    public void repaint() {
        setCompositeDirty(0);
        Screen screen = this.initContext == null ? null : this.initContext.getScreen();
        if (screen instanceof ScreenWidget) {
            ((ScreenWidget) screen).doCheckedRepaint();
        }
    }
}
