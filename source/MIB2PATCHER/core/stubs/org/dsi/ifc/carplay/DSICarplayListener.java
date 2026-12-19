package org.dsi.ifc.carplay;

import org.dsi.ifc.base.DSIListener;
import org.dsi.ifc.global.ResourceLocator;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface DSICarplayListener extends DSIListener {

    void updateMode(Resource[] resources, AppState[] appStates, int validFlag);

    void responseModeChange(Resource[] resources, AppState[] appStates, int validFlag);

    void requestBTDeactivation(String address, int validFlag);

    void updateDeviceInfo(DeviceInfo info, int validFlag);

    void updateCallState(CallState[] calls, int validFlag);

    void updateTelephonyState(TelephonyState state, int validFlag);

    void updateNowPlayingData(TrackData track, int validFlag);

    void updatePlaybackState(PlaybackInfo info, int validFlag);

    void updatePlayposition(int position, int validFlag);

    void updateCoverArtUrl(ResourceLocator url, int validFlag);

    void updateTextInputState(int state, int validFlag);

    void duckAudio(int duration, double volume);

    void unduckAudio(int duration);

    void oemAppSelected();

    void updateMainAudioType(int type, int validFlag);

    void asyncException(int code, String message, int requestType);
}
