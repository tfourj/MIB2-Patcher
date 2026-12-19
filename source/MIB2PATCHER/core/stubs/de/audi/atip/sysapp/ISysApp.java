package de.audi.atip.sysapp;

import de.audi.atip.hmi.model.HMIModel;
import de.audi.atip.hmi.modelaccess.ChoiceModelApp;
import de.audi.atip.hmi.modelaccess.MetricsModelApp;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface ISysApp {
    ChoiceModelApp getChoiceModelApp(int id);

    ChoiceModelApp getChoiceModelApp(int id, int terminalId);

    HMIModel getSystemModel(int id, int terminalId);

    boolean isEngineeringDownloadActive();

    boolean isCustomerDownloadActive();

    MetricsModelApp getClock();
}
