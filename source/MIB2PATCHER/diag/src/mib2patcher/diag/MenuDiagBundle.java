package mib2patcher.diag;

import java.io.InputStream;

import de.audi.atip.hmi.HMIBundle;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;

/**
 * The MENUDIAG HMI bundle: hands out the MIB2-Patcher screen and the texts of
 * its rows. New class, not part of lsd.jxe.
 *
 * HMIRegistry picks a bundle by screen or text ID / 10000, so this bundle
 * owns screen ID * 10000 and the texts after it. Images and all other texts
 * come from the Settings screen factory, whose screen this one copies.
 */
final class MenuDiagBundle implements HMIBundle {

    private final AbstractScreenFactory factory;
    private final String skin;
    private final int id;

    MenuDiagBundle(AbstractScreenFactory factory, String skin, int id) {
        this.factory = factory;
        this.skin = skin;
        this.id = id;
    }

    public Screen getScreen(int screenId, int terminalId) {
        if (screenId != this.id * 10000) {
            return null;
        }
        return MenuDiag.buildScreen(screenId, terminalId);
    }

    public String getSkin() {
        return this.skin;
    }

    public int getId() {
        return this.id;
    }

    public InputStream getImageInputStream(int imageId) {
        return this.factory.getImageInputStream(imageId);
    }

    public InputStream getImageInputStream(int imageId, int terminalId) {
        return this.factory.getImageInputStream(imageId, terminalId);
    }

    public String getImagePath(int imageId, int terminalId) {
        return this.factory.getImagePath(imageId, terminalId);
    }

    public String getText(int textId) {
        int key = textId - this.id * 10000;
        if (MenuDiag.isOwnTextKey(key)) {
            String text = MenuDiag.text(key);
            if (text != null) {
                return text;
            }
        }
        return this.factory.getText(textId);
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        return new Screen[0];
    }

    public Screen getPartialPopup(int popupId, int terminalId) {
        return null;
    }
}
