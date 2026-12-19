package mib2patcher.menu;

import java.io.InputStream;

import de.audi.atip.hmi.HMIBundle;
import de.audi.atip.hmi.view.AbstractScreenFactory;
import de.audi.atip.hmi.view.Screen;

/**
 * The HMI bundle of the menu: hands out its screens and texts. New class, not
 * part of lsd.jxe.
 *
 * HMIRegistry picks a bundle by screen or text ID / 10000, so this bundle owns
 * the IDs from its ID * 10000. Images and all other texts come from the
 * Settings screen factory, whose screen the menu screens copy.
 */
final class MenuBundle implements HMIBundle {

    private final AbstractScreenFactory factory;
    private final String skin;
    private final int id;

    MenuBundle(AbstractScreenFactory factory, String skin, int id) {
        this.factory = factory;
        this.skin = skin;
        this.id = id;
    }

    public Screen getScreen(int screenId, int terminalId) {
        return screenId / 10000 == this.id ? Menu.buildScreen(screenId - this.id * 10000, screenId, terminalId) : null;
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
        String text = Texts.forId(textId);
        return text != null ? text : this.factory.getText(textId);
    }

    public Screen[] getPartialPopupStubs(int terminalId) {
        return new Screen[0];
    }

    public Screen getPartialPopup(int popupId, int terminalId) {
        return null;
    }
}
