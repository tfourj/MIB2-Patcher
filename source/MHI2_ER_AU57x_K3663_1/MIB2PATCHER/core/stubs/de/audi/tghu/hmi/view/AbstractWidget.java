package de.audi.tghu.hmi.view;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.modelaccess.HMIModelGUI;
import de.audi.atip.hmi.view.HMIView;
import fi.hybrid.hwg.Font;

/** Compile-only stub. The real class lives in lsd.jxe. */
public abstract class AbstractWidget implements IWidgetLogChannel, HMIView {
    protected HMIModelGUI model;
    protected int widgetState;
    protected HMITerminalImpl terminal;
    protected InitializationContext initContext;

    public final String getWidgetName() {
        return null;
    }

    public void setWidgetName(String name) {
    }

    public void setBounds(int x, int y, int width, int height) {
    }

    public void setVisible(boolean visible) {
    }

    public void setCompositeDirty(int index) {
    }

    public void setFonts(Font[] fonts) {
    }

    public void setColors(int[][] colors) {
    }

    public void setBitmaps(int[] bitmaps) {
    }

    public void add(AbstractWidget widget) {
    }

    public void keyPressed(KeyEvent e) {
    }

    public void keyReleased(KeyEvent e) {
    }

    protected void fireSMEvent(int terminalId, int event) {
    }

    public void setEvent(int event) {
    }

    public void setFunctional(boolean functional) {
    }

    public void setEnabled(boolean enabled) {
    }

    public void setBitmapsRtl(int[] bitmaps) {
    }

    public boolean isVisible() {
        return false;
    }

    public void remove(AbstractWidget widget) {
    }

    public final java.util.List getChildren() {
        return null;
    }

    public final AbstractWidget getParent() {
        return null;
    }

    public void setModel(de.audi.atip.hmi.modelaccess.HMIModelGUI model) {
    }

    public void setModelID(int modelId) {
    }

    public void processModelUpdateEvent(de.audi.atip.hmi.event.ModelUpdateEvent e) {
    }

    public void setFocused(boolean focused) {
    }

    public boolean isFocused() {
        return false;
    }

    public boolean isEnabled() {
        return false;
    }

    public void setChainedAction(int triggers, int actions) {
    }

    public void setMirrored(boolean mirrored) {
    }
}
