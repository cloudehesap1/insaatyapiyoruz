package com.brickforge.game.ui;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.brickforge.game.audio.SoundManager;
import com.brickforge.game.core.Game;
import com.brickforge.game.core.SaveSystem;
import com.brickforge.game.render.GLRenderer;

import java.io.File;
import java.util.Random;

/**
 * Ekranın kökü (UIManager): 3D görünüm, HUD, menüler, ana menü, yükleme ekranı.
 * Yaşam döngüsü, kayıt yuvaları, ayarlar ve ses burada yönetilir.
 */
public final class GameScreen implements GLRenderer.Host, Hud.Callbacks, Menus.Callbacks, MainMenu.Callbacks {
    private final Activity act;
    private final Game game = new Game();
    private final Settings settings;
    private final SoundManager sound;
    private final FrameLayout root;
    private final GameView glView;
    private final Hud hud;
    private final Menus menus;
    private final MainMenu mainMenu;
    private final LinearLayout loadingView;
    private final ProgressBar loadingBar;
    private final TextView loadingText;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private volatile boolean attract = true, paused, busy;
    private volatile float loadProgress = 1f;
    private int slot = -1;
    private boolean running;

    public GameScreen(Activity a) {
        act = a;
        settings = new Settings(a);
        sound = new SoundManager(a);
        root = new FrameLayout(a);
        root.setBackgroundColor(0xff101216);

        glView = new GameView(a, game, this);
        root.addView(glView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        hud = new Hud(a, game, this);
        root.addView(hud, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        menus = new Menus(a, game, this);
        root.addView(menus, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mainMenu = new MainMenu(a, this);
        root.addView(mainMenu, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        loadingView = UiKit.col(a);
        loadingView.setGravity(Gravity.CENTER);
        loadingView.setBackgroundColor(0xee101216);
        loadingView.setClickable(true);
        TextView lt = UiKit.text(a, "BRICKFORGE", 30, UiKit.ACCENT, true);
        loadingText = UiKit.text(a, "Dünya hazırlanıyor...", 14, UiKit.TEXT, false);
        loadingBar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        loadingBar.setMax(1000);
        loadingBar.setProgressTintList(android.content.res.ColorStateList.valueOf(UiKit.ACCENT));
        loadingView.addView(lt);
        loadingView.addView(loadingText, UiKit.lpm(a, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 10));
        loadingView.addView(loadingBar, UiKit.lp(UiKit.dp(a, 320), UiKit.dp(a, 8)));
        root.addView(loadingView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hud.setVisibility(FrameLayout.GONE);
        applySettings();
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) applyRenderScale(); });

        // ana menü arka planı için dünya
        busy = true;
        new Thread(() -> {
            synchronized (game) { game.newGame(new Random().nextInt()); }
            busy = false;
        }, "dunya").start();
        mainMenu.refresh();
    }

    public FrameLayout view() { return root; }

    // ------------------------------------------------------------------ yaşam döngüsü
    public void onResume() {
        glView.onResume();
        sound.resume();
        running = true;
        handler.post(ticker);
    }

    public void onPause() {
        running = false;
        handler.removeCallbacks(ticker);
        if (!attract && slot >= 0) saveSync();
        glView.onPause();
        sound.pause();
        hud.joystick.reset();
    }

    public void onDestroy() { sound.release(); }

    /** Geri tuşu: true = işlendi. */
    public boolean onBack() {
        if (menus.isOpen()) { menus.close(); return true; }
        if (!attract) { openMenu(Menus.TAB_GAME); return true; }
        return false;
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (!attract) {
                hud.refresh();
                boolean save;
                synchronized (game) { save = game.saveRequested; game.saveRequested = false; }
                if (save && slot >= 0) saveAsync(false);
            }
            boolean showLoad = loadProgress < 0.999f || (busy && !attract);
            loadingView.setVisibility(showLoad ? FrameLayout.VISIBLE : FrameLayout.GONE);
            if (showLoad) {
                loadingBar.setProgress((int) (loadProgress * 1000));
                loadingText.setText("Dünya hazırlanıyor... %" + (int) (loadProgress * 100));
            }
            handler.postDelayed(this, 100);
        }
    };

    // ------------------------------------------------------------------ GLRenderer.Host
    @Override public boolean isPaused() { return paused; }
    @Override public boolean isAttract() { return attract; }
    @Override public int quality() { return settings.quality; }
    @Override public void onLoadProgress(float p) { loadProgress = p; }
    @Override public void playSounds(Game g) {
        if (attract || paused) { g.soundCount = 0; sound.silenceLoops(); return; }
        sound.drain(g);
    }
    @Override public void onFrameStats(float fps) { handler.post(() -> hud.setFps(fps)); }

    // ------------------------------------------------------------------ menüler
    @Override public void openMenu(int tab) {
        if (attract) return;
        paused = true;
        hud.joystick.reset();
        synchronized (game) { game.setBreakHeld(false); game.setTouchBreak(false, 0, 0); game.setJoystick(0, 0); }
        glView.inputEnabled = false;
        menus.open(tab);
    }

    @Override public void onMenuClosed() {
        paused = false;
        glView.inputEnabled = true;
    }

    @Override public void saveNow() { saveAsync(true); }

    @Override public void toMainMenu() {
        if (slot >= 0) saveSync();
        menus.setVisibility(FrameLayout.GONE);
        paused = false;
        attract = true;
        glView.inputEnabled = false;
        hud.setVisibility(FrameLayout.GONE);
        mainMenu.setVisibility(FrameLayout.VISIBLE);
        mainMenu.refresh();
    }

    @Override public Settings settings() { return settings; }

    @Override public void applySettings() {
        sound.setMaster(settings.volume / 100f);
        synchronized (game) { game.cam.sensitivity = settings.sensitivity / 100f; }
        applyRenderScale();
    }

    private void applyRenderScale() {
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        float s = settings.quality == 0 ? 0.7f : (settings.quality == 1 ? 0.85f : 1f);
        glView.getHolder().setFixedSize(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
    }

    // ------------------------------------------------------------------ kayıt yuvaları
    private File slotFile(int s) { return new File(act.getFilesDir(), "kayit" + s + ".bfs"); }

    @Override public SaveSystem.Info slotInfo(int s) { return SaveSystem.info(slotFile(s)); }

    @Override public void deleteSlot(int s) {
        if (!slotFile(s).delete()) Log.w("BrickForge", "kayıt silinemedi");
        if (settings.lastSlot == s) { settings.lastSlot = -1; settings.save(); }
        mainMenu.refresh();
    }

    @Override public void newGame(int s) {
        if (busy) return;
        busy = true;
        loadProgress = 0f;
        new Thread(() -> {
            synchronized (game) { game.newGame(new Random().nextInt()); }
            slot = s;
            settings.lastSlot = s; settings.save();
            saveSync();
            busy = false;
            handler.post(this::enterGame);
        }, "yeni-oyun").start();
    }

    @Override public void loadSlot(int s) {
        if (busy) return;
        busy = true;
        loadProgress = 0f;
        new Thread(() -> {
            String err = null;
            try {
                synchronized (game) { SaveSystem.load(game, slotFile(s)); }
            } catch (Exception e) {
                Log.e("BrickForge", "Yükleme hatası", e);
                err = e.getMessage();
            }
            busy = false;
            final String fe = err;
            handler.post(() -> {
                if (fe != null) { loadProgress = 1f; Toast.makeText(act, "Kayıt yüklenemedi: " + fe, Toast.LENGTH_LONG).show(); return; }
                slot = s;
                settings.lastSlot = s; settings.save();
                synchronized (game) { game.msg("Kaldığın yerden devam ediyorsun. Gün " + game.time.day); }
                enterGame();
            });
        }, "yukle").start();
    }

    private void enterGame() {
        attract = false;
        paused = false;
        mainMenu.setVisibility(FrameLayout.GONE);
        hud.setVisibility(FrameLayout.VISIBLE);
        glView.inputEnabled = true;
        applySettings();
        synchronized (game) { game.cam.snap(); }
    }

    private void saveSync() {
        if (slot < 0) return;
        try {
            synchronized (game) { if (game.world != null) SaveSystem.save(game, slotFile(slot)); }
        } catch (Exception e) {
            Log.e("BrickForge", "Kayıt hatası", e);
        }
    }

    private void saveAsync(boolean notify) {
        if (slot < 0) return;
        new Thread(() -> {
            String err = null;
            try {
                synchronized (game) { SaveSystem.save(game, slotFile(slot)); }
            } catch (Exception e) {
                err = e.getMessage();
                Log.e("BrickForge", "Kayıt hatası", e);
            }
            final String fe = err;
            if (notify || fe != null) handler.post(() -> Toast.makeText(act, fe == null ? "Oyun kaydedildi" : "Kaydedilemedi: " + fe, Toast.LENGTH_SHORT).show());
        }, "kaydet").start();
    }
}
