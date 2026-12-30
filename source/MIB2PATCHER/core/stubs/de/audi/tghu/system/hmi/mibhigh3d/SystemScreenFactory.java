package de.audi.tghu.system.hmi.mibhigh3d;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.HMIView;
import de.audi.atip.hmi.view.Screen;
import fi.hybrid.hwg.Font;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class SystemScreenFactory extends AbstractScreenFactory {
    public SystemScreenFactory(IFrameworkAccess framework) {
    }

    protected Screen createScreen(int screenId, int terminalId) {
        return null;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        return null;
    }

    public Screen getPartialPopup(int popupId, int terminalId, SystemScreenFactory factory) {
        return null;
    }

    Font[] getFonts(int index, int terminalId) {
        return null;
    }

    int[][] getColorArray(int index) {
        return null;
    }

    public void executeCondition(int conditionId, int screenId, HMIView[] views, int terminalId) {
    }
}
