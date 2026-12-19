package de.audi.app.terminalmode.logging;

import de.audi.atip.log.LogChannel;
import org.dsi.ifc.base.DSIBase;
import org.dsi.ifc.base.DSIListener;

/** Compile-only stub. The real class lives in lsd.jxe. */
public class DSIBaseLoggingDecorator implements DSIBase {
    public DSIBaseLoggingDecorator(DSIBase wrappee, LogChannel log, int level, String logClass) {
    }

    public void setNotification(int[] attributes, DSIListener listener) {
    }

    public void setNotification(int attribute, DSIListener listener) {
    }

    public void setNotification(DSIListener listener) {
    }

    public void clearNotification(int[] attributes, DSIListener listener) {
    }

    public void clearNotification(int attribute, DSIListener listener) {
    }

    public void clearNotification(DSIListener listener) {
    }
}
