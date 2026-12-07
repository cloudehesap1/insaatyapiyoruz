package com.brickforge.game.core;

/**
 * Chunk örücü: görünmeyen yüzleri çizmez, köşe başına ortam kapatması (AO) ve gökyüzü görünürlüğü hesaplar.
 * Çıktı köşe biçimi (7 int = 28 bayt):
 *   0..2 konum (float), 3..4 uv (float), 5 normal.xyz + AO (4 bayt), 6 renk.rgb + (gökyüzü/sallanma) (4 bayt)
 */
public final class ChunkMesher {
    public static final int STRIDE_INTS = 7;

    public static final class Buf {
        public int[] data = new int[STRIDE_INTS * 4 * 512];
        public int verts;
        public void reset() { verts = 0; }
        void ensure(int moreVerts) {
            int need = (verts + moreVerts) * STRIDE_INTS;
            if (need > data.length) {
                int[] n = new int[Math.max(need, data.length * 2)];
                System.arraycopy(data, 0, n, 0, verts * STRIDE_INTS);
                data = n;
            }
        }
        public int quads() { return verts / 4; }
    }

    public final Buf opaque = new Buf();
    public final Buf transparent = new Buf();
    public final Buf water = new Buf();
    private World w;

    // yüz köşeleri: [yüz][köşe][xyz]
    private static final float[][][] FACE_V = {
            {{0, 0, 1}, {0, 1, 1}, {0, 1, 0}, {0, 0, 0}}, // -X
            {{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}}, // +X
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}}, // -Y
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}, // +Y
            {{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}}, // -Z
            {{1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 1}}, // +Z
    };
    private static final int[][] N = VoxelRay.FACE_N;
    private static final float[] FACE_SHADE = {0.80f, 0.80f, 0.55f, 1.0f, 0.88f, 0.88f};

    public void build(World world, int cx, int cy, int cz) {
        this.w = world;
        opaque.reset();
        transparent.reset();
        water.reset();
        int x0 = cx * World.CS, y0 = cy * World.CS, z0 = cz * World.CS;
        for (int y = y0; y < y0 + World.CS; y++) for (int z = z0; z < z0 + World.CS; z++) for (int x = x0; x < x0 + World.CS; x++) {
            int b = world.blocks[World.idx(x, y, z)];
            if (b == Blocks.AIR) continue;
            int shape = Blocks.SHAPE[b];
            switch (shape) {
                case Blocks.S_CUBE: cube(b, x, y, z); break;
                case Blocks.S_LIQUID: water(x, y, z); break;
                case Blocks.S_CROSS: cross(b, x, y, z); break;
                default: special(b, shape, x, y, z);
            }
        }
    }

    private boolean opaqueAt(int x, int y, int z) {
        int b = w.get(x, y, z);
        return b != Blocks.AIR && Blocks.OPAQUE[b] && Blocks.SHAPE[b] == Blocks.S_CUBE;
    }

    private boolean faceHidden(int b, int nb) {
        if (nb == Blocks.AIR) return false;
        if (Blocks.OPAQUE[nb] && Blocks.SHAPE[nb] == Blocks.S_CUBE) return true;
        if (nb == b && (b == Blocks.CAM || b == Blocks.LEAVES)) return true;
        return false;
    }

    private float sky(int x, int y, int z) {
        // gökyüzü görünürlüğü: üstte 10 blok içinde opak blok varsa gölgeli (ev içi)
        for (int yy = y; yy < Math.min(World.SY, y + 12); yy++) if (opaqueAt(x, yy, z)) return 0.45f;
        return 1f;
    }

    private void cube(int b, int x, int y, int z) {
        boolean transp = b == Blocks.CAM;
        Buf buf = transp ? transparent : opaque;
        int color = tint(b, x, y, z);
        for (int f = 0; f < 6; f++) {
            int nx = x + N[f][0], ny = y + N[f][1], nz = z + N[f][2];
            int nb = w.get(nx, ny, nz);
            if (faceHidden(b, nb)) continue;
            int tile = f == 3 ? Blocks.TILE_TOP[b] : (f == 2 ? Blocks.TILE_BOTTOM[b] : Blocks.TILE_SIDE[b]);
            float s = sky(nx, ny, nz);
            emitFace(buf, f, x, y, z, tile, color, s, b == Blocks.LEAVES, true);
        }
    }

    private int tint(int b, int x, int y, int z) {
        // hafif blok başına renk farkı: tekdüze görünmesin
        float h = GameMath.hash01(x, y, z);
        float k = 0.94f + h * 0.08f;
        if (b == Blocks.GRASS || b == Blocks.LEAVES || b == Blocks.TALLGRASS) {
            float n = GameMath.hash01(x / 5, 0, z / 5);
            return packColor(k * (0.9f + n * 0.15f), k * (1f - n * 0.05f), k * (0.9f + n * 0.05f));
        }
        if (Blocks.isBuilding(b)) {
            int q = w.quality(x, y, z);
            float qk = q == 0 ? 0.86f : (q == 3 ? 1.04f : 1f);
            return packColor(k * qk, k * qk, k * qk);
        }
        return packColor(k, k, k);
    }

    static int packColor(float r, float g, float b) {
        int ri = GameMath.clamp((int) (r * 255), 0, 255), gi = GameMath.clamp((int) (g * 255), 0, 255), bi = GameMath.clamp((int) (b * 255), 0, 255);
        return ri | (gi << 8) | (bi << 16);
    }

    /** Tam küp yüzü, köşe AO ile. */
    private void emitFace(Buf buf, int f, int x, int y, int z, int tile, int color, float sky, boolean sway, boolean ao) {
        buf.ensure(4);
        float u0 = TextureAtlas.u0(tile), v0 = TextureAtlas.v0(tile), us = 1f / TextureAtlas.GRID;
        float[][] fv = FACE_V[f];
        int[] aoV = new int[4];
        for (int i = 0; i < 4; i++) aoV[i] = ao ? vertexAO(f, x, y, z, fv[i]) : 3;
        // UV: yüze göre
        float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        // AO köşegen düzeltmesi (anizotropi önleme)
        boolean flip = aoV[0] + aoV[2] < aoV[1] + aoV[3];
        int[] order = flip ? new int[]{1, 2, 3, 0} : new int[]{0, 1, 2, 3};
        for (int k = 0; k < 4; k++) {
            int i = order[k];
            float px = x + fv[i][0], py = y + fv[i][1], pz = z + fv[i][2];
            float aoF = (0.45f + aoV[i] * 0.55f / 3f) * FACE_SHADE[f];
            put(buf, px, py, pz, u0 + uv[i][0] * us, v0 + uv[i][1] * us, N[f][0], N[f][1], N[f][2], aoF, color, sky, sway && (f != 2));
        }
    }

    private int vertexAO(int f, int x, int y, int z, float[] corner) {
        int nx = x + N[f][0], ny = y + N[f][1], nz = z + N[f][2];
        // köşenin yönleri (yüz düzlemindeki iki eksen)
        int ax = corner[0] > 0.5f ? 1 : -1, ay = corner[1] > 0.5f ? 1 : -1, az = corner[2] > 0.5f ? 1 : -1;
        int s1x, s1y, s1z, s2x, s2y, s2z;
        if (N[f][0] != 0) { s1x = 0; s1y = ay; s1z = 0; s2x = 0; s2y = 0; s2z = az; }
        else if (N[f][1] != 0) { s1x = ax; s1y = 0; s1z = 0; s2x = 0; s2y = 0; s2z = az; }
        else { s1x = ax; s1y = 0; s1z = 0; s2x = 0; s2y = ay; s2z = 0; }
        boolean side1 = opaqueAt(nx + s1x, ny + s1y, nz + s1z);
        boolean side2 = opaqueAt(nx + s2x, ny + s2y, nz + s2z);
        boolean c = opaqueAt(nx + s1x + s2x, ny + s1y + s2y, nz + s1z + s2z);
        if (side1 && side2) return 0;
        return 3 - ((side1 ? 1 : 0) + (side2 ? 1 : 0) + (c ? 1 : 0));
    }

    private void put(Buf buf, float x, float y, float z, float u, float v, float nx, float ny, float nz, float ao, int color, float sky, boolean sway) {
        int o = buf.verts * STRIDE_INTS;
        int[] d = buf.data;
        d[o] = Float.floatToRawIntBits(x);
        d[o + 1] = Float.floatToRawIntBits(y);
        d[o + 2] = Float.floatToRawIntBits(z);
        d[o + 3] = Float.floatToRawIntBits(u);
        d[o + 4] = Float.floatToRawIntBits(v);
        int bnx = GameMath.clamp(Math.round((nx * 0.5f + 0.5f) * 255), 0, 255);
        int bny = GameMath.clamp(Math.round((ny * 0.5f + 0.5f) * 255), 0, 255);
        int bnz = GameMath.clamp(Math.round((nz * 0.5f + 0.5f) * 255), 0, 255);
        int bao = GameMath.clamp(Math.round(ao * 255), 0, 255);
        d[o + 5] = bnx | (bny << 8) | (bnz << 16) | (bao << 24);
        int a = GameMath.clamp(Math.round(sky * 127), 0, 127) + (sway ? 128 : 0);
        d[o + 6] = (color & 0xffffff) | (a << 24);
        buf.verts++;
    }

    private void water(int x, int y, int z) {
        int above = w.get(x, y + 1, z);
        float top = above == Blocks.WATER ? 1f : 0.88f;
        int color = packColor(1, 1, 1);
        for (int f = 0; f < 6; f++) {
            if (f == 2) continue;
            int nb = w.get(x + N[f][0], y + N[f][1], z + N[f][2]);
            if (nb == Blocks.WATER) continue;
            if (f != 3 && nb != Blocks.AIR && Blocks.OPAQUE[nb]) continue;
            if (f == 3 && above != Blocks.AIR && Blocks.OPAQUE[above]) continue;
            water.ensure(4);
            float[][] fv = FACE_V[f];
            float u0 = TextureAtlas.u0(Blocks.T_WATER), v0 = TextureAtlas.v0(Blocks.T_WATER), us = 1f / TextureAtlas.GRID;
            float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
            for (int i = 0; i < 4; i++) {
                float py = fv[i][1] > 0.5f ? top : 0f;
                put(water, x + fv[i][0], y + py, z + fv[i][2], u0 + uv[i][0] * us, v0 + uv[i][1] * us, N[f][0], N[f][1], N[f][2], 1f, color, 1f, true);
            }
        }
    }

    private void cross(int b, int x, int y, int z) {
        int tile = Blocks.TILE_SIDE[b];
        int color = tint(b, x, y, z);
        float u0 = TextureAtlas.u0(tile), v0 = TextureAtlas.v0(tile), us = 1f / TextureAtlas.GRID;
        float j = (GameMath.hash01(x, y + 3, z) - 0.5f) * 0.3f, k = (GameMath.hash01(z, y, x) - 0.5f) * 0.3f;
        float hgt = b == Blocks.TALLGRASS ? 0.75f + GameMath.hash01(x, 1, z) * 0.35f : 0.9f;
        float[][] quads = {
                {0.15f, 0.15f, 0.85f, 0.85f}, {0.85f, 0.85f, 0.15f, 0.15f},
                {0.15f, 0.85f, 0.85f, 0.15f}, {0.85f, 0.15f, 0.15f, 0.85f}};
        float sky = sky(x, y + 1, z);
        for (float[] q : quads) {
            opaque.ensure(4);
            float ax = x + q[0] + j, az = z + q[1] + k, bx = x + q[2] + j, bz = z + q[3] + k;
            float nx = (bz - az), nz = -(bx - ax);
            float nl = (float) Math.sqrt(nx * nx + nz * nz);
            nx /= nl; nz /= nl;
            // yukarı doğru normal: bitkiler daha aydınlık görünsün
            put(opaque, ax, y, az, u0, v0 + us, nx * 0.3f, 0.95f, nz * 0.3f, 0.8f, color, sky, false);
            put(opaque, ax, y + hgt, az, u0, v0, nx * 0.3f, 0.95f, nz * 0.3f, 1f, color, sky, true);
            put(opaque, bx, y + hgt, bz, u0 + us, v0, nx * 0.3f, 0.95f, nz * 0.3f, 1f, color, sky, true);
            put(opaque, bx, y, bz, u0 + us, v0 + us, nx * 0.3f, 0.95f, nz * 0.3f, 0.8f, color, sky, false);
        }
    }

    // ---------------------------------------------------------------- özel şekiller
    private void special(int b, int shape, int x, int y, int z) {
        int m = w.getMeta(x, y, z);
        int rot = m & World.META_ROT;
        int color = tint(b, x, y, z);
        int tile = Blocks.TILE_SIDE[b];
        float sky = sky(x, y + 1, z);
        Buf buf = (b == Blocks.PENCERE) ? transparent : opaque;
        switch (shape) {
            case Blocks.S_SLAB:
                box(buf, x, y, z, 0, 0, 0, 1, 0.5f, 1, tile, tile, color, sky);
                break;
            case Blocks.S_COLUMN:
                box(buf, x, y, z, 0.08f, 0, 0.08f, 0.92f, 0.14f, 0.92f, tile, tile, color, sky);
                box(buf, x, y, z, 0.2f, 0.14f, 0.2f, 0.8f, 0.86f, 0.8f, tile, tile, color, sky);
                box(buf, x, y, z, 0.08f, 0.86f, 0.08f, 0.92f, 1f, 0.92f, tile, tile, color, sky);
                break;
            case Blocks.S_STAIRS: {
                box(buf, x, y, z, 0, 0, 0, 1, 0.5f, 1, tile, tile, color, sky);
                float[] r = World.halfRect(rot);
                box(buf, x, y, z, r[0], 0.5f, r[1], r[2], 1f, r[3], tile, tile, color, sky);
                break;
            }
            case Blocks.S_ROOF:
                roof(b, x, y, z, rot, color, sky);
                break;
            case Blocks.S_DOOR: {
                boolean open = (m & World.META_OPEN) != 0;
                int r = open ? (rot + 1) & 3 : rot;
                float t = 0.16f;
                // menteşe aynı köşede kalsın
                if ((r & 1) == 0) box(buf, x, y, z, 0.02f, 0, r == 0 ? 0 : 1 - t, 0.98f, 1f, r == 0 ? t : 1, Blocks.T_KAPI, Blocks.T_CIT, color, sky);
                else box(buf, x, y, z, r == 1 ? 0 : 1 - t, 0, 0.02f, r == 1 ? t : 1, 1f, 0.98f, Blocks.T_KAPI, Blocks.T_CIT, color, sky);
                break;
            }
            case Blocks.S_PANE:
                if ((rot & 1) == 0) box(buf, x, y, z, 0, 0, 0.42f, 1, 1, 0.58f, Blocks.T_PENCERE, Blocks.T_CIT, color, sky);
                else box(buf, x, y, z, 0.42f, 0, 0, 0.58f, 1, 1, Blocks.T_PENCERE, Blocks.T_CIT, color, sky);
                break;
            case Blocks.S_FENCE: {
                box(buf, x, y, z, 0.37f, 0, 0.37f, 0.63f, 1.1f, 0.63f, tile, tile, color, sky);
                int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : dirs) {
                    int nb = w.get(x + d[0], y, z + d[1]);
                    boolean conn = nb == Blocks.CIT || (nb != Blocks.AIR && Blocks.OPAQUE[nb] && Blocks.SHAPE[nb] == Blocks.S_CUBE);
                    if (!conn) continue;
                    float ax = d[0] > 0 ? 0.63f : (d[0] < 0 ? 0 : 0.43f), bx = d[0] > 0 ? 1 : (d[0] < 0 ? 0.37f : 0.57f);
                    float az = d[1] > 0 ? 0.63f : (d[1] < 0 ? 0 : 0.43f), bz = d[1] > 0 ? 1 : (d[1] < 0 ? 0.37f : 0.57f);
                    box(buf, x, y, z, ax, 0.35f, az, bx, 0.5f, bz, tile, tile, color, sky);
                    box(buf, x, y, z, ax, 0.72f, az, bx, 0.87f, bz, tile, tile, color, sky);
                }
                break;
            }
            default:
                box(buf, x, y, z, 0, 0, 0, 1, 1, 1, tile, tile, color, sky);
        }
    }

    /** Eksen hizalı kutu; dokular kutunun boyutuna göre ölçeklenir (gerilmez). */
    private void box(Buf buf, int x, int y, int z, float ax, float ay, float az, float bx, float by, float bz, int tileSide, int tileEdge, int color, float sky) {
        float[] lo = {ax, ay, az}, hi = {bx, by, bz};
        for (int f = 0; f < 6; f++) {
            buf.ensure(4);
            float[][] fv = FACE_V[f];
            // büyük yüzler ana dokuyu, ince kenarlar kenar dokusunu kullanır
            float w0, h0;
            int axis = f / 2;
            int ua = axis == 0 ? 2 : 0, va = axis == 1 ? 2 : 1;
            w0 = hi[ua] - lo[ua]; h0 = hi[va] - lo[va];
            int tile = (w0 < 0.3f || h0 < 0.3f) && tileEdge != tileSide && axis != 1 ? tileEdge : tileSide;
            if (axis == 1 && tileSide == Blocks.T_KAPI) tile = Blocks.T_CIT;
            if (axis == 1 && tileSide == Blocks.T_PENCERE) tile = Blocks.T_CIT;
            float u0 = TextureAtlas.u0(tile), v0 = TextureAtlas.v0(tile), us = 1f / TextureAtlas.GRID;
            for (int i = 0; i < 4; i++) {
                float px = fv[i][0] > 0.5f ? hi[0] : lo[0];
                float py = fv[i][1] > 0.5f ? hi[1] : lo[1];
                float pz = fv[i][2] > 0.5f ? hi[2] : lo[2];
                float[] p = {px, py, pz};
                float uu = p[ua], vv = 1f - p[va];
                if (f == 0 || f == 5) uu = 1f - uu; // ayna düzeltmesi
                put(buf, x + px, y + py, z + pz, u0 + GameMath.clamp(uu, 0, 1) * us, v0 + GameMath.clamp(vv, 0, 1) * us,
                        N[f][0], N[f][1], N[f][2], FACE_SHADE[f] * 0.95f, color, sky, false);
            }
        }
    }

    /** Eğimli çatı kiremidi. rot: alçak kenarın baktığı yön (0=+z,1=+x,2=-z,3=-x). */
    private void roof(int b, int x, int y, int z, int rot, int color, float sky) {
        // yerel koordinatta (alçak kenar +z): köşeler
        float[][] pts = {
                {0, 0, 1}, {1, 0, 1},     // alçak kenar (ön alt)
                {0, 1, 0}, {1, 1, 0},     // yüksek kenar (arka üst)
                {0, 0, 0}, {1, 0, 0}};    // arka alt
        float[][] tp = new float[6][];
        for (int i = 0; i < 6; i++) tp[i] = rotY(pts[i], rot);
        int tile = Blocks.TILE_TOP[b], under = Blocks.TILE_BOTTOM[b];
        float sl = (float) Math.sqrt(0.5);
        float[] nSlope = rotY(new float[]{0, sl, sl}, rot, true);
        float[] nBack = rotY(new float[]{0, 0, -1}, rot, true);
        float[] nL = rotY(new float[]{-1, 0, 0}, rot, true), nR = rotY(new float[]{1, 0, 0}, rot, true);
        // eğimli üst yüz: alçak sol, yüksek sol, yüksek sağ, alçak sağ
        quad(opaque, x, y, z, tp[0], tp[2], tp[3], tp[1], nSlope, tile, color, sky, 1f);
        // arka dik yüz
        if (!opaqueAt(x + Math.round(nBack[0]), y, z + Math.round(nBack[2])))
            quad(opaque, x, y, z, tp[5], tp[3], tp[2], tp[4], nBack, under, color, sky, 0.85f);
        // alt yüz
        if (!opaqueAt(x, y - 1, z)) quad(opaque, x, y, z, tp[4], tp[0], tp[1], tp[5], new float[]{0, -1, 0}, under, color, sky, 0.55f);
        // yan üçgenler (dejenere dörtgen)
        quad(opaque, x, y, z, tp[0], tp[2], tp[4], tp[4], nL, under, color, sky, 0.8f);
        quad(opaque, x, y, z, tp[5], tp[3], tp[1], tp[1], nR, under, color, sky, 0.8f);
    }

    private static float[] rotY(float[] p, int rot) { return rotY(p, rot, false); }

    /** Hücre merkezi etrafında Y ekseninde 90°*rot döndürür. rot 0 = +z. */
    private static float[] rotY(float[] p, int rot, boolean dir) {
        float x = dir ? p[0] : p[0] - 0.5f, z = dir ? p[2] : p[2] - 0.5f;
        float rx = x, rz = z;
        for (int i = 0; i < rot; i++) { float t = rx; rx = rz; rz = -t; }
        return dir ? new float[]{rx, p[1], rz} : new float[]{rx + 0.5f, p[1], rz + 0.5f};
    }

    private void quad(Buf buf, int x, int y, int z, float[] a, float[] b, float[] c, float[] d, float[] n, int tile, int color, float sky, float shade) {
        buf.ensure(4);
        float u0 = TextureAtlas.u0(tile), v0 = TextureAtlas.v0(tile), us = 1f / TextureAtlas.GRID;
        float[][] p = {a, b, c, d};
        float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        for (int i = 0; i < 4; i++)
            put(buf, x + p[i][0], y + p[i][1], z + p[i][2], u0 + uv[i][0] * us, v0 + uv[i][1] * us, n[0], n[1], n[2], shade, color, sky, false);
    }
}
