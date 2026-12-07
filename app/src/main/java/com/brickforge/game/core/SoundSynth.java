package com.brickforge.game.core;

import java.util.Random;

/** Bütün oyun seslerini matematiksel olarak sentezler (hazır ses dosyası yok, telif sorunu yok). */
public final class SoundSynth {
    public static final int RATE = 22050;
    private final Random r = new Random(11);

    private float[] buf(float sec) { return new float[(int) (sec * RATE)]; }

    private float env(float t, float attack, float decay) {
        if (t < attack) return t / attack;
        return (float) Math.exp(-(t - attack) / decay);
    }

    private void tone(float[] b, float f0, float f1, float amp, float attack, float decay, int wave) {
        float ph = 0;
        for (int i = 0; i < b.length; i++) {
            float t = i / (float) RATE;
            float f = f0 + (f1 - f0) * (i / (float) b.length);
            ph += f / RATE;
            float s;
            switch (wave) {
                case 1: s = (ph % 1f) * 2f - 1f; break;                  // testere
                case 2: s = (ph % 1f) < 0.5f ? 1f : -1f; break;          // kare
                default: s = (float) Math.sin(ph * Math.PI * 2);
            }
            b[i] += s * amp * env(t, attack, decay);
        }
    }

    /** Filtrelenmiş gürültü: lp 0..1 (küçük = boğuk), hp çıkarma. */
    private void noise(float[] b, float amp, float attack, float decay, float lp, float hp, float start) {
        float y = 0, yl = 0;
        int s0 = (int) (start * RATE);
        for (int i = s0; i < b.length; i++) {
            float t = (i - s0) / (float) RATE;
            float n = r.nextFloat() * 2 - 1;
            y += (n - y) * lp;
            float out = y - yl * hp;
            yl += (y - yl) * 0.05f;
            b[i] += out * amp * env(t, attack, decay);
        }
    }

    private void clicks(float[] b, int n, float amp, float spread, float freq) {
        for (int k = 0; k < n; k++) {
            int s0 = (int) (r.nextFloat() * spread * RATE);
            float f = freq * (0.7f + r.nextFloat() * 0.6f);
            for (int i = 0; i < (int) (0.04f * RATE) && s0 + i < b.length; i++) {
                float t = i / (float) RATE;
                b[s0 + i] += (float) Math.sin(t * f * Math.PI * 2) * amp * (float) Math.exp(-t / 0.008f) * (0.5f + r.nextFloat() * 0.5f);
            }
        }
    }

    private short[] finish(float[] b, float gain) {
        float peak = 0.0001f;
        for (float v : b) peak = Math.max(peak, Math.abs(v));
        float k = gain / peak;
        short[] o = new short[b.length];
        for (int i = 0; i < b.length; i++) {
            float v = b[i] * k;
            // yumuşak sınırlama
            v = (float) Math.tanh(v * 1.2f) / (float) Math.tanh(1.2f);
            o[i] = (short) (GameMath.clamp(v, -1f, 1f) * 32000);
        }
        // tık sesini önlemek için kısa çıkış
        int fade = Math.min(200, o.length / 4);
        for (int i = 0; i < fade; i++) o[o.length - 1 - i] = (short) (o[o.length - 1 - i] * (i / (float) fade));
        return o;
    }

