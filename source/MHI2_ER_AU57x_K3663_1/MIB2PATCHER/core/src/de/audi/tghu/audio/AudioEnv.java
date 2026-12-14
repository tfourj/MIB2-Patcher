package de.audi.tghu.audio;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.error.IErrorManager;
import de.audi.atip.hmi.model.ButtonModel;
import de.audi.atip.hmi.model.ChoiceModel;
import de.audi.atip.hmi.modelaccess.ButtonModelApp;
import de.audi.atip.hmi.modelaccess.ChoiceModelApp;
import de.audi.atip.hmi.modelaccess.RangeModelApp;
import de.audi.atip.log.LogChannel;
import de.audi.atip.util.osgi.NullDSIAudioManagement;
import mib2patcher.readysound.ReadinessSound;
import org.dsi.ifc.audio.DSIAudioManagement;

/**
 * Replacement for de.audi.tghu.audio.AudioEnv from lsd.jxe
 * (MHI2_ER_AU57x_K3663_1, MU1425): the audio bundle's access to the framework.
 *
 * Rebuilt 1:1 from the original bytecode, except isWelcomeSoundEnabled(),
 * which also asks the Readiness Sound module. ATIPAudioManager and
 * AudioActivator call it once at MMI start to decide whether the readiness
 * sound loads, so the module can turn the sound on without the adaptation.
 * Loaded ahead of lsd.jxe with -Xbootclasspath/p:, so fields and method
 * signatures must stay identical.
 */
public class AudioEnv {

    // LogChannel.log level and message IDs of the original
    private static final int LOG_LEVEL = 100000;
    private static final int LOG_NO_CHOICE_MODEL = 139;
    private static final int LOG_NO_BUTTON_MODEL = 140;
    // The bundle ID HMIService.showPopup gets for the RSE Bluetooth popup
    private static final int POPUP_BUNDLE = 100000;

    public final IFrameworkAccess framework;
    public LogChannel lcSDIS;
    public LogChannel lcMain;
    public LogChannel lcDSI;
    private final Logger logger;
    private DSIAudioManagement dsiAudio;

    public AudioEnv(IFrameworkAccess framework, Logger logger) {
        this.framework = framework;
        this.logger = logger;
        this.dsiAudio = new NullDSIAudioManagement(logger.dsi);
        this.lcSDIS = logger.sdis;
        this.lcMain = logger.main;
        this.lcDSI = logger.dsi;
    }

    public DSIAudioManagement getDSIAudio() {
        return this.dsiAudio;
    }

    public void setDSIAudio(DSIAudioManagement dsiAudio) {
        this.dsiAudio = dsiAudio;
    }

    public Logger getLogger() {
        return this.logger;
    }

    public ChoiceModelApp getChoiceModel(int id, int terminalId) {
        ChoiceModelApp model = this.framework.getSysApp().getChoiceModelApp(id, terminalId);
        if (model != null) {
            return model;
        }
        this.lcMain.log(LOG_LEVEL, LOG_NO_CHOICE_MODEL);
        return new ChoiceModel(terminalId);
    }

    public RangeModelApp getRangeModel(int id, int terminalId) {
        return (RangeModelApp) this.framework.getSysApp().getSystemModel(id, terminalId);
    }

    public void showRSEBTPopup(int popupId) {
        this.framework.getHMIService().showPopup(POPUP_BUNDLE, popupId);
    }

    public void removeRSEBTPopup(int popupId) {
        this.framework.getHMIService().removePopup(POPUP_BUNDLE, popupId);
    }

    public boolean isSWDLActive() {
        return this.framework.getSysApp().isEngineeringDownloadActive()
                || this.framework.getSysApp().isCustomerDownloadActive();
    }

    public boolean isAsia() {
        return this.framework.isAsia();
    }

    public void logStartupEvent(String event) {
        this.framework.getStartupMgr().logStartupEvent(event);
    }

    public IErrorManager getErrorMgr() {
        return this.framework.getErrorMgr();
    }

    public Integer getIntegerVMOption(String name) {
        String value = System.getProperty(name);
        if (value != null) {
            return new Integer(value);
        }
        return null;
    }

    public ButtonModelApp getButtonModel(int id) {
        ButtonModelApp model = (ButtonModelApp) this.framework.getHMIService().getModel(id);
        if (model != null) {
            return model;
        }
        this.lcMain.log(LOG_LEVEL, LOG_NO_BUTTON_MODEL);
        return new ButtonModel(id);
    }

    /** The adaptation (SysConst 121), or on while the Readiness Sound module turns the sound on. */
    public boolean isWelcomeSoundEnabled() {
        boolean adapted = this.framework.isWelcomeSoundEnabled();
        try {
            return ReadinessSound.soundEnabled(adapted);
        } catch (Throwable t) {
            return adapted;
        }
    }
}
