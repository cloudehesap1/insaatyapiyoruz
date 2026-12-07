package com.brickforge.game.core;

/** Voxel DDA ışın izleme (Amanatides–Woo). Hangi bloğa ve hangi yüzeyine bakıldığını bulur. */
public final class VoxelRay {
    // yüz kodları: 0=-X 1=+X 2=-Y 3=+Y 4=-Z 5=+Z
    public static final int[][] FACE_N = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};

    public boolean hit;
    public int x, y, z, face, block;
    public float dist;

    /** filter: 0 = su ve hava hariç her şey, 1 = yalnızca katı bloklar (kamera çarpışması). */
    public boolean cast(World w, float ox, float oy, float oz, float dx, float dy, float dz, float maxDist, int filter) {
        hit = false;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6f) return false;
        dx /= len; dy /= len; dz /= len;
        int ix = GameMath.floor(ox), iy = GameMath.floor(oy), iz = GameMath.floor(oz);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        float tdx = dx != 0 ? Math.abs(1f / dx) : Float.MAX_VALUE;
        float tdy = dy != 0 ? Math.abs(1f / dy) : Float.MAX_VALUE;
        float tdz = dz != 0 ? Math.abs(1f / dz) : Float.MAX_VALUE;
        float tmx = dx != 0 ? ((dx > 0 ? (ix + 1 - ox) : (ox - ix)) * tdx) : Float.MAX_VALUE;
        float tmy = dy != 0 ? ((dy > 0 ? (iy + 1 - oy) : (oy - iy)) * tdy) : Float.MAX_VALUE;
        float tmz = dz != 0 ? ((dz > 0 ? (iz + 1 - oz) : (oz - iz)) * tdz) : Float.MAX_VALUE;
        int lastFace = -1;
        float t = 0;
        for (int step = 0; step < 512 && t <= maxDist; step++) {
            int b = w.get(ix, iy, iz);
            if (step > 0 && accept(b, filter)) {
                hit = true; x = ix; y = iy; z = iz; block = b; dist = t;
                face = lastFace;
                return true;
            }
            if (tmx < tmy && tmx < tmz) { ix += sx; t = tmx; tmx += tdx; lastFace = sx > 0 ? 0 : 1; }
            else if (tmy < tmz) { iy += sy; t = tmy; tmy += tdy; lastFace = sy > 0 ? 2 : 3; }
            else { iz += sz; t = tmz; tmz += tdz; lastFace = sz > 0 ? 4 : 5; }
        }
        return false;
    }

    private static boolean accept(int b, int filter) {
        if (b == Blocks.AIR || b == Blocks.WATER) return false;
        if (filter == 1) return Blocks.SOLID[b] && Blocks.OPAQUE[b];
        return true;
    }

    /** Işın suya çarpıyor mu (kova ile su almak için). */
    public boolean castWater(World w, float ox, float oy, float oz, float dx, float dy, float dz, float maxDist) {
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len; dy /= len; dz /= len;
        for (float t = 0; t < maxDist; t += 0.2f) {
            int bx = GameMath.floor(ox + dx * t), by = GameMath.floor(oy + dy * t), bz = GameMath.floor(oz + dz * t);
            int b = w.get(bx, by, bz);
            if (b == Blocks.WATER) { x = bx; y = by; z = bz; dist = t; return true; }
            if (b != Blocks.AIR && Blocks.SOLID[b]) return false;
        }
        return false;
    }
}
