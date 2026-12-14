package de.audi.atip.activator;

import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;

/** Compile-only stub. The real class lives in lsd.jxe. */
public abstract class AbstractHMIActivator extends AbstractActivator {
    protected AbstractHMIActivator(int id, String name, String skin) {
    }

    protected abstract AbstractScreenFactory getScreenFactory();

    public Screen getPartialPopup(int popupId, int terminalId) {
        return null;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        return null;
    }
}
