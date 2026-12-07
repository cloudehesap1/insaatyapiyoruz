package com.brickforge.game.core;

/**
 * Sabit boyutlu 3D voxel grid. Her hücre 1x1x1 birim. Dünya 16x16x16 chunk'lara bölünür;
 * değişen chunk'lar "kirli" işaretlenir ve yalnızca onlar yeniden örülür.
 */
public final class World {
    public static final int SX = 128, SY = 64, SZ = 128, CS = 16;
    public static final int CX = SX / CS, CY = SY / CS, CZ = SZ / CS;
    public static final int WATER_LEVEL = 19;

    // meta bitleri
    public static final int META_ROT = 0x3, META_PLACED = 0x4, META_OPEN = 0x8, META_Q_SHIFT = 5, META_Q_MASK = 0x60;

    public final byte[] blocks = new byte[SX * SY * SZ];
    public final byte[] meta = new byte[SX * SY * SZ];
    /** Yapısal destek değeri *16 (yalnızca yerleştirilmiş bloklar için anlamlı). */
    public final byte[] stab = new byte[SX * SY * SZ];
    public final boolean[] chunkDirty = new boolean[CX * CY * CZ];
    public final int[] chunkVersion = new int[CX * CY * CZ];

    // Arazi bölgeleri
    public static final String[] ZONE_NAME = {"Başlangıç Arazisi", "Kuzey Tepeleri", "Güney Ovası", "Batı Nehir Kıyısı"};
    public static final int[] ZONE_PRICE = {0, 3000, 6000, 10000};
    public static final int[][] ZONE_RECT = {{40, 40, 88, 88}, {40, 6, 88, 40}, {40, 88, 88, 122}, {6, 20, 40, 108}};
    public final boolean[] zoneOwned = {true, false, false, false};

    public static int idx(int x, int y, int z) { return (y * SZ + z) * SX + x; }
    public static boolean inBounds(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < SX && y < SY && z < SZ; }

    public int get(int x, int y, int z) {
        if (!inBounds(x, y, z)) return y < 0 ? Blocks.BEDROCK : Blocks.AIR;
        return blocks[idx(x, y, z)];
    }

    public int getMeta(int x, int y, int z) {
        if (!inBounds(x, y, z)) return 0;
        return meta[idx(x, y, z)] & 0xff;
    }

    public void setMeta(int x, int y, int z, int m) {
        if (!inBounds(x, y, z)) return;
        meta[idx(x, y, z)] = (byte) m;
        markDirty(x, y, z);
    }

    public boolean isPlaced(int x, int y, int z) { return (getMeta(x, y, z) & META_PLACED) != 0; }
    public int quality(int x, int y, int z) { return (getMeta(x, y, z) & META_Q_MASK) >> META_Q_SHIFT; }

    /** Blok koyar/siler ve ilgili chunk'ları kirli işaretler. */
    public void set(int x, int y, int z, int id, int m) {
        if (!inBounds(x, y, z)) return;
        int i = idx(x, y, z);
        blocks[i] = (byte) id;
        meta[i] = (byte) m;
        if (id == Blocks.AIR) stab[i] = 0;
        markDirty(x, y, z);
    }

    /** Dünya üretimi sırasında hızlı yazım (kirli işaretleme yok). */
    public void setRaw(int x, int y, int z, int id) {
        if (!inBounds(x, y, z)) return;
        blocks[idx(x, y, z)] = (byte) id;
    }

    public void markDirty(int x, int y, int z) {
        int cx = x / CS, cy = y / CS, cz = z / CS;
        dirtyChunk(cx, cy, cz);
        int lx = x % CS, ly = y % CS, lz = z % CS;
        if (lx == 0) dirtyChunk(cx - 1, cy, cz);
        if (lx == CS - 1) dirtyChunk(cx + 1, cy, cz);
        if (ly == 0) dirtyChunk(cx, cy - 1, cz);
        if (ly == CS - 1) dirtyChunk(cx, cy + 1, cz);
        if (lz == 0) dirtyChunk(cx, cy, cz - 1);
        if (lz == CS - 1) dirtyChunk(cx, cy, cz + 1);
    }

