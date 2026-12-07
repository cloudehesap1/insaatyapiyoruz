package com.brickforge.game.core;

import java.util.Random;

/** Havuzlanmış parçacık sistemi (toz, kırıntı, çamur, ateş, duman, yağmur, su). Bellek tahsisi yapmaz. */
public final class Particles {
    public static final int MAX = 2600;
    public static final int P_CHIP = 0, P_DUST = 1, P_FIRE = 2, P_SMOKE = 3, P_RAIN = 4, P_SPLASH = 5, P_SPARK = 6, P_MUD = 7, P_LEAF = 8;

    public final float[] px = new float[MAX], py = new float[MAX], pz = new float[MAX];
    public final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX];
    public final float[] life = new float[MAX], maxLife = new float[MAX], size = new float[MAX];
    public final float[] r = new float[MAX], g = new float[MAX], b = new float[MAX], a = new float[MAX];
    public final int[] type = new int[MAX];
    public int count;
    public float budget = 1f; // grafik ayarına göre çarpan
    private final Random rnd = new Random(7);
    private World world;

    public void setWorld(World w) { world = w; }

    public float rf() { return rnd.nextFloat(); }

    public void spawn(int t, float x, float y, float z, float vx0, float vy0, float vz0, float lifeS, float sz, int argb) {
        if (count >= MAX) return;
        int i = count++;
        type[i] = t; px[i] = x; py[i] = y; pz[i] = z; vx[i] = vx0; vy[i] = vy0; vz[i] = vz0;
        life[i] = lifeS; maxLife[i] = lifeS; size[i] = sz;
        r[i] = ((argb >> 16) & 0xff) / 255f; g[i] = ((argb >> 8) & 0xff) / 255f; b[i] = (argb & 0xff) / 255f;
        a[i] = ((argb >>> 24) & 0xff) / 255f;
    }

    private int vary(int argb, float amt) {
        float k = 1f + (rnd.nextFloat() - 0.5f) * amt;
        int rr = GameMath.clamp((int) (((argb >> 16) & 0xff) * k), 0, 255);
        int gg = GameMath.clamp((int) (((argb >> 8) & 0xff) * k), 0, 255);
        int bb = GameMath.clamp((int) ((argb & 0xff) * k), 0, 255);
        return (argb & 0xff000000) | (rr << 16) | (gg << 8) | bb;
    }

    /** Blok kırılırken/vurulurken malzemeye özgü efekt. full=true tamamen kırıldı. */
    public void blockBurst(int block, float cx, float cy, float cz, boolean full) {
        int col = Blocks.COLOR[block];
        int mat = Blocks.MATERIAL[block];
        int n = (int) ((full ? 22 : 6) * budget);
        for (int k = 0; k < n; k++) {
            float ox = (rnd.nextFloat() - 0.5f) * 0.9f, oy = (rnd.nextFloat() - 0.5f) * 0.9f, oz = (rnd.nextFloat() - 0.5f) * 0.9f;
            float sp = full ? 3.2f : 2f;
            switch (mat) {
                case Blocks.M_WOOD: // kıymıklar
                    spawn(P_CHIP, cx + ox, cy + oy, cz + oz, ox * sp * 1.4f, 1.5f + rnd.nextFloat() * 2.5f, oz * sp * 1.4f, 0.9f + rnd.nextFloat() * 0.6f, 0.07f + rnd.nextFloat() * 0.05f, vary(col, 0.3f));
                    break;
                case Blocks.M_CONCRETE: // ağır parçalar
                    spawn(P_CHIP, cx + ox, cy + oy, cz + oz, ox * sp, 1f + rnd.nextFloat() * 2f, oz * sp, 1.2f, 0.12f + rnd.nextFloat() * 0.1f, vary(col, 0.25f));
                    break;
                case Blocks.M_GLASS:
                    spawn(P_SPARK, cx + ox, cy + oy, cz + oz, ox * sp * 1.5f, 1f + rnd.nextFloat() * 3f, oz * sp * 1.5f, 0.8f, 0.05f, 0xddddf4ff);
                    break;
                case Blocks.M_PLANT: case Blocks.M_LEAF:
                    spawn(P_LEAF, cx + ox, cy + oy, cz + oz, ox, 0.6f + rnd.nextFloat(), oz, 1.4f, 0.07f, vary(col, 0.3f));
                    break;
                default:
                    spawn(P_CHIP, cx + ox, cy + oy, cz + oz, ox * sp, 1f + rnd.nextFloat() * 2.5f, oz * sp, 0.8f + rnd.nextFloat() * 0.5f, 0.06f + rnd.nextFloat() * 0.07f, vary(col, 0.35f));
            }
        }
        // toz bulutu: tuğla/beton/taş/toprakta
        if (mat != Blocks.M_PLANT && mat != Blocks.M_LEAF && mat != Blocks.M_GLASS) {
            int dn = (int) ((full ? (mat == Blocks.M_CONCRETE ? 14 : 8) : 2) * budget);
            int dc = (col & 0x00ffffff) | 0x99000000;
            for (int k = 0; k < dn; k++)
                spawn(P_DUST, cx + (rnd.nextFloat() - 0.5f), cy + (rnd.nextFloat() - 0.3f) * 0.8f, cz + (rnd.nextFloat() - 0.5f),
                        (rnd.nextFloat() - 0.5f) * 1.2f, 0.3f + rnd.nextFloat() * 0.5f, (rnd.nextFloat() - 0.5f) * 1.2f,
                        1.4f + rnd.nextFloat(), 0.35f + rnd.nextFloat() * 0.3f, lighten(dc));
        }
    }

    private static int lighten(int argb) {
        int rr = Math.min(255, ((argb >> 16) & 0xff) + 50), gg = Math.min(255, ((argb >> 8) & 0xff) + 50), bb = Math.min(255, (argb & 0xff) + 50);
        return (argb & 0xff000000) | (rr << 16) | (gg << 8) | bb;
    }

    public void mudSplash(float x, float y, float z, int argb, int n) {
        n = (int) (n * budget);
        for (int k = 0; k < n; k++)
            spawn(P_MUD, x + (rnd.nextFloat() - 0.5f) * 0.4f, y, z + (rnd.nextFloat() - 0.5f) * 0.4f,
                    (rnd.nextFloat() - 0.5f) * 1.6f, 1f + rnd.nextFloat() * 1.8f, (rnd.nextFloat() - 0.5f) * 1.6f, 0.7f, 0.06f + rnd.nextFloat() * 0.04f, vary(argb, 0.2f));
    }

    public void waterSplash(float x, float y, float z, int n) {
        n = (int) (n * budget);
        for (int k = 0; k < n; k++)
            spawn(P_SPLASH, x + (rnd.nextFloat() - 0.5f) * 0.5f, y, z + (rnd.nextFloat() - 0.5f) * 0.5f,
                    (rnd.nextFloat() - 0.5f) * 1.5f, 1.5f + rnd.nextFloat() * 2f, (rnd.nextFloat() - 0.5f) * 1.5f, 0.6f, 0.05f, 0xcc9fd0f0);
    }

    public void fire(float x, float y, float z, float intensity) {
        if (rnd.nextFloat() > intensity * budget) return;
        float t = rnd.nextFloat();
        int col = t < 0.33f ? 0xffffd040 : (t < 0.66f ? 0xffff8a20 : 0xffff4a10);
        spawn(P_FIRE, x + (rnd.nextFloat() - 0.5f) * 0.6f, y, z + (rnd.nextFloat() - 0.5f) * 0.3f,
                (rnd.nextFloat() - 0.5f) * 0.3f, 0.8f + rnd.nextFloat() * 0.8f, (rnd.nextFloat() - 0.5f) * 0.3f, 0.5f + rnd.nextFloat() * 0.4f, 0.12f + rnd.nextFloat() * 0.1f, col);
    }

    public void smoke(float x, float y, float z, float intensity) {
        if (rnd.nextFloat() > intensity * budget) return;
        float gcol = 0.3f + rnd.nextFloat() * 0.25f;
        int c = (int) (gcol * 255);
        spawn(P_SMOKE, x + (rnd.nextFloat() - 0.5f) * 0.3f, y, z + (rnd.nextFloat() - 0.5f) * 0.3f,
                (rnd.nextFloat() - 0.5f) * 0.4f + 0.3f, 1.0f + rnd.nextFloat() * 0.6f, (rnd.nextFloat() - 0.5f) * 0.4f,
                3f + rnd.nextFloat() * 2f, 0.3f + rnd.nextFloat() * 0.2f, 0x88000000 | (c << 16) | (c << 8) | c);
    }

    public void sparkle(float x, float y, float z, int argb) {
        int n = (int) (8 * budget);
        for (int k = 0; k < n; k++)
            spawn(P_SPARK, x, y, z, (rnd.nextFloat() - 0.5f) * 2f, 1.5f + rnd.nextFloat() * 1.5f, (rnd.nextFloat() - 0.5f) * 2f, 0.6f, 0.06f, argb);
    }

    public void rain(float cx, float cy, float cz, float dt, float strength) {
        int n = (int) (strength * 220 * dt * budget);
        for (int k = 0; k < n; k++) {
            float x = cx + (rnd.nextFloat() - 0.5f) * 36f, z = cz + (rnd.nextFloat() - 0.5f) * 36f;
            spawn(P_RAIN, x, cy + 10f + rnd.nextFloat() * 6f, z, 0.6f, -16f - rnd.nextFloat() * 4f, 0.2f, 1.3f, 0.03f, 0x99b8c8dc);
        }
    }

    public void update(float dt) {
        for (int i = 0; i < count; i++) {
            life[i] -= dt;
            if (life[i] <= 0) { kill(i); i--; continue; }
            int t = type[i];
            switch (t) {
                case P_FIRE: vy[i] += 1.5f * dt; size[i] *= (1f - 0.9f * dt); break;
                case P_SMOKE: vy[i] *= (1f - 0.3f * dt); size[i] += 0.35f * dt; vx[i] += 0.15f * dt; break;
                case P_DUST: vx[i] *= (1 - 1.2f * dt); vz[i] *= (1 - 1.2f * dt); vy[i] *= (1 - 0.8f * dt); size[i] += 0.25f * dt; break;
                case P_LEAF: vy[i] -= 2.5f * dt; vx[i] += (float) Math.sin(life[i] * 6f) * 1.5f * dt; break;
                case P_RAIN: break;
                default: vy[i] -= 16f * dt;
            }
            float nx = px[i] + vx[i] * dt, ny = py[i] + vy[i] * dt, nz = pz[i] + vz[i] * dt;
            if (world != null && (t == P_CHIP || t == P_MUD || t == P_SPLASH || t == P_RAIN || t == P_SPARK || t == P_LEAF)) {
                int bx = GameMath.floor(nx), by = GameMath.floor(ny), bz = GameMath.floor(nz);
                int bl = world.get(bx, by, bz);
                if (bl != Blocks.AIR && (Blocks.SOLID[bl] || bl == Blocks.WATER) && Blocks.OPAQUE[bl] || bl == Blocks.WATER) {
                    if (t == P_RAIN) {
                        if (budget > 0.6f && rnd.nextFloat() < 0.25f) spawn(P_SPLASH, nx, by + 1.02f, nz, (rnd.nextFloat() - 0.5f), 1.2f, (rnd.nextFloat() - 0.5f), 0.25f, 0.035f, 0x99b8c8dc);
                        kill(i); i--; continue;
                    }
                    // zemine çarptı: sek ve yavaşla
                    if (vy[i] < 0 && GameMath.floor(py[i]) > by) { ny = by + 1.01f; vy[i] = -vy[i] * 0.25f; vx[i] *= 0.5f; vz[i] *= 0.5f; }
                    else { vx[i] *= -0.3f; vz[i] *= -0.3f; nx = px[i]; nz = pz[i]; }
                }
            }
            px[i] = nx; py[i] = ny; pz[i] = nz;
        }
    }

    private void kill(int i) {
        int last = --count;
        if (i == last) return;
        px[i] = px[last]; py[i] = py[last]; pz[i] = pz[last];
        vx[i] = vx[last]; vy[i] = vy[last]; vz[i] = vz[last];
        life[i] = life[last]; maxLife[i] = maxLife[last]; size[i] = size[last];
        r[i] = r[last]; g[i] = g[last]; b[i] = b[last]; a[i] = a[last]; type[i] = type[last];
    }

    public void clear() { count = 0; }
}
