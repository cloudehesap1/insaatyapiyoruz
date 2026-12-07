package com.brickforge.game.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.Log;

import com.brickforge.game.core.Game;
import com.brickforge.game.core.Sfx;
import com.brickforge.game.core.SoundSynth;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

/** Ses yöneticisi (AudioManager): sentezlenen sesleri SoundPool ile çalar, ortam döngülerini karıştırır. */
public final class SoundManager {
    private static final int VERSION = 3;
    private final SoundPool pool;
    private final int[] oneShot = new int[Sfx.ONESHOT_COUNT];
    private final int[] loopSound = new int[Sfx.LOOP_COUNT];
    private final int[] loopStream = new int[Sfx.LOOP_COUNT];
    private final float[] loopCur = new float[Sfx.LOOP_COUNT];
    private final boolean[] loaded = new boolean[Sfx.ONESHOT_COUNT + Sfx.LOOP_COUNT];
    private volatile boolean ready;
    private volatile float master = 0.8f;
    private final Random rnd = new Random();
    private int pending;

    public SoundManager(final Context ctx) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(14).setAudioAttributes(attrs).build();
        pool.setOnLoadCompleteListener((sp, sampleId, status) -> {
            synchronized (SoundManager.this) {
                pending--;
                if (pending <= 0) { ready = true; startLoops(); }
            }
        });
        new Thread(() -> prepare(ctx), "ses-sentezi").start();
    }

    private void prepare(Context ctx) {
        try {
            File dir = new File(ctx.getCacheDir(), "sfx" + VERSION);
            if (!dir.exists() && !dir.mkdirs()) Log.w("BrickForge", "ses klasörü oluşturulamadı");
            SoundSynth synth = new SoundSynth();
            synchronized (this) { pending = Sfx.ONESHOT_COUNT + Sfx.LOOP_COUNT; }
            for (int i = 0; i < Sfx.ONESHOT_COUNT; i++) {
                File f = new File(dir, "s" + i + ".wav");
                if (!f.exists()) write(f, SoundSynth.wav(synth.oneShot(i)));
                oneShot[i] = pool.load(f.getPath(), 1);
            }
            for (int i = 0; i < Sfx.LOOP_COUNT; i++) {
                File f = new File(dir, "l" + i + ".wav");
                if (!f.exists()) write(f, SoundSynth.wav(synth.loop(i)));
                loopSound[i] = pool.load(f.getPath(), 1);
            }
        } catch (Exception e) {
            Log.e("BrickForge", "Ses hazırlanamadı", e);
        }
    }

    private static void write(File f, byte[] data) throws java.io.IOException {
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
    }

    private void startLoops() {
        for (int i = 0; i < Sfx.LOOP_COUNT; i++) loopStream[i] = pool.play(loopSound[i], 0f, 0f, 0, -1, 1f);
    }

    public void setMaster(float v) { master = Math.max(0f, Math.min(1f, v)); }

    /** Oyunun ses kuyruğunu boşaltır (görüntü iş parçacığından, game kilidi altında çağrılır). */
    public void drain(Game g) {
        int n = g.soundCount;
        g.soundCount = 0;
        if (!ready || master <= 0.001f) return;
        for (int i = 0; i < n; i++) {
            int id = g.soundQueue[i];
            if (id < 0 || id >= oneShot.length) continue;
            float v = Math.min(1f, g.soundVol[i]) * master;
            float pitch = 0.92f + rnd.nextFloat() * 0.16f;
            pool.play(oneShot[id], v, v, 1, 0, pitch);
        }
        for (int i = 0; i < Sfx.LOOP_COUNT; i++) {
            float target = g.loopVolume[i] * master * 0.6f;
            loopCur[i] += (target - loopCur[i]) * 0.08f;
            if (loopStream[i] != 0) pool.setVolume(loopStream[i], loopCur[i], loopCur[i]);
        }
    }

    public void silenceLoops() {
        for (int i = 0; i < Sfx.LOOP_COUNT; i++) { loopCur[i] = 0; if (loopStream[i] != 0) pool.setVolume(loopStream[i], 0, 0); }
    }

    public void pause() { pool.autoPause(); }
    public void resume() { pool.autoResume(); }
    public void release() { pool.release(); }
}