    private void dirtyChunk(int cx, int cy, int cz) {
        if (cx < 0 || cy < 0 || cz < 0 || cx >= CX || cy >= CY || cz >= CZ) return;
        int c = (cy * CZ + cz) * CX + cx;
        chunkDirty[c] = true;
        chunkVersion[c]++;
    }

    public void markAllDirty() {
        for (int i = 0; i < chunkDirty.length; i++) { chunkDirty[i] = true; chunkVersion[i]++; }
    }

    public static int chunkIndex(int cx, int cy, int cz) { return (cy * CZ + cz) * CX + cx; }

    /** (x,z) sütunundaki en üst katı bloğun y'si; yoksa -1. */
    public int topSolid(int x, int z) {
        if (x < 0 || z < 0 || x >= SX || z >= SZ) return -1;
        for (int y = SY - 1; y >= 0; y--) {
            int b = blocks[idx(x, y, z)];
            if (b != Blocks.AIR && Blocks.SOLID[b]) return y;
        }
        return -1;
    }

    /** En üstteki görünür blok (harita için; su dahil). */
    public int topVisible(int x, int z) {
        for (int y = SY - 1; y >= 0; y--) {
            int b = blocks[idx(x, y, z)];
            if (b != Blocks.AIR && !Blocks.isPlant(b)) return y;
        }
        return 0;
    }

    public int zoneAt(int x, int z) {
        for (int i = 0; i < ZONE_RECT.length; i++) {
            int[] r = ZONE_RECT[i];
            if (x >= r[0] && x < r[2] && z >= r[1] && z < r[3]) return i;
        }
        return -1;
    }

    public boolean owns(int x, int z) {
        int zn = zoneAt(x, z);
        return zn >= 0 && zoneOwned[zn];
    }

    /**
     * Bir hücrenin çarpışma kutuları (yerel 0..1 koordinatlarında). out'a 6'şar float yazar, kutu sayısını döner.
     */
    public int collisionBoxes(int x, int y, int z, float[] out) {
        int b = get(x, y, z);
        if (b == Blocks.AIR || !Blocks.SOLID[b]) return 0;
        int m = getMeta(x, y, z);
        int rot = m & META_ROT;
        switch (Blocks.SHAPE[b]) {
            case Blocks.S_SLAB:
                box(out, 0, 0, 0, 0, 1, 0.5f, 1); return 1;
            case Blocks.S_COLUMN:
                box(out, 0, 0.18f, 0, 0.18f, 0.82f, 1, 0.82f); return 1;
            case Blocks.S_DOOR:
                if ((m & META_OPEN) != 0) return 0;
                paneBox(out, rot, 0.0f, 0.18f); return 1;
            case Blocks.S_PANE:
                paneBox(out, rot, 0.42f, 0.58f); return 1;
            case Blocks.S_FENCE:
                box(out, 0, 0.3f, 0, 0.3f, 0.7f, 1.4f, 0.7f); return 1;
            case Blocks.S_STAIRS: {
                box(out, 0, 0, 0, 0, 1, 0.5f, 1);
                // yukarı basamak arka yarıda
                float[] r = halfRect(rot);
                box(out, 6, r[0], 0.5f, r[1], r[2], 1f, r[3]);
                return 2;
            }
            default:
                box(out, 0, 0, 0, 0, 1, 1, 1); return 1;
        }
    }

    private static void box(float[] o, int i, float a, float b, float c, float d, float e, float f) {
        o[i] = a; o[i + 1] = b; o[i + 2] = c; o[i + 3] = d; o[i + 4] = e; o[i + 5] = f;
    }

    /** rot: 0=+z yönüne bakar (arka -z), 1=+x, 2=-z, 3=-x. Arka yarının xz dikdörtgeni. */
    public static float[] halfRect(int rot) {
        switch (rot) {
            case 0: return new float[]{0, 0, 1, 0.5f};
            case 1: return new float[]{0, 0, 0.5f, 1};
            case 2: return new float[]{0, 0.5f, 1, 1};
            default: return new float[]{0.5f, 0, 1, 1};
        }
    }

    private static void paneBox(float[] o, int rot, float a, float b) {
        if ((rot & 1) == 0) box(o, 0, 0, 0, a, 1, 1, b);
        else box(o, 0, a, 0, 0, b, 1, 1);
    }
}
