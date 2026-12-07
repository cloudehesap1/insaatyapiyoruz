package com.brickforge.game.core;

import java.util.Random;

/** Gündüz/gece döngüsü ve hava durumu (güneşli, bulutlu, yağmurlu). */
public final class TimeWeather {
    public static final float DAY_SECONDS = 720f; // 12 dakikada bir gün
    public static final int CLEAR = 0, CLOUDY = 1, RAIN = 2;
    public static final String[] WEATHER_NAME = {"Güneşli", "Bulutlu", "Yağmurlu"};

    public float time = 0.30f;   // 0..1 (0.25 = 06:00, 0.5 = öğle)
    public int day = 1;
    public int weather = CLEAR;
    public float weatherTimer = 240f;
    public float rain;           // 0..1 yumuşak geçiş
    public float cloud;          // 0..1
    private final Random rnd = new Random();

    public void update(float dt) {
        time += dt / DAY_SECONDS;
        if (time >= 1f) { time -= 1f; day++; }
        weatherTimer -= dt;
        if (weatherTimer <= 0) {
            float r = rnd.nextFloat();
            weather = r < 0.55f ? CLEAR : (r < 0.82f ? CLOUDY : RAIN);
            weatherTimer = 150f + rnd.nextFloat() * 260f;
        }
        float rt = weather == RAIN ? 1f : 0f;
        float ct = weather == CLEAR ? 0.15f : (weather == CLOUDY ? 0.7f : 1f);
        rain += (rt - rain) * Math.min(1f, dt * 0.25f);
        cloud += (ct - cloud) * Math.min(1f, dt * 0.2f);
    }

    /** Güneşin yüksekliği: -1..1 */
    public float sunHeight() { return (float) Math.sin((time - 0.25f) * Math.PI * 2); }

    public void sunDir(float[] out) {
        float ang = (float) ((time - 0.25f) * Math.PI * 2);
        float x = (float) Math.cos(ang), y = (float) Math.sin(ang);
        // biraz güneye eğik yörünge
        float len = (float) Math.sqrt(x * x + y * y + 0.35f * 0.35f);
        out[0] = x / len; out[1] = y / len; out[2] = 0.35f / len;
    }

    /** 0 (gece) .. 1 (açık öğle) gün ışığı. */
    public float daylight() {
        float s = sunHeight();
        return GameMath.smooth((s + 0.12f) / 0.45f);
    }

    /** Kuruma için güneş etkisi. */
    public float sunFactor() {
        float d = daylight();
        float c = 1f - cloud * 0.55f;
        return Math.max(0.06f, d * c);
    }

    public String clock() {
        int mins = (int) (time * 24 * 60);
        return String.format(java.util.Locale.US, "%02d:%02d", mins / 60, mins % 60);
    }
}
