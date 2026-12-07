package com.brickforge.game.core;

import java.util.Random;

/**
 * Prosedürel doku atlası: hiçbir hazır görsel kullanılmadan her malzeme için 16x16 piksellik özgün desenler üretir.
 * 256x256 RGBA, 16x16 döşeme.
 */
public final class TextureAtlas {
    public static final int TILE = 16, GRID = 16, SIZE = TILE * GRID;
    public final int[] px = new int[SIZE * SIZE]; // ARGB

    private Random r;

    public TextureAtlas() {
        for (int t = 0; t < Blocks.T_COUNT; t++) {
            r = new Random(1000 + t * 77);
            paint(t);
        }
    }

    public static float u0(int tile) { return (tile % GRID) / (float) GRID; }
    public static float v0(int tile) { return (tile / GRID) / (float) GRID; }

    private void set(int tile, int x, int y, int argb) {
        if (x < 0 || y < 0 || x >= TILE || y >= TILE) return;
        int ox = (tile % GRID) * TILE, oy = (tile / GRID) * TILE;
        px[(oy + y) * SIZE + ox + x] = argb;
    }

    private int get(int tile, int x, int y) {
        int ox = (tile % GRID) * TILE, oy = (tile / GRID) * TILE;
        return px[(oy + (y & 15)) * SIZE + ox + (x & 15)];
    }

    static int rgb(int r, int g, int b) { return 0xff000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    static int argb(int a, int r, int g, int b) { return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    static int clamp(int v) { return v < 0 ? 0 : (v > 255 ? 255 : v); }

    static int shade(int c, float k) {
        return (c & 0xff000000) | (clamp((int) (((c >> 16) & 0xff) * k)) << 16) | (clamp((int) (((c >> 8) & 0xff) * k)) << 8) | clamp((int) ((c & 0xff) * k));
    }

    private void fillNoise(int t, int base, float amt) {
        for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) set(t, x, y, shade(base, 1f + (r.nextFloat() - 0.5f) * amt));
    }

    private void speckle(int t, int col, float chance) {
        for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) if (r.nextFloat() < chance) set(t, x, y, shade(col, 0.9f + r.nextFloat() * 0.2f));
    }

    /** Tuğla deseni: rows sıra, her sıra yarım kaydırmalı; derz rengi mortar. */
    private void bricks(int t, int rows, int brickW, int base, int mortar, float var) {
        int h = TILE / rows;
        for (int row = 0; row < rows; row++) {
            int off = (row % 2) * (brickW / 2);
            for (int bxs = -brickW; bxs < TILE + brickW; bxs += brickW) {
                float k = 1f + (r.nextFloat() - 0.5f) * var;
                int bc = shade(base, k);
                for (int y = row * h; y < row * h + h; y++) for (int x = bxs + off; x < bxs + off + brickW; x++) {
                    if (x < 0 || x >= TILE) continue;
                    boolean joint = y == row * h + h - 1 || x == bxs + off + brickW - 1;
                    int c = joint ? shade(mortar, 0.92f + r.nextFloat() * 0.12f) : shade(bc, 0.92f + r.nextFloat() * 0.14f);
                    // üst kenar ışığı
                    if (!joint && y == row * h) c = shade(c, 1.08f);
                    set(t, x, y, c);
                }
            }
        }
    }

