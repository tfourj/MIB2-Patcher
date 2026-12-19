package mib2patcher;

import java.io.File;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.HMIService;

/**
 * Saves a picture of the screen as a PNG. New class, not part of lsd.jxe.
 *
 * It goes to mib2-patcher/screenshots on the card Save logs picks, made
 * writable the same way. With no card it goes where the firmware's own
 * screenshots go: ErrorDumpDir, which lsd.sh sets to its log folder. Names
 * are like the log folders: the MMI's date and a number, 20261219-001.png.
 *
 * Same steps as the firmware's key combo (ScreenShotManager.doScreenShot):
 * HMIService.takeScreenshot, then its "screenshot" popup for half a second,
 * once the picture is taken. Runs in its own thread, one at a time.
 */
public final class Screenshot implements Runnable {

    private static final String FOLDER = "mib2-patcher/screenshots";
    // ScreenShotManager's folder when lsd.sh sets no ErrorDumpDir
    private static final String FIRMWARE_DIR = "/mnt/ota/system/logs";
    private static final String EXTENSION = ".png";
    // ScreenShotManager: system choice model 85 set to 3 picks the popup's text, popup 0 of bundle 1 shows it
    private static final int POPUP_TEXT_CHOICE = 85;
    private static final int POPUP_TEXT_SCREENSHOT = 3;
    private static final int POPUP_BUNDLE = 1;
    private static final int POPUP_ID = 0;
    private static final long PAUSE_MS = 500;

    private static volatile boolean busy = false;

    private final int terminal;

    private Screenshot(int terminal) {
        this.terminal = terminal;
    }

    /** Saves a picture of the screen on this terminal, in a new thread. Never throws. */
    public static void take(int terminal) {
        if (busy) {
            return;
        }
        busy = true;
        try {
            Thread thread = new Thread(new Screenshot(terminal), "MIB2PatcherScreenshot");
            thread.setDaemon(true);
            thread.start();
        } catch (Throwable t) {
            busy = false;
            Log.log("screenshot not started", t);
        }
    }

    public void run() {
        try {
            IFrameworkAccess framework = Patcher.framework();
            if (framework == null) {
                return;
            }
            File dir = folder();
            String path = new File(dir, name(dir)).getPath();
            HMIService hmi = framework.getHMIService();
            hmi.takeScreenshot(this.terminal, path);
            Log.log("screenshot saved to " + path);
            pause();
            framework.getSysApp().getChoiceModelApp(POPUP_TEXT_CHOICE).setValue(POPUP_TEXT_SCREENSHOT);
            hmi.showPopup(POPUP_BUNDLE, POPUP_ID);
            pause();
            hmi.removePopup(POPUP_BUNDLE, POPUP_ID);
        } catch (Throwable t) {
            Log.log("screenshot not saved", t);
        } finally {
            busy = false;
        }
    }

    // The card's screenshots folder, made if needed, else the firmware's screenshot folder
    private static File folder() {
        String card = LogSaver.findCard();
        if (card != null) {
            LogSaver.exec("mount -uw " + card);
            File dir = new File(card + "/" + FOLDER);
            if (dir.isDirectory() || dir.mkdirs()) {
                return dir;
            }
            Log.log("screenshot: can't write to " + Versions.cardName(card));
        }
        return new File(System.getProperty("ErrorDumpDir", FIRMWARE_DIR));
    }

    // The next free date and number in the folder
    private static String name(File dir) {
        String[] files = dir.list();
        String[] names = new String[files == null ? 0 : files.length];
        for (int i = 0; i < names.length; i++) {
            String file = files[i];
            names[i] = file.endsWith(EXTENSION) ? file.substring(0, file.length() - EXTENSION.length()) : file;
        }
        return LogSaver.nextName(names, LogSaver.date()) + EXTENSION;
    }

    private static void pause() {
        try {
            Thread.sleep(PAUSE_MS);
        } catch (InterruptedException e) {
            // Go on
        }
    }
}
