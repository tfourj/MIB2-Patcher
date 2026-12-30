package de.audi.atip.hmi.view;

import java.io.InputStream;

import de.audi.atip.base.IFrameworkAccess;

/** Compile-only stub. The real class lives in lsd.jxe. */
public abstract class AbstractScreenFactory {
    protected final IFrameworkAccess getFramework() {
        return null;
    }

    protected Screen createScreen(int screenId, int terminalId) {
        return null;
    }

    public String getText(int textId) {
        return null;
    }

    public InputStream getImageInputStream(int imageId) {
        return null;
    }

    public InputStream getImageInputStream(int imageId, int terminalId) {
        return null;
    }

    public String getImagePath(int imageId, int terminalId) {
        return null;
    }

    public abstract void executeCondition(int conditionId, int screenId, HMIView[] views, int terminalId);

    public final boolean evaluateSimpleChoiceModelValueEqualsCondition(int modelId, int terminalId, int value) {
        return false;
    }

    public final boolean evaluateSimpleChoiceModelValueGreaterCondition(int modelId, int terminalId, int value) {
        return false;
    }
}