    public short[] oneShot(int id) {
        float[] b;
        switch (id) {
            case Sfx.DIG: b = buf(0.3f); noise(b, 1f, 0.005f, 0.08f, 0.12f, 0, 0); noise(b, 0.5f, 0.002f, 0.04f, 0.5f, 0.5f, 0.02f); tone(b, 110, 60, 0.4f, 0.003f, 0.05f, 0); return finish(b, 0.8f);
            case Sfx.SHOVEL: b = buf(0.35f); noise(b, 0.8f, 0.01f, 0.1f, 0.35f, 0.6f, 0); tone(b, 950, 880, 0.18f, 0.002f, 0.08f, 0); noise(b, 0.6f, 0.005f, 0.07f, 0.1f, 0, 0.08f); return finish(b, 0.7f);
            case Sfx.MUD: b = buf(0.4f); noise(b, 0.7f, 0.02f, 0.12f, 0.07f, 0, 0); tone(b, 190, 70, 0.6f, 0.02f, 0.1f, 0); tone(b, 120, 260, 0.2f, 0.05f, 0.06f, 0); return finish(b, 0.65f);
            case Sfx.MOLD_LIFT: b = buf(0.7f); tone(b, 140, 110, 0.25f, 0.05f, 0.25f, 1); noise(b, 0.4f, 0.1f, 0.15f, 0.08f, 0, 0); tone(b, 300, 90, 0.6f, 0.005f, 0.05f, 0); return finish(b, 0.7f);
            case Sfx.BRICK_PLACE: b = buf(0.18f); tone(b, 230, 180, 0.7f, 0.002f, 0.04f, 0); noise(b, 0.5f, 0.001f, 0.02f, 0.5f, 0.3f, 0); return finish(b, 0.7f);
            case Sfx.BRICK_BREAK: b = buf(0.5f); noise(b, 1f, 0.002f, 0.12f, 0.3f, 0.2f, 0); tone(b, 90, 50, 0.6f, 0.002f, 0.08f, 0); clicks(b, 10, 0.3f, 0.3f, 1800); return finish(b, 0.85f);
            case Sfx.STONE_BREAK: b = buf(0.55f); noise(b, 1f, 0.001f, 0.1f, 0.55f, 0.4f, 0); tone(b, 120, 60, 0.5f, 0.002f, 0.07f, 0); clicks(b, 16, 0.35f, 0.4f, 2600); return finish(b, 0.85f);
            case Sfx.WOOD_BREAK: b = buf(0.45f); noise(b, 0.8f, 0.001f, 0.05f, 0.6f, 0.3f, 0); tone(b, 320, 240, 0.5f, 0.001f, 0.09f, 1); clicks(b, 6, 0.3f, 0.25f, 900); return finish(b, 0.8f);
            case Sfx.CONCRETE_BREAK: b = buf(0.8f); tone(b, 70, 40, 1f, 0.003f, 0.18f, 0); noise(b, 1f, 0.003f, 0.25f, 0.2f, 0.1f, 0); clicks(b, 14, 0.3f, 0.5f, 1500); return finish(b, 0.95f);
            case Sfx.GLASS_BREAK: b = buf(0.7f); for (int i = 0; i < 9; i++) { float[] t = buf(0.7f); tone(t, 2200 + r.nextFloat() * 3000, 2000 + r.nextFloat() * 3000, 0.3f, 0.001f, 0.05f + r.nextFloat() * 0.15f, 0); int off = (int) (r.nextFloat() * 0.25f * RATE); for (int k = 0; k + off < b.length; k++) b[k + off] += t[k]; } noise(b, 0.5f, 0.001f, 0.05f, 0.9f, 0.8f, 0); return finish(b, 0.7f);
            case Sfx.STEP: b = buf(0.1f); noise(b, 1f, 0.003f, 0.025f, 0.15f, 0, 0); return finish(b, 0.35f);
            case Sfx.POUR: b = buf(0.7f); for (int i = 0; i < b.length; i++) { float t = i / (float) RATE; b[i] = 0; } noise(b, 0.6f, 0.06f, 0.3f, 0.45f, 0.7f, 0); for (int i = 0; i < b.length; i++) b[i] *= 0.6f + 0.4f * (float) Math.sin(i / (float) RATE * 2 * Math.PI * 14); tone(b, 500, 300, 0.1f, 0.05f, 0.2f, 0); return finish(b, 0.6f);
            case Sfx.SPLASH: b = buf(0.45f); noise(b, 1f, 0.005f, 0.12f, 0.7f, 0.8f, 0); tone(b, 700, 250, 0.2f, 0.002f, 0.06f, 0); return finish(b, 0.6f);
            case Sfx.PICKUP: b = buf(0.12f); tone(b, 620, 980, 0.6f, 0.003f, 0.05f, 0); return finish(b, 0.4f);
            case Sfx.CLICK: b = buf(0.04f); tone(b, 1400, 1200, 0.6f, 0.001f, 0.008f, 0); return finish(b, 0.35f);
            case Sfx.COIN: b = buf(0.45f); tone(b, 1320, 1320, 0.5f, 0.002f, 0.12f, 0); float[] c2 = buf(0.45f); tone(c2, 1760, 1760, 0.5f, 0.002f, 0.18f, 0); for (int i = (int) (0.07f * RATE); i < b.length; i++) b[i] += c2[i - (int) (0.07f * RATE)]; return finish(b, 0.5f);
            case Sfx.QUEST: { b = buf(1.0f); float[] notes = {523.25f, 659.25f, 783.99f, 1046.5f}; for (int n = 0; n < 4; n++) { float[] t = buf(0.6f); tone(t, notes[n], notes[n], 0.5f, 0.005f, 0.22f, 0); tone(t, notes[n] * 2, notes[n] * 2, 0.12f, 0.005f, 0.1f, 0); int off = (int) (n * 0.11f * RATE); for (int k = 0; k < t.length && k + off < b.length; k++) b[k + off] += t[k]; } return finish(b, 0.6f); }
            case Sfx.HIT_STONE: b = buf(0.15f); tone(b, 1250, 1150, 0.4f, 0.001f, 0.03f, 0); noise(b, 0.6f, 0.001f, 0.025f, 0.6f, 0.4f, 0); return finish(b, 0.55f);
            case Sfx.HAMMER: b = buf(0.14f); tone(b, 520, 480, 0.5f, 0.001f, 0.035f, 0); noise(b, 0.4f, 0.001f, 0.02f, 0.5f, 0.3f, 0); return finish(b, 0.5f);
            case Sfx.THUD: b = buf(0.35f); tone(b, 75, 45, 1f, 0.003f, 0.09f, 0); noise(b, 0.5f, 0.003f, 0.06f, 0.08f, 0, 0); return finish(b, 0.85f);
            case Sfx.CARRY: b = buf(0.3f); clicks(b, 6, 0.8f, 0.22f, 700); return finish(b, 0.5f);
            case Sfx.BIRD: { b = buf(0.7f); for (int k = 0; k < 3; k++) { float[] t = buf(0.12f); tone(t, 2600 + k * 200, 3900 + k * 150, 0.5f, 0.01f, 0.05f, 0); int off = (int) ((k * 0.17f + r.nextFloat() * 0.03f) * RATE); for (int i = 0; i < t.length && i + off < b.length; i++) b[i + off] += t[i]; } return finish(b, 0.25f); }
            case Sfx.FIRE_LIGHT: b = buf(0.7f); noise(b, 1f, 0.25f, 0.2f, 0.25f, 0.3f, 0); clicks(b, 8, 0.25f, 0.6f, 1200); return finish(b, 0.6f);
            case Sfx.ERROR: b = buf(0.16f); tone(b, 180, 170, 0.4f, 0.005f, 0.08f, 2); return finish(b, 0.3f);
            case Sfx.HIT_WOOD: b = buf(0.14f); tone(b, 420, 360, 0.6f, 0.001f, 0.03f, 0); noise(b, 0.3f, 0.001f, 0.015f, 0.4f, 0.2f, 0); return finish(b, 0.55f);
            case Sfx.HIT_EARTH: b = buf(0.14f); noise(b, 1f, 0.002f, 0.04f, 0.12f, 0, 0); tone(b, 100, 70, 0.4f, 0.002f, 0.03f, 0); return finish(b, 0.55f);
            case Sfx.COMPACT: b = buf(0.25f); tone(b, 95, 60, 0.8f, 0.003f, 0.05f, 0); noise(b, 0.6f, 0.01f, 0.07f, 0.07f, 0, 0.02f); return finish(b, 0.65f);
            default: b = buf(0.05f); return finish(b, 0.1f);
        }
    }

