package de.audi.app.terminalmode.actionproxy;

import java.util.Map;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface IActionProxyDispatcher {
    void notifyActionProxyCall(int method, int terminalId, Map arguments);
}
