package de.audi.atip.hmi;

import de.audi.atip.hmi.event.EventDispatcher;
import de.audi.atip.hmi.event.EventDispatcherAdmin;
import de.audi.atip.hmi.model.HMIModel;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface HMIService {
    IRootWindow getRootWindow(int terminalId);

    EventDispatcher getEventDispatcher();

    EventDispatcherAdmin getEventDispatcherAdmin();

    int getCurrentScreenID();

    void fireSMEvent(int terminalId, int event);

    int getCurrentPopup();

    void showPopup(int bundle, int popupId);

    void removePopup(int bundle, int popupId);

    void takeScreenshot(int terminalId, String path);

    HMIModel getModel(int id);
}