    /** Döngüsel ortam sesi (uçları birleştirilmiş, kesintisiz). */
    public short[] loop(int id) {
        float sec = 3f;
        float[] b = buf(sec);
        switch (id) {
            case Sfx.L_WIND: {
                float y = 0, y2 = 0;
                for (int i = 0; i < b.length; i++) {
                    float t = i / (float) RATE;
                    y += ((r.nextFloat() * 2 - 1) - y) * 0.02f;
                    y2 += (y - y2) * 0.05f;
                    b[i] = y2 * (0.6f + 0.4f * (float) Math.sin(t * Math.PI * 2 / sec * 2));
                }
                break;
            }
            case Sfx.L_FIRE: {
                noise(b, 0.6f, 0.01f, 1000f, 0.08f, 0, 0);
                clicks(b, 60, 0.6f, sec, 1600);
                break;
            }
            case Sfx.L_MACHINE: {
                tone(b, 95, 95, 0.5f, 0.01f, 1000f, 1);
                tone(b, 190, 190, 0.25f, 0.01f, 1000f, 0);
                for (int k = 0; k < 6; k++) { int s0 = (int) (k * sec / 6 * RATE); for (int i = 0; i < 1500 && s0 + i < b.length; i++) b[s0 + i] += (float) Math.sin(i * 0.35f) * 0.5f * (float) Math.exp(-i / 300f); }
                noise(b, 0.15f, 0.01f, 1000f, 0.3f, 0.3f, 0);
                break;
            }
            case Sfx.L_ENGINE: {
                float ph = 0;
                for (int i = 0; i < b.length; i++) {
                    ph += 52f / RATE;
                    float p = ph % 1f;
                    b[i] = (p < 0.18f ? 1f : -0.2f) * 0.6f + (float) Math.sin(ph * Math.PI * 4) * 0.3f;
                }
                noise(b, 0.15f, 0.01f, 1000f, 0.15f, 0, 0);
                break;
            }
            case Sfx.L_WATER: {
                noise(b, 0.6f, 0.01f, 1000f, 0.4f, 0.8f, 0);
                for (int i = 0; i < b.length; i++) b[i] *= 0.6f + 0.4f * (float) Math.sin(i / (float) RATE * Math.PI * 2 * 3.1f + Math.sin(i / (float) RATE * 7f));
                break;
            }
            case Sfx.L_RAIN: {
                noise(b, 0.8f, 0.01f, 1000f, 0.8f, 0.9f, 0);
                clicks(b, 120, 0.15f, sec, 3000);
                break;
            }
            default: break;
        }
        // uçları çapraz geçişle birleştir
        int xf = (int) (0.3f * RATE);
        float[] o = new float[b.length - xf];
        for (int i = 0; i < o.length; i++) o[i] = b[i];
        for (int i = 0; i < xf; i++) {
            float k = i / (float) xf;
            o[i] = b[i] * k + b[o.length + i] * (1 - k);
        }
        float peak = 0.0001f;
        for (float v : o) peak = Math.max(peak, Math.abs(v));
        short[] s = new short[o.length];
        for (int i = 0; i < o.length; i++) s[i] = (short) (o[i] / peak * 0.6f * 32000);
        return s;
    }

    /** 16 bit mono WAV baytları. */
    public static byte[] wav(short[] pcm) {
        int dataLen = pcm.length * 2;
        byte[] out = new byte[44 + dataLen];
        writeStr(out, 0, "RIFF"); writeInt(out, 4, 36 + dataLen); writeStr(out, 8, "WAVE");
        writeStr(out, 12, "fmt "); writeInt(out, 16, 16); writeShort(out, 20, 1); writeShort(out, 22, 1);
        writeInt(out, 24, RATE); writeInt(out, 28, RATE * 2); writeShort(out, 32, 2); writeShort(out, 34, 16);
        writeStr(out, 36, "data"); writeInt(out, 40, dataLen);
        for (int i = 0; i < pcm.length; i++) { out[44 + i * 2] = (byte) (pcm[i] & 0xff); out[45 + i * 2] = (byte) ((pcm[i] >> 8) & 0xff); }
        return out;
    }

    private static void writeStr(byte[] b, int o, String s) { for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i); }
    private static void writeInt(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); b[o + 2] = (byte) (v >> 16); b[o + 3] = (byte) (v >> 24); }
    private static void writeShort(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
}
