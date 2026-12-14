package de.audi.tghu.settings.hmi.mibhigh3d;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.Screen;
import fi.hybrid.hwg.Font;
import mib2patcher.diag.MenuDiag;

/**
 * The stock SETUP MMI screen factory, plus a MIB2-Patcher row at the end of
 * the SETUP MMI list. New class, not part of lsd.jxe.
 *
 * The factory also builds the MIB2-Patcher screen: MenuDiag takes the stock
 * SETUP MMI screen from SettingsScreenBag2 and swaps its rows for its own, so
 * the screen looks like any other settings list.
 */
public class MenuDiagSettingsFactory extends SettingsScreenFactory {

    // SettingsScreenFactory.createScreen: 110024 builds SettingsScreenBag2.mainSKSetupMain
    private static final int SCREEN_SETUP_MAIN = 110024;

    public MenuDiagSettingsFactory(IFrameworkAccess framework) {
        super(framework);
        MenuDiag.setSettingsFactory(this);
        MenuDiag.log("settings factory created");
    }

    protected Screen createScreen(int screenId, int terminalId) {
        Screen screen = super.createScreen(screenId, terminalId);
        if (screenId == SCREEN_SETUP_MAIN) {
            MenuDiag.addSetupRow(getFramework(), screen, terminalId);
        }
        return screen;
    }

    /**
     * The row label cells take their text from the screen's factory, not from
     * HMIRegistry, so the factory answers the MIB2-Patcher text IDs too.
     */
    public String getText(int textId) {
        String text = MenuDiag.factoryText(textId);
        return text != null ? text : super.getText(textId);
    }

    /** Fonts of a stock widget type, for widgets MenuDiag adds. */
    public Font[] fonts(int index, int terminalId) {
        return getFonts(index, terminalId);
    }

    /** A stock colour set, for widgets MenuDiag adds. */
    public int[][] colors(int index) {
        return getColorArray(index);
    }

    /** A stock SETUP MMI screen for MenuDiag to reuse. */
    public Screen newSetupMainScreen(int terminalId) {
        return SettingsScreenBag2.mainSKSetupMain(this, terminalId);
    }
}
