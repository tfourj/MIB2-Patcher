/*
 * Ring cursor after the cursor overlay (hook/touch_cursor/cursor_overlay.c) of
 * mib2q-carplay-rgi (https://github.com/luka-dev/mib2q-carplay-rgi).
 *
 * Copyright (c) 2026 LuKa (@LuKa_dev)
 * Copyright (c) 2026 TfourJ
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See LICENSE.
 */
package mib2patcher.touchpad;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.view.IGUIManager;
import de.audi.tghu.hmi.view.HWGManager;
import fi.hybrid.a2dg.Graphics2D;
import fi.hybrid.a2dg.Path;
import fi.hybrid.a2dg.SolidPaint;
import fi.hybrid.hwg.Bitmap;
import fi.hybrid.hwg.Composite;
import mib2patcher.Log;
import mib2patcher.Patcher;

/**
 * Draws the cursor over the CarPlay screen. New class, not part of lsd.jxe.
 *
 * rgi's ring: a hollow white ring, so the target under it stays visible,
 * with a thin dark keyline outside the rim that shows it on white maps. While
 * the knob is held the ring is a little smaller, with a thicker rim and a
 * light fill. rgi's native overlay also animates a coloured glow along the
 * move; here the HMI draws a still ring with the firmware's 2D graphics.
 *
 * As TOUCHCURSOR 1.0.0 did: a screen-sized composite in front of everything
 * in the HWGManager root composite holds the ring texture, and moving the
 * cursor moves the texture and repaints the root window. Only called on the
 * HMI thread, which also paints.
 */
final class Ring {

    // rgi: ring radius 20 px, rim 3.1 px, keyline 1.4 px; pressed 2 px smaller, rim 3.7 px, fill 28 % white
    private static final float RADIUS = 20.0f;
    private static final float RIM = 3.1f;
    private static final float KEYLINE = 1.4f;
    private static final float PRESSED_SHRINK = 2.0f;
    private static final float PRESSED_RIM = 3.7f;
    private static final int RIM_COLOR = 0xFFFFFFFF;
    private static final int KEYLINE_COLOR = 0xC8282828;
    private static final int PRESSED_FILL = 0x47FFFFFF;

    private static final int SIZE = 52;
    private static final int SCREEN_WIDTH = 800;
    private static final int SCREEN_HEIGHT = 480;
    // HWGManager.getTexture format, as WidgetFinderDiag uses it
    private static final int TEXTURE_FORMAT = 3;
    // In front of everything, as for WidgetFinderDiag
    private static final int DEPTH_FRONT = Integer.MIN_VALUE;
    // Graphics2D.RENDERING_QUALITY_BEST: smooth edges
    private static final int QUALITY_BEST = 4610;
    private static final int TERMINAL = 0;

    private HWGManager hwg = null;
    private Composite composite = null;
    private Bitmap texture = null;
    // Native resources, made once
    private Path circle = null;
    private SolidPaint rimPaint = null;
    private SolidPaint keylinePaint = null;
    private SolidPaint fillPaint = null;
    private boolean attached = false;
    private boolean failed = false;
    private boolean drawnPressed = false;
    private int alpha = 255;

    /** Shows the ring with its centre at x, y in screen pixels. */
    void show(int x, int y, boolean pressed, int alpha) {
        if (this.failed) {
            return;
        }
        try {
            if (this.texture == null && !create()) {
                return;
            }
            if (pressed != this.drawnPressed) {
                draw(pressed);
            }
            if (alpha != this.alpha) {
                this.alpha = alpha;
                this.texture.setModulateColor(alpha << 24 | 0xFFFFFF);
            }
            this.texture.setPosition(x - SIZE / 2, y - SIZE / 2);
            if (!this.attached) {
                this.attached = this.hwg.getRootComposite().addDrawable(this.composite, DEPTH_FRONT);
            }
            repaint();
        } catch (Throwable t) {
            fail(t);
        }
    }

    void hide() {
        if (!this.attached || this.failed) {
            return;
        }
        try {
            this.hwg.getRootComposite().removeDrawable(this.composite);
            this.attached = false;
            repaint();
        } catch (Throwable t) {
            fail(t);
        }
    }

    boolean isShowing() {
        return this.attached;
    }

    private static void repaint() {
        IFrameworkAccess framework = Patcher.framework();
        if (framework != null) {
            framework.getHMIService().getRootWindow(TERMINAL).repaint();
        }
    }

    private boolean create() {
        IFrameworkAccess framework = Patcher.framework();
        if (framework == null) {
            return false;
        }
        IGUIManager manager = framework.getHMITerminalRegistry().getTerminal(TERMINAL).getGUIManager();
        if (!(manager instanceof HWGManager)) {
            Log.log("touchpad: no HWGManager to draw the cursor: " + manager);
            this.failed = true;
            return false;
        }
        this.hwg = (HWGManager) manager;
        this.composite = this.hwg.getComposite(SCREEN_WIDTH, SCREEN_HEIGHT);
        this.composite.setPosition(0, 0);
        this.texture = this.hwg.getTexture(TEXTURE_FORMAT, SIZE, SIZE);
        this.composite.addDrawable(this.texture, 0);
        this.circle = new Path(8, 32);
        this.rimPaint = new SolidPaint(RIM_COLOR);
        this.keylinePaint = new SolidPaint(KEYLINE_COLOR);
        this.fillPaint = new SolidPaint(PRESSED_FILL);
        draw(false);
        return true;
    }

    private void draw(boolean pressed) {
        float radius = pressed ? RADIUS - PRESSED_SHRINK : RADIUS;
        float rim = pressed ? PRESSED_RIM : RIM;
        float centre = SIZE / 2.0f;
        Graphics2D g = Graphics2D.getInstance();
        g.getTransform().setIdentity();
        g.bindTarget(this.texture);
        try {
            g.clear(0);
            g.setRenderingQuality(QUALITY_BEST);
            Path circle = this.circle;
            circle.clear();
            if (pressed) {
                circle.appendEllipse(centre, centre, 2 * radius, 2 * radius);
                g.setFill(this.fillPaint);
                g.fillPath(circle);
                circle.clear();
            }
            // The keyline just outside the rim
            float keylineRadius = radius + rim / 2 + KEYLINE / 2;
            circle.appendEllipse(centre, centre, 2 * keylineRadius, 2 * keylineRadius);
            g.setStroke(this.keylinePaint);
            g.setStrokeWidth(KEYLINE);
            g.strokePath(circle);
            circle.clear();
            circle.appendEllipse(centre, centre, 2 * radius, 2 * radius);
            g.setStroke(this.rimPaint);
            g.setStrokeWidth(rim);
            g.strokePath(circle);
        } finally {
            g.releaseTarget();
        }
        this.drawnPressed = pressed;
    }

    private void fail(Throwable t) {
        // Stop drawing for the rest of this HMI run; touches still work
        this.failed = true;
        Log.log("touchpad: drawing the cursor failed", t);
    }
}
