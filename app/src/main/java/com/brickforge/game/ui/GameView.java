package com.brickforge.game.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.opengl.GLSurfaceView;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import com.brickforge.game.core.Game;
import com.brickforge.game.render.GLRenderer;

/**
 * 3D görünüm ve dokunma: sürükle = kamera döndür, iki parmak = yakınlaştır,
 * kısa dokunma = dokunulan yüzeye blok koy, basılı tut = dokunulan bloğu kır.
 */
@SuppressLint("ViewConstructor")
final class GameView extends GLSurfaceView {
    private final Game game;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final float slop;

    private int p1 = -1, p2 = -1;
    private float lastX, lastY, downX, downY, pinchDist;
    private long downTime;
    private boolean dragging, longPress, pinching;
    boolean inputEnabled = true;

    private final Runnable longPressCheck = new Runnable() {
        @Override public void run() {
            if (p1 != -1 && !dragging && !pinching && inputEnabled) {
                longPress = true;
                synchronized (game) { game.setTouchBreak(true, ndcX(lastX), ndcY(lastY)); }
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            }
        }
    };

    GameView(Context c, Game game, GLRenderer.Host host) {
        super(c);
        this.game = game;
        slop = ViewConfiguration.get(c).getScaledTouchSlop() * 1.2f;
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 8, 24, 0);
        setPreserveEGLContextOnPause(true);
        setRenderer(new GLRenderer(game, host));
        setRenderMode(RENDERMODE_CONTINUOUSLY);
    }

    private float ndcX(float x) { return x / Math.max(1, getWidth()) * 2f - 1f; }
    private float ndcY(float y) { return 1f - y / Math.max(1, getHeight()) * 2f; }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!inputEnabled) return true;
        int a = e.getActionMasked();
        switch (a) {
            case MotionEvent.ACTION_DOWN: {
                p1 = e.getPointerId(0); p2 = -1;
                lastX = downX = e.getX(); lastY = downY = e.getY();
                downTime = System.currentTimeMillis();
                dragging = longPress = pinching = false;
                handler.postDelayed(longPressCheck, 380);
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (p2 == -1 && p1 != -1) {
                    p2 = e.getPointerId(e.getActionIndex());
                    pinching = true;
                    handler.removeCallbacks(longPressCheck);
                    if (longPress) { longPress = false; synchronized (game) { game.setTouchBreak(false, 0, 0); } }
                    pinchDist = dist(e);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                int i1 = e.findPointerIndex(p1);
                if (i1 < 0) break;
                float x = e.getX(i1), y = e.getY(i1);
                if (pinching && p2 != -1) {
                    float d = dist(e);
                    if (pinchDist > 10 && d > 10) synchronized (game) { game.cam.zoom(d / pinchDist); }
                    pinchDist = d;
                } else if (longPress) {
                    synchronized (game) { game.setTouchBreak(true, ndcX(x), ndcY(y)); }
                } else {
                    if (!dragging && Math.hypot(x - downX, y - downY) > slop) { dragging = true; handler.removeCallbacks(longPressCheck); }
                    if (dragging) synchronized (game) { game.cam.rotate(x - lastX, y - lastY); }
                }
                lastX = x; lastY = y;
                break;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int id = e.getPointerId(e.getActionIndex());
                if (id == p2) { p2 = -1; pinching = false; }
                else if (id == p1) {
                    // kalan parmak sürüklemeye devam eder
                    p1 = p2; p2 = -1; pinching = false; dragging = true;
                    int i = e.findPointerIndex(p1);
                    if (i >= 0) { lastX = e.getX(i); lastY = e.getY(i); }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                handler.removeCallbacks(longPressCheck);
                if (longPress) synchronized (game) { game.setTouchBreak(false, 0, 0); }
                else if (a == MotionEvent.ACTION_UP && !dragging && !pinching && System.currentTimeMillis() - downTime < 350) {
                    float nx = ndcX(e.getX()), ny = ndcY(e.getY());
                    synchronized (game) { game.tapWorld(nx, ny); }
                }
                p1 = p2 = -1;
                dragging = longPress = pinching = false;
                break;
            }
        }
        return true;
    }

    private float dist(MotionEvent e) {
        int i1 = e.findPointerIndex(p1), i2 = e.findPointerIndex(p2);
        if (i1 < 0 || i2 < 0) return 0;
        return (float) Math.hypot(e.getX(i1) - e.getX(i2), e.getY(i1) - e.getY(i2));
    }
}
