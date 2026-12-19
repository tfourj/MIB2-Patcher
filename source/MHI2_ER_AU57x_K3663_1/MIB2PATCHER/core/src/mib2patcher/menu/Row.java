package mib2patcher.menu;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.LineDescription;
import de.audi.tghu.hmi.view.ScreenWidget;
import de.audi.tghu.hmi.view.SubmenuWidget;
import mib2patcher.Log;

/**
 * A row like the stock SETUP MMI rows. New class, not part of lsd.jxe.
 *
 * With an action it shows the stock arrow and runs the action when the knob
 * is released instead of firing a state machine event. Not on the press: the
 * MMI reboot combo presses the knob and never releases it. Without one it is a line of
 * text, e.g. a status value. A heading is a text line greyed out like a
 * disabled stock row, so it doesn't read as something to pick.
 *
 * The HMI copies the arrow into the row's cells only when it builds the
 * screen, so setAction applies the row's line description again when the
 * arrow comes or goes, e.g. on the confirm row of a prompt.
 */
public final class Row extends SubmenuWidget {

    // The MMI knob press, as in SubmenuWidget.keyPressed
    private static final int KEY_KNOB = 17;
    // Arrow bitmaps of the stock SETUP MMI rows (SettingsScreenBag2.mainSKSetupMain)
    private static final int[] ARROW = {8047, 8260, 8109, 8110};
    private static final int[] ARROW_RTL = {8047, 9030, 9031, 9032};

    private final int textKey;
    private RowAction action;
    // What the HMI built the row's cells from, null before the screen is built
    private LineDescription line = null;
    // A knob press on this row that its release completes
    private boolean pressed = false;

    /** A row with this text that runs action, or a text line if action is null. */
    public Row(String text, RowAction action) {
        super();
        this.textKey = Texts.add(text);
        this.action = action;
        setWidgetName("mib2patcherRow" + this.textKey);
        setArrow(action != null);
        setLabelId(Texts.id(this.textKey));
    }

    private void setArrow(boolean shown) {
        setBitmaps(shown ? ARROW : null);
        setBitmapsRtl(shown ? ARROW_RTL : null);
    }

    /** A greyed out section heading, e.g. "Steering wheel". */
    public static Row heading(String text) {
        Row row = new Row(text, null);
        row.setEnabled(false);
        return row;
    }

    public void setText(String text) {
        Texts.set(this.textKey, text);
        refresh();
    }

    public String getText() {
        String text = Texts.get(this.textKey);
        return text != null ? text : super.getText();
    }

    /** Changes what the knob press does; null makes it a text line. The arrow follows. */
    public void setAction(RowAction action) {
        boolean hadArrow = this.action != null;
        this.action = action;
        if (hadArrow == (action != null)) {
            return;
        }
        setArrow(action != null);
        LineDescription current = this.line;
        if (current != null) {
            try {
                super.setCurrentLineDescription(current);
            } catch (Throwable t) {
                Log.log("row " + getText() + " arrow not updated", t);
            }
        }
    }

    protected void setCurrentLineDescription(LineDescription line) {
        this.line = line;
        super.setCurrentLineDescription(line);
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            this.pressed = this.action != null;
            return;
        }
        super.keyPressed(e);
    }

    public void keyReleased(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            // true: the screen repaints after the release, so a changed text shows at once
            e.consume(true);
            RowAction current = this.action;
            boolean wasPressed = this.pressed;
            this.pressed = false;
            if (current != null && wasPressed) {
                try {
                    current.pressed(this.terminal == null ? 0 : this.terminal.getTerminalID());
                } catch (Throwable t) {
                    Log.log("row " + getText() + " failed", t);
                }
            }
            return;
        }
        super.keyReleased(e);
    }

    /** Redraws the row text. setTextId drops the cached text of the label cell. */
    public void refresh() {
        try {
            setLabelId(Texts.id(this.textKey));
            setCompositeDirty(0);
            Screen screen = this.initContext == null ? null : this.initContext.getScreen();
            if (screen instanceof ScreenWidget) {
                ((ScreenWidget) screen).doCheckedRepaint();
            }
        } catch (Throwable t) {
            Log.log("row refresh failed", t);
        }
    }
}
