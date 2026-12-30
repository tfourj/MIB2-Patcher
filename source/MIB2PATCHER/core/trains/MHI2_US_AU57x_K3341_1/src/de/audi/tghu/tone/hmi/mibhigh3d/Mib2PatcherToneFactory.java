package de.audi.tghu.tone.hmi.mibhigh3d;

import java.lang.reflect.Field;
import java.util.Arrays;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.HMIView;
import de.audi.atip.hmi.view.Screen;
import de.audi.tghu.hmi.view.AbstractWidget;
import de.audi.tghu.hmi.view.ScreenWidget;
import mib2patcher.KillSwitch;
import mib2patcher.Log;
import mib2patcher.SdCard;

/**
 * The sound menu's screen factory with K3663's smartphone check. New class,
 * not part of lsd.jxe.
 *
 * K3341 greys out bass, treble, balance and the other sound settings when the
 * audio context is media and the MMI's media player has no source, which is
 * also the case while CarPlay or Android Auto plays. K3663 keeps them enabled
 * while ACTIVE_SMARTPHONE_ENTERTAINMENT_CHOICE is above 0, and so does this
 * class. Calls, ringing, traffic announcements and voice control still grey
 * them out.
 */
public class Mib2PatcherToneFactory extends ToneScreenFactory {

    // toneMainWizardC7PA, the sound menu
    private static final int SOUND_MENU = 100038;

    // Models the sound settings depend on
    private static final int ACTIVE_AUDIO_CONTEXT = 8;
    private static final int ACTIVE_ENTERTAINMENT_CONNECTION = 9;
    private static final int AUDIOMANAGEMENT_AVAILABLE = 403;
    private static final int AUDIBLE_SOURCE = 404;
    private static final int ACTIVE_SMARTPHONE_ENTERTAINMENT = 1123;
    private static final int SUBWOOFER = 10010;
    private static final int ACTIVE_CONTENT_TYPE = 20000;

    // AUDIBLE_SOURCE values that grey the settings out
    private static final int SOURCE_TRAFFIC = 1;
    private static final int SOURCE_VOICE_CONTROL = 2;
    private static final int SOURCE_PHONE = 4;

    // The sound settings come first in the widgets of each of these conditions
    private static final int SETTINGS = 9;

    private boolean lastUnlocked = false;

    public Mib2PatcherToneFactory(IFrameworkAccess framework) {
        super(framework);
    }

    protected Screen createScreen(int screenId, int terminalId) {
        Screen screen = super.createScreen(screenId, terminalId);
        if (screenId == SOUND_MENU) {
            try {
                followSmartphone((ScreenWidget) screen);
            } catch (Throwable t) {
                Log.log("sound menu: does not follow the smartphone while it is open", t);
            }
        }
        return screen;
    }

    public void executeCondition(int conditionId, int screenId, HMIView[] views, int terminalId) {
        if (screenId != SOUND_MENU) {
            super.executeCondition(conditionId, screenId, views, terminalId);
            return;
        }
        // The stock factory doesn't know the smartphone condition, which has the audio context's widgets
        boolean smartphone = conditionId == ACTIVE_SMARTPHONE_ENTERTAINMENT;
        super.executeCondition(smartphone ? ACTIVE_AUDIO_CONTEXT : conditionId, screenId, views, terminalId);
        if (smartphone || isSettingsCondition(conditionId)) {
            try {
                unlock(views, terminalId);
            } catch (Throwable t) {
                Log.log("sound menu: unlock failed", t);
            }
        }
    }

    private static boolean isSettingsCondition(int conditionId) {
        return conditionId == ACTIVE_AUDIO_CONTEXT || conditionId == ACTIVE_ENTERTAINMENT_CONNECTION
            || conditionId == AUDIOMANAGEMENT_AVAILABLE || conditionId == AUDIBLE_SOURCE
            || conditionId == SUBWOOFER || conditionId == ACTIVE_CONTENT_TYPE;
    }

    private void unlock(HMIView[] views, int terminalId) {
        boolean unlocked = isSmartphonePlaying(terminalId);
        if (unlocked != this.lastUnlocked) {
            this.lastUnlocked = unlocked;
            Log.log(unlocked ? "sound menu: unlocked, smartphone plays" : "sound menu: stock");
        }
        if (!unlocked) {
            return;
        }
        for (int i = 0; i < views.length && i < SETTINGS; i++) {
            ((AbstractWidget) views[i]).setEnabled(true);
        }
    }

    private boolean isSmartphonePlaying(int terminalId) {
        return evaluateSimpleChoiceModelValueGreaterCondition(ACTIVE_SMARTPHONE_ENTERTAINMENT, terminalId, 0)
            && evaluateSimpleChoiceModelValueEqualsCondition(AUDIOMANAGEMENT_AVAILABLE, terminalId, 1)
            && !evaluateSimpleChoiceModelValueEqualsCondition(AUDIBLE_SOURCE, terminalId, SOURCE_TRAFFIC)
            && !evaluateSimpleChoiceModelValueEqualsCondition(AUDIBLE_SOURCE, terminalId, SOURCE_VOICE_CONTROL)
            && !evaluateSimpleChoiceModelValueEqualsCondition(AUDIBLE_SOURCE, terminalId, SOURCE_PHONE)
            && !KillSwitch.isActive() && SdCard.allowsModules();
    }

    /** Adds the smartphone condition, so the open menu updates when CarPlay or Android Auto starts or stops. */
    private static void followSmartphone(ScreenWidget screen) throws Exception {
        Field field = ScreenWidget.class.getDeclaredField("conditionWidgets");
        field.setAccessible(true);
        AbstractWidget[][] widgets = (AbstractWidget[][]) field.get(screen);
        int[] ids = screen.getConditionIDs();
        int context = Arrays.binarySearch(ids, ACTIVE_AUDIO_CONTEXT);
        int at = -Arrays.binarySearch(ids, ACTIVE_SMARTPHONE_ENTERTAINMENT) - 1;
        if (context < 0 || at < 0) {
            Log.log("sound menu: conditions not as expected");
            return;
        }
        // The screen finds conditions with a binary search, so the IDs stay sorted
        int[] newIds = new int[ids.length + 1];
        AbstractWidget[][] newWidgets = new AbstractWidget[ids.length + 1][];
        System.arraycopy(ids, 0, newIds, 0, at);
        System.arraycopy(widgets, 0, newWidgets, 0, at);
        newIds[at] = ACTIVE_SMARTPHONE_ENTERTAINMENT;
        newWidgets[at] = widgets[context];
        System.arraycopy(ids, at, newIds, at + 1, ids.length - at);
        System.arraycopy(widgets, at, newWidgets, at + 1, ids.length - at);
        screen.setConditionWidgets(newIds, newWidgets);
    }
}
