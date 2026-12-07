package com.brickforge.game.ui;

import android.content.Context;
import android.content.SharedPreferences;

/** Kalıcı ayarlar: grafik kalitesi, ses, kamera hassasiyeti, son kayıt yuvası. */
final class Settings {
    int quality = 1;       // 0 düşük, 1 orta, 2 yüksek
    int volume = 80;       // 0..100
    int sensitivity = 100; // 40..200
    int lastSlot = -1;
    private final SharedPreferences prefs;

    Settings(Context c) {
        prefs = c.getSharedPreferences("ayarlar", Context.MODE_PRIVATE);
        quality = prefs.getInt("kalite", 1);
        volume = prefs.getInt("ses", 80);
        sensitivity = prefs.getInt("hassasiyet", 100);
        lastSlot = prefs.getInt("sonYuva", -1);
    }

    void save() {
        prefs.edit().putInt("kalite", quality).putInt("ses", volume).putInt("hassasiyet", sensitivity).putInt("sonYuva", lastSlot).apply();
    }
}
