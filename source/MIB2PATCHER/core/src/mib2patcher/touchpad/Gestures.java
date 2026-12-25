/*
 * Ported from PadGestures.java of mib2q-carplay-rgi
 * (https://github.com/luka-dev/mib2q-carplay-rgi).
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

/**
 * The cursor's gestures. New class, not part of lsd.jxe.
 *
 * rgi's single finger pointer, for the A6 C7 touchpad: a separate pad beside
 * the knob that reports one finger as relative steps (TOUCH_PAD_MOVED_REL in
 * map panning mode), where rgi's B9 pad is the top of the knob and reports
 * absolute positions of up to two fingers. What carries over:
 *
 * - Constant linear gain: the same finger travel always moves the cursor the
 *   same distance, with no acceleration, coasting or snapping.
 * - A light filter on one-step tremor, which keeps its remainder so slow
 *   moves are not lost.
 * - Knob press clicks at the cursor, and holding the knob drags: the touch
 *   stays down at the cursor until about 2 mm of finger travel unlocks the
 *   drag, so a press doesn't smear the click.
 *
 * Not from rgi: a one finger scroll, which drags a touch up and down from the
 * cursor while the cursor stays where it is.
 *
 * Left out: two finger swipe and pinch (one finger only), and the pre-press
 * rewind and post-release guard, which undo the finger squish of pressing a
 * knob that is also the pad.
 */
final class Gestures {

    /** Receives touches for CarPlay, in CarPlay window pixels. */
    interface Output {
        void touch(int fingers, int x, int y);
    }

    // Cursor pixels per MOVED_REL step at Normal speed (TOUCHCURSOR 1.0.0, tested in the car)
    private static final double PIXELS_PER_STEP = 2.5;
    // rgi: moves of up to 2.5 pad units (about one step here) are scaled by 0.72
    private static final int MICRO_JITTER_STEPS = 1;
    private static final double MICRO_JITTER_ALPHA = 0.72;
    // rgi: 45 pad units (about 2 mm) of travel unlock a drag while the knob is held
    private static final int KNOB_DRAG_UNLOCK_STEPS = 4;

    // Pixels before the scroll's touch goes down, enough for the phone not to take it as a tap
    private static final int SCROLL_UNLOCK_PIXELS = 15;
    // The scroll's touch stays this far from the window edge, away from the phone's own edge swipes
    private static final int SCROLL_MARGIN = 10;

    private final int width;
    private final int height;
    private final Output output;
    private double speed = 1.0;

    // Sub-pixel cursor position
    private double fx;
    private double fy;
    private int x;
    private int y;

    private boolean knobHeld = false;
    private boolean dragUnlocked = false;
    private int lockTravel = 0;

    private boolean scrolling = false;
    private int scrollTravel = 0;
    private int scrollStartY = 0;
    private int scrollY = 0;

    Gestures(int width, int height, Output output) {
        this.width = width;
        this.height = height;
        this.output = output;
        recenter();
    }

    int x() {
        return this.x;
    }

    int y() {
        return this.y;
    }

    boolean knobHeld() {
        return this.knobHeld;
    }

    /** Cursor speed as a factor of Normal. */
    void setSpeed(double speed) {
        this.speed = speed;
    }

    /** Puts the cursor back in the middle, as rgi does after 10 s without use. */
    void recenter() {
        this.fx = this.width / 2.0;
        this.fy = this.height / 2.0;
        this.x = this.width / 2;
        this.y = this.height / 2;
    }

    /**
     * Moves the cursor by touchpad steps (in screen direction). While the knob
     * is held, moves drag the touch once the click lock is open. Returns true
     * if the cursor moved.
     */
    boolean move(int dx, int dy) {
        if (this.knobHeld && !this.dragUnlocked) {
            this.lockTravel += Math.abs(dx) + Math.abs(dy);
            if (this.lockTravel < KNOB_DRAG_UNLOCK_STEPS) {
                return false;
            }
            this.dragUnlocked = true;
        }
        double gain = PIXELS_PER_STEP * this.speed;
        if (Math.abs(dx) <= MICRO_JITTER_STEPS && Math.abs(dy) <= MICRO_JITTER_STEPS) {
            gain *= MICRO_JITTER_ALPHA;
        }
        this.fx = clip(this.fx + dx * gain, this.width - 1);
        this.fy = clip(this.fy + dy * gain, this.height - 1);
        int newX = (int) Math.round(this.fx);
        int newY = (int) Math.round(this.fy);
        boolean moved = newX != this.x || newY != this.y;
        this.x = newX;
        this.y = newY;
        if (moved && this.knobHeld) {
            this.output.touch(1, this.x, this.y);
        }
        return moved;
    }

    /** Knob pressed: the touch goes down at the cursor, locked until the finger travels. */
    void knobDown() {
        if (this.knobHeld) {
            return;
        }
        scrollEnd();
        this.knobHeld = true;
        this.dragUnlocked = false;
        this.lockTravel = 0;
        this.output.touch(1, this.x, this.y);
    }

    /** Knob released: the touch goes up where it is. */
    void knobUp() {
        if (!this.knobHeld) {
            return;
        }
        this.knobHeld = false;
        this.output.touch(0, this.x, this.y);
    }

    /** A tap: press and release at the cursor. */
    void click() {
        this.output.touch(1, this.x, this.y);
        this.output.touch(0, this.x, this.y);
    }

    /**
     * Scrolls by touchpad steps (in screen direction): a touch at the cursor
     * follows the finger up and down, pixels per step. The cursor doesn't move.
     */
    void scroll(int dy, double pixels) {
        if (this.knobHeld) {
            return;
        }
        this.scrollTravel += dy;
        if (!this.scrolling) {
            if (Math.abs(this.scrollTravel) * pixels < SCROLL_UNLOCK_PIXELS) {
                return;
            }
            // Starts in the middle half of the window, for room in both directions
            this.scrollStartY = Math.max(this.height / 4, Math.min(this.height * 3 / 4, this.y));
            this.scrollY = this.scrollStartY;
            this.scrolling = true;
            this.output.touch(1, this.x, this.scrollY);
        }
        int newY = this.scrollStartY + (int) Math.round(this.scrollTravel * pixels);
        newY = Math.max(SCROLL_MARGIN, Math.min(this.height - 1 - SCROLL_MARGIN, newY));
        if (newY != this.scrollY) {
            this.scrollY = newY;
            this.output.touch(1, this.x, this.scrollY);
        }
    }

    /** The finger left the pad: the scroll's touch goes up where it is. */
    void scrollEnd() {
        this.scrollTravel = 0;
        if (this.scrolling) {
            this.scrolling = false;
            this.output.touch(0, this.x, this.scrollY);
        }
    }

    /** Lets go of a held touch, e.g. when the cursor hides. */
    void cancel() {
        scrollEnd();
        knobUp();
    }

    private static double clip(double value, int max) {
        return value < 0.0 ? 0.0 : (value > max ? max : value);
    }
}
