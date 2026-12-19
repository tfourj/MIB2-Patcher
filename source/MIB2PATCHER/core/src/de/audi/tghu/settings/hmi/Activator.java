package de.audi.tghu.settings.hmi;

import de.audi.atip.activator.AbstractHMIActivator;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.settings.hmi.mibhigh3d.Mib2PatcherSettingsFactory;
import de.audi.tghu.settings.hmi.mibhigh3d.SettingsScreenFactory;

/**
 * MIB2-Patcher replacement of the firmware's de.audi.tghu.settings.hmi.Activator,
 * the Settings (SETUP MMI) HMI bundle.
 *
 * Same as the firmware class (MU1425), except that the screen factory is
 * Mib2PatcherSettingsFactory, which adds a MIB2-Patcher row to the SETUP MMI
 * list. If that class fails to load, the stock factory is used.
 */
public class Activator extends AbstractHMIActivator {

    // The one Settings activator, so the MIB2-Patcher menu can get its factory before SETUP MMI opens
    private static Activator current = null;

    private SettingsScreenFactory instance;

    public Activator() {
        super(11, "Settings", System.getProperty("variant.skin", "MIBHigh3D"));
        this.instance = null;
        current = this;
    }

    /**
     * Creates the Settings screen factory if SETUP MMI has not done so yet.
     * False while the Settings bundle has not started. MIB2-Patcher menu.
     */
    public static boolean createScreenFactory() {
        Activator activator = current;
        if (activator == null) {
            return false;
        }
        activator.getScreenFactory();
        return true;
    }

    protected AbstractScreenFactory getScreenFactory() {
        if (this.instance == null) {
            try {
                this.instance = new Mib2PatcherSettingsFactory(getFramework());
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
