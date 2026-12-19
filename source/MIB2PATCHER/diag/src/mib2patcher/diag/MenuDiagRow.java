package mib2patcher.diag;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.ScreenWidget;
import de.audi.tghu.hmi.view.SubmenuWidget;

/**
 * A row like the stock SETUP MMI rows, with a text from MenuDiag and its own
 * action instead of a state machine event. New class, not part of lsd.jxe.
 *
 * The label ID points at MenuDiagBundle, so the stock text lookup finds the
 * text too. getText() is also overridden, in case the row reads it directly.
 */
final class MenuDiagRow extends SubmenuWidget {

    // The MMI knob press, as in SubmenuWidget.keyPressed
    private static final int KEY_KNOB = 17;

    private final int textKey;

    MenuDiagRow(int textKey) {
        super();
        this.textKey = textKey;
        setLabelId(MenuDiag.labelId(textKey));
    }

    int getTextKey() {
        return this.textKey;
    }

    public String getText() {
        String text = MenuDiag.text(this.textKey);
        return text != null ? text : super.getText();
    }

    public void keyPressed(KeyEvent e) {
        if (!e.isConsumed() && e.getKeyCode() == KEY_KNOB) {
            e.consume(false);
            try {
                MenuDiag.rowPressed(this, this.terminal == null ? -1 : this.terminal.getTerminalID());
            } catch (Throwable t) {
                MenuDiag.log("row " + this.textKey + " failed", t);
            }
            return;
        }
        super.keyPressed(e);
    }

    /** Shows a changed text. Tries the ways the stock widgets update their text. */
    void refresh() {
        try {
            setLabelId(MenuDiag.labelId(this.textKey));
            processTextReplacementUpdateEvent();
            setCompositeDirty(0);
            Screen screen = this.initContext == null ? null : this.initContext.getScreen();
            if (screen instanceof ScreenWidget) {
                ((ScreenWidget) screen).doCheckedRepaint();
            }
        } catch (Throwable t) {
            MenuDiag.log("row " + this.textKey + " refresh failed", t);
        }
    }
}
