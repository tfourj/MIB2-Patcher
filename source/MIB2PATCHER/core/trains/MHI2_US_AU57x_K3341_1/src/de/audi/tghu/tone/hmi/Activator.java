package de.audi.tghu.tone.hmi;

import de.audi.atip.activator.AbstractHMIActivator;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.tone.hmi.mibhigh3d.Mib2PatcherToneFactory;
import de.audi.tghu.tone.hmi.mibhigh3d.ToneScreenFactory;

/**
 * MIB2-Patcher replacement of the firmware's de.audi.tghu.tone.hmi.Activator,
 * the sound menu HMI bundle.
 *
 * Same as the firmware class (K3341), except that the screen factory is
 * Mib2PatcherToneFactory, which keeps the sound settings usable while CarPlay
 * or Android Auto plays. If that class fails to load, the stock factory is
 * used.
 */
public class Activator extends AbstractHMIActivator {

    private ToneScreenFactory instance;

    public Activator() {
        super(10, "Tone", System.getProperty("variant.skin", "MIBHigh3D"));
        this.instance = null;
    }

    protected AbstractScreenFactory getScreenFactory() {
        if (this.instance == null) {
            try {
                this.instance = new Mib2PatcherToneFactory(getFramework());
            } catch (Throwable t) {
                this.instance = null;
            }
            if (this.instance == null) {
                this.instance = new ToneScreenFactory(getFramework());
            }
        }
        return this.instance;
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        ToneScreenFactory factory = (ToneScreenFactory) getScreenFactory();
        return factory.getPartialPopupStubs(terminalId);
    }

    public Screen getPartialPopup(int popupId, int terminalId) {
        ToneScreenFactory factory = (ToneScreenFactory) getScreenFactory();
        return factory.getPartialPopup(popupId, terminalId, factory);
    }
}
