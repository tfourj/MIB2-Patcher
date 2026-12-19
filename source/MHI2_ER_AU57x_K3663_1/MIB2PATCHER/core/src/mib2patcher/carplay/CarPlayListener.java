package mib2patcher.carplay;

import mib2patcher.navignore.NavIgnore;
import org.dsi.ifc.carplay.AppState;
import org.dsi.ifc.carplay.CallState;
import org.dsi.ifc.carplay.DSICarplayListener;
import org.dsi.ifc.carplay.DeviceInfo;
import org.dsi.ifc.carplay.PlaybackInfo;
import org.dsi.ifc.carplay.Resource;
import org.dsi.ifc.carplay.TelephonyState;
import org.dsi.ifc.carplay.TrackData;
import org.dsi.ifc.global.ResourceLocator;

/**
 * Sits between the iPhone and the firmware's CarPlay listener. New class, not
 * part of lsd.jxe.
 *
 * DSICarplayLoggingDecorator registers this in place of the firmware's listener
 * (CarplayDSILifecycleController$DSICarplayListenerImpl). It passes every
 * update on, keeps the playback state for Play / Pause on the way, and
 * hides the iPhone's app states while Keep MMI Navigation is on.
 */
public final class CarPlayListener implements DSICarplayListener {

    // DSICarplay.PLAYBACKSTATE_*
    private static final int PLAYING = 1;
    private static final int SEEK_FORWARD = 3;
    private static final int SEEK_BACKWARD = 4;
    private static final int STOPPED = 0;

    private static volatile int state = STOPPED;

    private final DSICarplayListener listener;

    public CarPlayListener(DSICarplayListener listener) {
        this.listener = listener;
    }

    /** True while the iPhone plays, as it last told the car. */
    public static boolean isPlaying() {
        int now = state;
        return now == PLAYING || now == SEEK_FORWARD || now == SEEK_BACKWARD;
    }

    /** Forgets the state when the iPhone goes. */
    public static void sessionEnded() {
        state = STOPPED;
    }

    public void updatePlaybackState(PlaybackInfo info, int validFlag) {
        if (info != null) {
            state = info.getStatus();
        }
        this.listener.updatePlaybackState(info, validFlag);
    }

    public void updateMode(Resource[] resources, AppState[] appStates, int validFlag) {
        this.listener.updateMode(resources, NavIgnore.filter(appStates), validFlag);
    }

    public void responseModeChange(Resource[] resources, AppState[] appStates, int validFlag) {
        this.listener.responseModeChange(resources, NavIgnore.filter(appStates), validFlag);
    }

    public void requestBTDeactivation(String address, int validFlag) {
        this.listener.requestBTDeactivation(address, validFlag);
    }

    public void updateDeviceInfo(DeviceInfo info, int validFlag) {
        this.listener.updateDeviceInfo(info, validFlag);
    }

    public void updateCallState(CallState[] calls, int validFlag) {
        this.listener.updateCallState(calls, validFlag);
    }

    public void updateTelephonyState(TelephonyState telephony, int validFlag) {
        this.listener.updateTelephonyState(telephony, validFlag);
    }

    public void updateNowPlayingData(TrackData track, int validFlag) {
        this.listener.updateNowPlayingData(track, validFlag);
    }

    public void updatePlayposition(int position, int validFlag) {
        this.listener.updatePlayposition(position, validFlag);
    }

    public void updateCoverArtUrl(ResourceLocator url, int validFlag) {
        this.listener.updateCoverArtUrl(url, validFlag);
    }

    public void updateTextInputState(int textState, int validFlag) {
        this.listener.updateTextInputState(textState, validFlag);
    }

    public void duckAudio(int duration, double volume) {
        this.listener.duckAudio(duration, volume);
    }

    public void unduckAudio(int duration) {
        this.listener.unduckAudio(duration);
    }

    public void oemAppSelected() {
        this.listener.oemAppSelected();
    }

    public void updateMainAudioType(int type, int validFlag) {
        this.listener.updateMainAudioType(type, validFlag);
    }

    public void asyncException(int code, String message, int requestType) {
        this.listener.asyncException(code, message, requestType);
    }
}
