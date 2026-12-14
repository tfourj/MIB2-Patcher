package de.audi.tghu.system.hmi.mibhigh3d;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.LabelWidget;
import mib2patcher.diag.MenuDiag;

/**
 * The stock MENU screen factory, plus a MIB2-Patcher label on the bottom
 * right soft key of the MENU screen. New class, not part of lsd.jxe.
 *
 * The MENU screen (ID 1, SystemScreenBag1.mainGroupsWizard) has a soft key
 * widget skSE that listens to the bottom right key (HMI key 12) but has no
 * label and no event, and the MENU state has no SK_SE transition. MenuDiag
 * gives the widget the label and the SK_SE event, and its event filter opens
 * the MIB2-Patcher screen when SK_SE arrives while MENU is showing.
 */
public class MenuDiagSystemFactory extends SystemScreenFactory {

    private static final int SCREEN_MENU = 1;
    // Colour set of the bottom left soft key label skSWLabelInfo
    private static final int SOFT_KEY_LABEL_COLORS = 7;

    public MenuDiagSystemFactory(IFrameworkAccess framework) {
        super(framework);
        MenuDiag.log("system factory created");
    }

    protected Screen createScreen(int screenId, int terminalId) {
        Screen screen = super.createScreen(screenId, terminalId);
        if (screenId == SCREEN_MENU) {
            MenuDiag.patchMenuScreen(getFramework(), screen, newSoftKeyLabel());
        }
        return screen;
    }

    // Mirrors skSWLabelInfo (21, 387, 208, 44) on the bottom right soft key (587, 373)
    private LabelWidget newSoftKeyLabel() {
        LabelWidget label = new LabelWidget(571, 387, 208, 44);
        label.setWidgetName("skSELabelMib2Patcher");
        label.setAlignment(3, 5);
        label.setColors(getColorArray(SOFT_KEY_LABEL_COLORS));
        label.setText("MIB2-Patcher");
        return label;
    }
}