    private void paint(int t) {
        switch (t) {
            case Blocks.T_GRASS_TOP:
                fillNoise(t, rgb(98, 156, 62), 0.22f);
                speckle(t, rgb(70, 125, 45), 0.18f);
                speckle(t, rgb(130, 185, 80), 0.08f);
                break;
            case Blocks.T_GRASS_SIDE:
                paint(Blocks.T_DIRT, t);
                for (int x = 0; x < TILE; x++) {
                    int d = 3 + r.nextInt(3);
                    for (int y = 0; y < d; y++) set(t, x, y, shade(rgb(98, 156, 62), 0.9f + r.nextFloat() * 0.2f));
                    set(t, x, d, shade(rgb(70, 115, 45), 0.95f));
                }
                break;
            case Blocks.T_DIRT: paint(Blocks.T_DIRT, t); break;
            case Blocks.T_CLAY:
                for (int y = 0; y < TILE; y++) {
                    float band = 1f + (float) Math.sin(y * 0.9f + r.nextFloat()) * 0.04f;
                    for (int x = 0; x < TILE; x++) set(t, x, y, shade(rgb(152, 160, 170), band * (0.95f + r.nextFloat() * 0.08f)));
                }
                speckle(t, rgb(128, 134, 146), 0.08f);
                break;
            case Blocks.T_SAND:
                fillNoise(t, rgb(222, 203, 146), 0.12f);
                speckle(t, rgb(200, 178, 120), 0.12f);
                speckle(t, rgb(240, 228, 186), 0.06f);
                break;
            case Blocks.T_STONE: case Blocks.T_STONE_TOP:
                fillNoise(t, rgb(136, 136, 138), 0.14f);
                for (int i = 0; i < 6; i++) {
                    int cx = r.nextInt(16), cy = r.nextInt(16), len = 3 + r.nextInt(5);
                    for (int k = 0; k < len; k++) { set(t, cx, cy, rgb(98, 98, 102)); cx += r.nextInt(3) - 1; cy += r.nextInt(2); }
                }
                speckle(t, rgb(160, 160, 160), 0.06f);
                break;
            case Blocks.T_LOG_SIDE:
                for (int x = 0; x < TILE; x++) {
                    float k = 0.85f + r.nextFloat() * 0.3f;
                    for (int y = 0; y < TILE; y++) set(t, x, y, shade(rgb(104, 74, 44), k * (0.93f + r.nextFloat() * 0.12f)));
                    if (r.nextFloat() < 0.3f) for (int y = 0; y < TILE; y++) set(t, x, y, rgb(72, 50, 30));
                }
                break;
            case Blocks.T_LOG_TOP:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    float d = (float) Math.sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f));
                    int ring = (int) (d * 1.2f) % 2;
                    int c = d > 7f ? rgb(96, 68, 40) : (ring == 0 ? rgb(186, 150, 98) : rgb(160, 124, 78));
                    set(t, x, y, shade(c, 0.95f + r.nextFloat() * 0.1f));
                }
                break;
            case Blocks.T_LEAVES:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    if (r.nextFloat() < 0.16f) { set(t, x, y, 0); continue; }
                    set(t, x, y, shade(rgb(64, 128, 46), 0.75f + r.nextFloat() * 0.45f));
                }
                break;
            case Blocks.T_WATER:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    float w = (float) Math.sin((x + y * 0.6f) * 0.7f) * 0.06f;
                    set(t, x, y, shade(rgb(205, 225, 240), 0.94f + w + r.nextFloat() * 0.04f));
                }
                break;
            case Blocks.T_BEDROCK:
                fillNoise(t, rgb(60, 60, 64), 0.5f);
                break;
            case Blocks.T_FLOWER_R: case Blocks.T_FLOWER_Y:
                clear(t);
                for (int y = 6; y < 16; y++) set(t, 7 + (y > 11 ? 0 : (y % 3 == 0 ? 1 : 0)), y, rgb(60, 120, 40));
                set(t, 6, 11, rgb(70, 135, 45)); set(t, 5, 10, rgb(70, 135, 45)); set(t, 9, 12, rgb(70, 135, 45));
                if (t == Blocks.T_FLOWER_R) {
                    int[][] p = {{6, 3}, {7, 3}, {8, 3}, {5, 4}, {6, 4}, {7, 4}, {8, 4}, {9, 4}, {5, 5}, {6, 5}, {8, 5}, {9, 5}, {6, 6}, {7, 6}, {8, 6}};
                    for (int[] q : p) set(t, q[0], q[1], shade(rgb(214, 44, 36), 0.9f + r.nextFloat() * 0.2f));
                    set(t, 7, 5, rgb(30, 20, 20));
                } else {
                    int[][] p = {{7, 2}, {5, 3}, {9, 3}, {4, 5}, {10, 5}, {5, 7}, {9, 7}, {7, 8}, {6, 3}, {8, 3}, {4, 4}, {10, 4}, {4, 6}, {10, 6}, {6, 8}, {8, 8}};
                    for (int[] q : p) set(t, q[0], q[1], rgb(245, 245, 240));
                    for (int y = 4; y <= 6; y++) for (int x = 6; x <= 8; x++) set(t, x, y, rgb(240, 200, 40));
                }
                break;
            case Blocks.T_TALLGRASS:
                clear(t);
                for (int b = 0; b < 7; b++) {
                    int x = 1 + r.nextInt(14), h = 6 + r.nextInt(9);
                    float lean = (r.nextFloat() - 0.5f) * 0.4f;
                    for (int k = 0; k < h; k++) set(t, Math.round(x + lean * k), 15 - k, shade(rgb(92, 150, 58), 0.8f + k * 0.03f));
                }
                break;
            case Blocks.T_GRAVEL:
                fillNoise(t, rgb(140, 132, 120), 0.12f);
                for (int i = 0; i < 14; i++) {
                    int cx = r.nextInt(16), cy = r.nextInt(16);
                    int c = shade(rgb(165, 158, 146), 0.75f + r.nextFloat() * 0.5f);
                    set(t, cx, cy, c); set(t, cx + 1, cy, c); set(t, cx, cy + 1, shade(c, 0.8f));
                }
                break;
            case Blocks.T_WHITE:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) set(t, x, y, shade(rgb(255, 255, 255), 0.94f + r.nextFloat() * 0.06f));
                break;
            case Blocks.T_KERPIC:
                bricks(t, 2, 16, rgb(184, 152, 106), rgb(150, 120, 84), 0.12f);
                for (int i = 0; i < 18; i++) { // saman lifleri
                    int x = r.nextInt(15), y = r.nextInt(16);
                    int c = rgb(214, 190, 120);
                    set(t, x, y, c); if (r.nextBoolean()) set(t, x + 1, y, c);
                }
                break;
            case Blocks.T_KURU_TUGLA:
                bricks(t, 4, 8, rgb(204, 184, 152), rgb(176, 160, 136), 0.08f);
                break;
            case Blocks.T_PISMIS:
                bricks(t, 4, 8, rgb(170, 70, 44), rgb(214, 206, 190), 0.22f);
                break;
            case Blocks.T_TAS_BLOK:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean j = (x % 8 == 7) || (y % 8 == 7);
                    boolean hi = (x % 8 == 0) || (y % 8 == 0);
                    int c = j ? rgb(110, 108, 104) : (hi ? rgb(178, 174, 166) : rgb(156, 152, 144));
                    set(t, x, y, shade(c, 0.94f + r.nextFloat() * 0.1f));
                }
                break;
            case Blocks.T_BETON:
                fillNoise(t, rgb(172, 172, 166), 0.08f);
                speckle(t, rgb(130, 130, 126), 0.07f);
                speckle(t, rgb(195, 195, 190), 0.05f);
                break;
            case Blocks.T_AHSAP:
                for (int y = 0; y < TILE; y++) {
                    int board = y / 4;
                    float k = 0.9f + ((board * 37) % 7) * 0.03f;
                    for (int x = 0; x < TILE; x++) {
                        int c = y % 4 == 3 ? rgb(120, 84, 48) : shade(rgb(184, 136, 80), k * (0.94f + (float) Math.sin(x * 0.8f + board * 2f) * 0.04f + r.nextFloat() * 0.05f));
                        set(t, x, y, c);
                    }
                }
                for (int b = 0; b < 4; b++) { set(t, 1 + (b % 2) * 13, b * 4 + 1, rgb(90, 80, 70)); }
                break;
            case Blocks.T_CAM:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                    boolean glare = (x + y == 11 || x + y == 12 || x + y == 18) && x > 2 && x < 13;
                    if (edge) set(t, x, y, argb(255, 196, 220, 228));
                    else if (glare) set(t, x, y, argb(170, 255, 255, 255));
                    else set(t, x, y, argb(70, 190, 225, 240));
                }
                break;
            case Blocks.T_DEKOR:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    float d = Math.abs(x - 7.5f) + Math.abs(y - 7.5f);
                    boolean carve = (Math.abs(d - 5f) < 0.8f) || (d < 1.6f);
                    boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                    int c = edge ? rgb(170, 160, 140) : (carve ? rgb(178, 168, 148) : rgb(222, 212, 192));
                    set(t, x, y, shade(c, 0.96f + r.nextFloat() * 0.06f));
                }
                break;
            case Blocks.T_RENKLI:
                bricks(t, 4, 8, rgb(226, 182, 70), rgb(240, 236, 226), 0.1f);
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    int row = y / 4;
                    if (row % 2 == 1 && get(t, x, y) != 0 && (x / 8) % 2 == 0 && y % 4 != 3 && x % 8 != 7)
                        set(t, x, y, shade(rgb(196, 90, 60), 0.94f + r.nextFloat() * 0.1f));
                }
                break;
            case Blocks.T_CATI:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    int row = y / 4, ly = y % 4;
                    int off = (row % 2) * 2;
                    int lx = (x + off) % 4;
                    float k = 0.8f + ly * 0.08f - (lx == 0 ? 0.15f : 0) + (row % 2) * 0.03f;
                    set(t, x, y, shade(rgb(190, 84, 48), k * (0.95f + r.nextFloat() * 0.08f)));
                }
                break;
            case Blocks.T_KAPI:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean frame = x <= 1 || x >= 14 || y <= 1 || y >= 15;
                    boolean panel = (y == 6 || y == 7) && x > 2 && x < 13;
                    int c = frame ? rgb(106, 70, 40) : (panel ? rgb(120, 80, 46) : shade(rgb(150, 100, 58), 0.92f + (x % 4 == 0 ? -0.1f : 0) + r.nextFloat() * 0.08f));
                    set(t, x, y, c);
                }
                set(t, 11, 9, rgb(230, 200, 90)); set(t, 11, 10, rgb(190, 160, 60));
                break;
            case Blocks.T_PENCERE:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean frame = x <= 1 || x >= 14 || y <= 1 || y >= 14 || x == 7 || x == 8 || y == 7 || y == 8;
                    boolean glare = (x + y == 6 || x + y == 7) && x < 7 && y < 7;
                    if (frame) set(t, x, y, shade(rgb(236, 232, 222), 0.95f + r.nextFloat() * 0.05f));
                    else if (glare) set(t, x, y, argb(200, 255, 255, 255));
                    else set(t, x, y, argb(110, 150, 200, 226));
                }
                break;
            case Blocks.T_CIT:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++)
                    set(t, x, y, shade(rgb(156, 116, 72), 0.88f + (float) Math.sin(y * 1.3f + x * 0.2f) * 0.06f + r.nextFloat() * 0.08f));
                break;
            case Blocks.T_SUTUN:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean flute = x % 4 == 0;
                    set(t, x, y, shade(flute ? rgb(196, 190, 176) : rgb(232, 226, 212), 0.96f + r.nextFloat() * 0.05f));
                }
                break;
            case Blocks.T_BETON_BLOK:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean hole = (y >= 4 && y <= 11) && ((x >= 2 && x <= 6) || (x >= 9 && x <= 13));
                    boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                    int c = edge ? rgb(110, 114, 118) : (hole ? rgb(112, 116, 120) : rgb(146, 150, 154));
                    set(t, x, y, shade(c, 0.94f + r.nextFloat() * 0.1f));
                }
                break;
            case Blocks.T_DEPO:
                for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
                    boolean frame = x <= 1 || x >= 14 || y <= 1 || y >= 14;
                    boolean brace = Math.abs(x - y) <= 1;
                    int c = frame || brace ? rgb(120, 84, 46) : shade(rgb(170, 124, 72), 0.9f + (y % 4 == 0 ? -0.08f : 0) + r.nextFloat() * 0.08f);
                    set(t, x, y, c);
                }
                break;
            case Blocks.T_DEPO_TOP:
                paintPlanksTop(t);
                break;
            case Blocks.T_CRACK:
                clear(t);
                // çatlak: alfa değeri, çatlağın hangi kırılma aşamasında görüneceğini belirtir
                for (int k = 0; k < 6; k++) {
                    float cx = 7.5f, cy = 7.5f;
                    float ang = (float) (k * Math.PI / 3 + r.nextFloat() * 0.6f);
                    for (int s = 0; s < 9; s++) {
                        cx += (float) Math.cos(ang); cy += (float) Math.sin(ang);
                        ang += (r.nextFloat() - 0.5f) * 0.8f;
                        int stage = 40 + s * 24;
                        set(t, Math.round(cx), Math.round(cy), argb(255 - Math.min(215, stage), 20, 16, 12));
                    }
                }
                break;
            default:
                fillNoise(t, rgb(255, 0, 255), 0.1f);
        }
    }

    private void paintPlanksTop(int t) {
        for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
            boolean frame = x <= 1 || x >= 14 || y <= 1 || y >= 14;
            int c = frame ? rgb(120, 84, 46) : shade(rgb(176, 130, 76), 0.9f + (x % 5 == 0 ? -0.12f : 0) + r.nextFloat() * 0.08f);
            set(t, x, y, c);
        }
    }

    private void paint(int which, int t) {
        if (which == Blocks.T_DIRT) {
            fillNoise(t, rgb(124, 88, 58), 0.2f);
            speckle(t, rgb(96, 66, 42), 0.14f);
            speckle(t, rgb(150, 112, 78), 0.06f);
            for (int i = 0; i < 3; i++) { int x = r.nextInt(15), y = r.nextInt(15); set(t, x, y, rgb(140, 132, 120)); set(t, x + 1, y, rgb(120, 112, 100)); }
        }
    }

    private void clear(int t) { for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) set(t, x, y, 0); }
}
