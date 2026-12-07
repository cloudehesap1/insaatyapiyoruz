package com.brickforge.game.core;

/** Tohumlu değer gürültüsü (2D/3D) ve fraktal toplam. */
public final class Noise {
    private final int seed;

    public Noise(int seed) { this.seed = seed; }

    private float h(int x, int z) { return GameMath.hash01(x + seed * 31, seed * 17, z - seed * 13); }
    private float h3(int x, int y, int z) { return GameMath.hash01(x + seed * 31, y + seed * 7, z - seed * 13); }

    public float value2(float x, float z) {
        int ix = GameMath.floor(x), iz = GameMath.floor(z);
        float fx = x - ix, fz = z - iz;
        float u = fx * fx * (3 - 2 * fx), v = fz * fz * (3 - 2 * fz);
        float a = h(ix, iz), b = h(ix + 1, iz), c = h(ix, iz + 1), d = h(ix + 1, iz + 1);
        return GameMath.lerp(GameMath.lerp(a, b, u), GameMath.lerp(c, d, u), v);
    }

    public float value3(float x, float y, float z) {
        int ix = GameMath.floor(x), iy = GameMath.floor(y), iz = GameMath.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        float u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy), w = fz * fz * (3 - 2 * fz);
        float x00 = GameMath.lerp(h3(ix, iy, iz), h3(ix + 1, iy, iz), u);
        float x10 = GameMath.lerp(h3(ix, iy + 1, iz), h3(ix + 1, iy + 1, iz), u);
        float x01 = GameMath.lerp(h3(ix, iy, iz + 1), h3(ix + 1, iy, iz + 1), u);
        float x11 = GameMath.lerp(h3(ix, iy + 1, iz + 1), h3(ix + 1, iy + 1, iz + 1), u);
        return GameMath.lerp(GameMath.lerp(x00, x10, v), GameMath.lerp(x01, x11, v), w);
    }

    /** 0..1 aralığında fraktal gürültü. */
    public float fbm2(float x, float z, int octaves) {
        float sum = 0, amp = 1, norm = 0, f = 1;
        for (int i = 0; i < octaves; i++) {
            sum += value2(x * f, z * f) * amp;
            norm += amp;
            amp *= 0.5f;
            f *= 2.03f;
        }
        return sum / norm;
    }
}
