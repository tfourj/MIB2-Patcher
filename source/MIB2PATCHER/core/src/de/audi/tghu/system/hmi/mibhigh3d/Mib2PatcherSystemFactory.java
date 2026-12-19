package de.audi.tghu.system.hmi.mibhigh3d;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.LabelWidget;
import de.audi.tghu.hmi.view.d4.SoftKeyWidgetD4;
import mib2patcher.clustermedia.ClusterMedia;
import mib2patcher.menu.Menu;

/**
 * The stock MENU screen factory, plus a MIB2-Patcher soft key at the bottom
 * right of the MENU screen. New class, not part of lsd.jxe.
 *
 * The MENU screen (ID 1, SystemScreenBag1.mainGroupsWizard) has a soft key
 * widget skSE for the bottom right key (HMI key 12), but its condition hides
 * it on this unit and a hidden soft key ignores its key. So the menu adds a
 * second soft key at the same place, outside the screen's conditions. The
 * menu's event filter opens the menu when its SK_SE event arrives while MENU
 * shows; the MENU state has no SK_SE transition.
 */
public class Mib2PatcherSystemFactory extends SystemScreenFactory {

    private static final int SCREEN_MENU = 1;
    // Colour sets of skSE and of the bottom left soft key label skSWLabelInfo
    private static final int SOFT_KEY_COLORS = 6;
    private static final int SOFT_KEY_LABEL_COLORS = 7;
    // Bitmap of skSE, HMI key and SM event (SK_SE) of the bottom right soft key
    private static final int SOFT_KEY_BITMAP = 8124;
    private static final int KEY_SOFT_KEY_SE = 12;
    private static final int SK_SE = 134;
    // Chained action of skSWLabelInfo: the label follows the soft key's state (greyed out when disabled)
    private static final int CHAIN_TYPE = 9;
    private static final int CHAIN_ACTION = 1025;

    public Mib2PatcherSystemFactory(IFrameworkAccess framework) {
        super(framework);
        Menu.start(framework);
        ClusterMedia.start(framework);
    }

    protected Screen createScreen(int screenId, int terminalId) {
        Screen screen = super.createScreen(screenId, terminalId);
        if (screenId == SCREEN_MENU) {
            Menu.addMenuSoftKey(getFramework(), screen, newSoftKey());
        }
        return screen;
    }

    // Same place, key and bitmaps as skSE
    private SoftKeyWidgetD4 newSoftKey() {
        SoftKeyWidgetD4 key = new SoftKeyWidgetD4(587, 373, 208, 44);
        key.setWidgetName("skSEMib2Patcher");
        key.setListenEvent(KEY_SOFT_KEY_SE);
        key.setColors(getColorArray(SOFT_KEY_COLORS));
        key.setBitmaps(new int[] {SOFT_KEY_BITMAP, SOFT_KEY_BITMAP, SOFT_KEY_BITMAP, SOFT_KEY_BITMAP,
            SOFT_KEY_BITMAP});
        key.setEvent(SK_SE);
        // Not functional: a functional soft key fires its event even while disabled
        key.setFunctional(false);
        key.add(newSoftKeyLabel());
        return key;
    }

    // Mirrors skSWLabelInfo (21, 387, 208, 44) on the bottom right soft key (587, 373)
    private LabelWidget newSoftKeyLabel() {
        LabelWidget label = new LabelWidget(571, 387, 208, 44);
        label.setWidgetName("skSELabelMib2Patcher");
        label.setAlignment(3, 5);
        label.setColors(getColorArray(SOFT_KEY_LABEL_COLORS));
        label.setText("MIB2-Patcher");
        label.setChainedAction(CHAIN_TYPE, CHAIN_ACTION);
        label.setMirrored(false);
        return label;
    }
}
