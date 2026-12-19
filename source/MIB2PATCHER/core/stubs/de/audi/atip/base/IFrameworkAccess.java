package de.audi.atip.base;

import de.audi.atip.error.IErrorManager;
import de.audi.atip.hmi.HMIService;
import de.audi.atip.hmi.IHMIServiceApp;
import de.audi.atip.hmi.IHMITerminalRegistry;
import de.audi.atip.hmi.KbdService;
import de.audi.atip.log.LogChannel;
import de.audi.atip.power.IPowerManager;
import de.audi.atip.start.IStartupManager;
import de.audi.atip.statemachine.SMInterpreter;
import de.audi.atip.sysapp.ISysApp;
import org.osgi.framework.BundleContext;


/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface IFrameworkAccess {
    BundleContext getBundleCxt();

    HMIService getHMIService();

    IStartupManager getStartupMgr();

    long getMonotonicTime();

    int getKombiProtocol();

    SMInterpreter getSMInterpreter();

    IHMIServiceApp getHmiServiceApp();

    ISysApp getSysApp();

    boolean isAsia();

    IErrorManager getErrorMgr();

    boolean isWelcomeSoundEnabled();

    LogChannel getLogChannel(String name);

    KbdService getKbdService();

    IPowerManager getPowerMgr();

    IHMITerminalRegistry getHMITerminalRegistry();
}
