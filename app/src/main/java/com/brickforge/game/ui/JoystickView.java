package com.brickforge.game.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Sol alttaki hareket joystick'i. Parmağın değdiği yerde belirir (yüzen joystick). */
final class JoystickView extends View {
    interface Listener { void onJoystick(float x, float y); }

    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), knob = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float cx, cy, kx, ky, radius;
    private int pointer = -1;
    private boolean active;
    private Listener listener;

    JoystickView(Context c) {
        super(c);
        base.setColor(0x44000000);
        ring.setColor(0x88ffffff);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(UiKit.dp(c, 2));
        knob.setColor(0xccf3efe8);
        radius = UiKit.dp(c, 58);
    }

    void setListener(Listener l) { listener = l; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (!active) { cx = radius * 1.35f; cy = h - radius * 1.35f; kx = cx; ky = cy; }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (pointer != -1) return true;
                int idx = e.getActionIndex();
                pointer = e.getPointerId(idx);
                cx = e.getX(idx); cy = e.getY(idx);
                // kenarlara çok yakınsa içeri al
                cx = Math.max(radius, Math.min(getWidth() - radius, cx));
                cy = Math.max(radius, Math.min(getHeight() - radius, cy));
                kx = cx; ky = cy;
                active = true;
                emit();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int idx = e.findPointerIndex(pointer);
                if (idx < 0) return true;
                float dx = e.getX(idx) - cx, dy = e.getY(idx) - cy;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d > radius) { dx = dx / d * radius; dy = dy / d * radius; }
                kx = cx + dx; ky = cy + dy;
                emit();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL: {
                int idx = e.getActionIndex();
                if (a != MotionEvent.ACTION_CANCEL && e.getPointerId(idx) != pointer) return true;
                pointer = -1;
                active = false;
                cx = radius * 1.35f; cy = getHeight() - radius * 1.35f;
                kx = cx; ky = cy;
                if (listener != null) listener.onJoystick(0, 0);
                invalidate();
                return true;
            }
        }
        return true;
    }

    void reset() {
        pointer = -1; active = false; kx = cx; ky = cy;
        if (listener != null) listener.onJoystick(0, 0);
        invalidate();
    }

    private void emit() {
        if (listener == null) return;
        float x = (kx - cx) / radius, y = -(ky - cy) / radius;
        float l = (float) Math.sqrt(x * x + y * y);
        if (l < 0.12f) { x = 0; y = 0; }
        listener.onJoystick(x, y);
    }

    @Override protected void onDraw(Canvas c) {
        base.setAlpha(active ? 90 : 55);
        c.drawCircle(cx, cy, radius, base);
        ring.setAlpha(active ? 170 : 90);
        c.drawCircle(cx, cy, radius, ring);
        float dx = kx - cx, dy = ky - cy;
        boolean run = Math.sqrt(dx * dx + dy * dy) > radius * 0.92f;
        knob.setColor(run ? 0xeee07a3f : 0xccf3efe8);
        c.drawCircle(kx, ky, radius * 0.42f, knob);
    }
}
