package de.audi.tghu.audio.earlyapp;

import de.audi.tghu.audio.intra.IAudioListener;
import de.audi.tghu.audio.intra.ISoundListener;

/**
 * Replacement for de.audi.tghu.audio.earlyapp.WelcomeSound$AppAudioListener
 * from lsd.jxe (MHI2_ER_AU57x_K3663_1, MU1425).
 *
 * Rebuilt 1:1 from the original bytecode, plus calls that tell ReadySound when
 * the heartbeat connection fades in (the sound starts) and what the volume and
 * audio management report, for its retries and its log.
 *
 * Written as a top-level class with the inner class's binary name, because
 * WelcomeSound itself stays the firmware's class. It reaches WelcomeSound's
 * private fields through the same synthetic access$ methods the original used.
 * Loaded ahead of lsd.jxe with -Xbootclasspath/p:, so fields and method
 * signatures must stay identical.
 */
class WelcomeSound$AppAudioListener implements IAudioListener, ISoundListener {

    private static final int LOG_LEVEL = 10000000;
    private static final int LOG_VOLUME = 1750;
    private static final int LOG_MIN_VOLUME = 1751;
    private static final String LOG_TAG = "[WelcomeSound";
    // de.audi.tghu.audio.intra.IAudioListener
    private static final int CONN_STARTED = 2;

    private final WelcomeSound this$0;

    private WelcomeSound$AppAudioListener(WelcomeSound outer) {
        this$0 = outer;
    }

    // The constructor WelcomeSound calls (javac's synthetic one for the private constructor)
    WelcomeSound$AppAudioListener(WelcomeSound outer, WelcomeSound$1 unused) {
        this(outer);
    }

    public void updateVolume(int connection, int terminalId, int volume) {
        WelcomeSound.access$400(this$0).log(LOG_LEVEL, LOG_VOLUME, LOG_TAG, (long) connection, (long) volume);
        if (connection == ReadySound.CONN_HEARTBEAT || connection == ReadySound.VOLUME_MENU_HEARTBEAT) {
            WelcomeSound.access$502(this$0, volume);
            WelcomeSound.access$602(this$0, true);
            ReadySound.volumeChanged(connection, volume);
            WelcomeSound.access$700(this$0, "volume update");
        }
    }

    public void updateConnStatus(int connection, int status, int terminalId) {
        if (connection != ReadySound.CONN_HEARTBEAT) {
            return;
        }
        switch (status) {
            case CONN_STARTED:
                if (WelcomeSound.access$800(this$0).isCanceled()) {
                    WelcomeSound.access$900(this$0).fadeToConnection(ReadySound.CONN_HEARTBEAT, 0);
                }
                break;
            case ReadySound.CONN_FADEDIN:
                WelcomeSound.access$1000(this$0).play();
                break;
            default:
                break;
        }
        ReadySound.connStatus(connection, status);
    }

    public void updateAMAvailable(boolean available) {
        WelcomeSound.access$1102(this$0, available);
        ReadySound.amAvailableChanged(available);
        WelcomeSound.access$700(this$0, "AM available");
    }

    public void updateSpecialRange(int range, int a, int value, int b) {
        if (range == ReadySound.VOLUME_MENU_HEARTBEAT) {
            WelcomeSound.access$400(this$0).log(LOG_LEVEL, LOG_MIN_VOLUME, LOG_TAG, (long) value);
            WelcomeSound.access$1202(this$0, value);
            ReadySound.minVolumeChanged(value);
        }
    }

    public void updateActiveAmplifiers(int amplifiers) {
    }

    public void updateActiveAmplifierCapabilities(int capabilities) {
    }

    public void updateVolumeRange(int min, int max) {
    }

    public void updateActiveConnection(int connection, int terminalId) {
    }
}
