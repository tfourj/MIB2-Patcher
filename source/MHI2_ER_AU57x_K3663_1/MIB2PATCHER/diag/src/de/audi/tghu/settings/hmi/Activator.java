package de.audi.tghu.settings.hmi;

import de.audi.atip.activator.AbstractHMIActivator;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.settings.hmi.mibhigh3d.MenuDiagSettingsFactory;
import de.audi.tghu.settings.hmi.mibhigh3d.SettingsScreenFactory;

/**
 * MENUDIAG replacement of the firmware's de.audi.tghu.settings.hmi.Activator,
 * the Settings (SETUP MMI) HMI bundle.
 *
 * Same as the firmware class (MU1425), except that the screen factory is
 * MenuDiagSettingsFactory, which adds a MIB2-Patcher row to the SETUP MMI
 * list. If that class fails to load, the stock factory is used.
 */
public class Activator extends AbstractHMIActivator {

    private SettingsScreenFactory instance;

    public Activator() {
        super(11, "Settings", System.getProperty("variant.skin", "MIBHigh3D"));
        this.instance = null;
    }

    protected AbstractScreenFactory getScreenFactory() {
        if (this.instance == null) {
            try {
                this.instance = new MenuDiagSettingsFactory(getFramework());
            } catch (Throwable t) {
                this.instance = null;
            }
            if (this.instance == null) {
                this.instance = new SettingsScreenFactory(getFramework());
            }
        }
        return this.instance;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        SettingsScreenFactory factory = (SettingsScreenFactory) getScreenFactory();
        return factory.getPartialPopupStubs(terminalId);
    }

    public Screen getPartialPopup(int popupId, int terminalId) {
        SettingsScreenFactory factory = (SettingsScreenFactory) getScreenFactory();
        return factory.getPartialPopup(popupId, terminalId, factory);
    }
}
