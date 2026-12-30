package de.audi.tghu.tone.hmi.mibhigh3d;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.HMIView;
import de.audi.atip.hmi.view.Screen;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class ToneScreenFactory extends AbstractScreenFactory {
    public ToneScreenFactory(IFrameworkAccess framework) {
    }

    protected Screen createScreen(int screenId, int terminalId) {
        return null;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        return null;
    }

    public Screen getPartialPopup(int popupId, int terminalId, ToneScreenFactory factory) {
        return null;
    }

    public void executeCondition(int conditionId, int screenId, HMIView[] views, int terminalId) {
    }
}
