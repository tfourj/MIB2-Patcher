package de.audi.tghu.hmi.view;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.WheelButtonEvent;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.HMIView;
import de.audi.atip.hmi.view.Screen;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class ScreenWidget extends AbstractWidget implements Screen {
    public ScreenWidget(int type) {
    }

    public void setCacheBehaviour(int behaviour) {
    }

    public void setID(int id) {
    }

    public int getID() {
        return 0;
    }

    public int getTerminalID() {
        return 0;
    }

    public void setScreenFactory(AbstractScreenFactory factory) {
    }

    public void setUseForMainWizardPreview(boolean use) {
    }

    public void setMainWizardPreviewBehaviour(int behaviour) {
    }

    public void setViews(int[] modelIds, HMIView[][] views) {
    }

    public final int[] getConditionIDs() {
        return null;
    }

    public void setConditionWidgets(int[] conditionIds, AbstractWidget[][] widgets) {
    }

    public void add(AbstractBorderWidget border) {
    }

    public void doCheckedRepaint() {
    }

    public void keyPressed(KeyEvent e) {
    }

    public void keyReleased(KeyEvent e) {
    }

    public void keyTurned(WheelButtonEvent e) {
    }
}
