package mib2patcher.menu;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.IGUIManager;
import de.audi.tghu.hmi.view.DecoratorWidget;
import de.audi.tghu.hmi.view.HWGManager;
import fi.hybrid.a2dg.Graphics2D;
import fi.hybrid.a2dg.Path;
import fi.hybrid.a2dg.SolidPaint;
import fi.hybrid.hwg.Bitmap;
import mib2patcher.Log;
import mib2patcher.Patcher;

/**
 * The grey box with a border behind the overlay's text. New class, not part
 * of lsd.jxe.
 *
 * A DecoratorWidget renders the bitmap getCurrentBitmap() returns into its
 * own composite, in its place among the screen's widgets. This one returns a
 * texture it draws itself with the firmware's 2D graphics, as the touchpad
 * cursor's ring is drawn, instead of a stock bitmap. The texture is made on
 * the first render, so only screens that showed the overlay have one.
 */
final class OverlayPanel extends DecoratorWidget {

    // Opaque, so the box always shows the same over any screen
    private static final int FILL_COLOR = 0xFF2E2E2E;
    private static final int BORDER_COLOR = 0xFFA0A0A0;
    private static final float BORDER_WIDTH = 2.0f;
    private static final float CORNER = 12.0f;
    // Bitmap.RGBA, as the stock nav tooltip frame (NaviMapInfoTextWidget.renderToolTip).
    // Not Bitmap.ALPHA (3): that keeps only the alpha, so the box came out see-through.
    private static final int TEXTURE_FORMAT = 1;
    // Graphics2D.RENDERING_QUALITY_BEST: smooth edges
    private static final int QUALITY_BEST = 4610;
    private static final int TERMINAL = 0;

    private final int panelWidth;
    private final int panelHeight;
    private Bitmap texture = null;
    private boolean failed = false;

    OverlayPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
        this.panelWidth = width;
        this.panelHeight = height;
        // Draw the texture as it is: without a modulate colour the composite keeps an old,
        // see-through one (PromptScreen sets the busy icon's the same way)
        setModulateColor(-1);
    }

    protected Bitmap getCurrentBitmap() {
        if (this.texture == null && !this.failed) {
            try {
                this.texture = draw();
            } catch (Throwable t) {
                this.failed = true;
                Log.log("drawing the overlay box failed", t);
            }
        }
        return this.texture;
    }

    private Bitmap draw() {
        IFrameworkAccess framework = Patcher.framework();
        IGUIManager manager = framework.getHMITerminalRegistry().getTerminal(TERMINAL).getGUIManager();
        if (!(manager instanceof HWGManager)) {
            this.failed = true;
            return null;
        }
        Bitmap bitmap = ((HWGManager) manager).getTexture(TEXTURE_FORMAT, this.panelWidth, this.panelHeight);
        Path box = new Path(10, 40);
        float inset = BORDER_WIDTH / 2;
        box.appendRoundedRectangle(inset, inset, this.panelWidth - BORDER_WIDTH, this.panelHeight - BORDER_WIDTH,
                CORNER, CORNER);
        Graphics2D g = Graphics2D.getInstance();
        g.getTransform().setIdentity();
        g.bindTarget(bitmap);
        try {
            g.clear(0);
            g.setRenderingQuality(QUALITY_BEST);
            g.setFill(new SolidPaint(FILL_COLOR));
            g.setStroke(new SolidPaint(BORDER_COLOR));
            g.setStrokeWidth(BORDER_WIDTH);
            g.fillPath(box);
            g.strokePath(box);
        } finally {
            g.releaseTarget();
        }
        return bitmap;
    }
}
