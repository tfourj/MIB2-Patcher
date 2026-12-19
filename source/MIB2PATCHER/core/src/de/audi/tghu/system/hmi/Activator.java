package de.audi.tghu.system.hmi;

import de.audi.atip.activator.AbstractHMIActivator;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.system.hmi.mibhigh3d.Mib2PatcherSystemFactory;
import de.audi.tghu.system.hmi.mibhigh3d.SystemScreenFactory;

/**
 * MIB2-Patcher replacement of the firmware's de.audi.tghu.system.hmi.Activator,
 * the System (MENU) HMI bundle.
 *
 * Same as the firmware class (MU1425), except that the screen factory is
 * Mib2PatcherSystemFactory, which puts MIB2-Patcher on the bottom right soft
 * key of the MENU
 * screen. If that class fails to load, the stock factory is used.
 */
public class Activator extends AbstractHMIActivator {

    private SystemScreenFactory instance;

    public Activator() {
        super(0, "System", System.getProperty("variant.skin", "MIBHigh3D"));
        this.instance = null;
    }

    protected AbstractScreenFactory getScreenFactory() {
        if (this.instance == null) {
            try {
                this.instance = new Mib2PatcherSystemFactory(getFramework());
            } catch (Throwable t) {
                this.instance = null;
            }
            if (this.instance == null) {
                this.instance = new SystemScreenFactory(getFramework());
            }
        }
        return this.instance;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        SystemScreenFactory factory = (SystemScreenFactory) getScreenFactory();
        return factory.getPartialPopupStubs(terminalId);
    }

    public Screen getPartialPopup(int popupId, int terminalId) {
        SystemScreenFactory factory = (SystemScreenFactory) getScreenFactory();
        return factory.getPartialPopup(popupId, terminalId, factory);
    }
}
