package com.brickforge.game.core;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Yapısal bütünlük: yerleştirilmiş bloklara destek değeri yayar.
 * Doğal zemin sonsuz destektir. Bir blok altındaki bloktan dikey kayıpla (ağırlık), yan bloklardan
 * yatay kayıpla (konsol) destek alır. Destek 0'a inen bloklar çöker. Yalnızca değişikliğin çevresindeki
 * bağlantılı yapı parçası hesaplanır; dünyanın tamamı sürekli hesaplanmaz.
 */
public final class StructuralIntegrity {
    public static final int RADIUS = 18;
    public static final int MAX_NODES = 6000;
    private static final int[][] N6 = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    private final World w;
    private final int[] mark = new int[World.SX * World.SY * World.SZ];
    private int stamp = 1;
    private final float[] value = new float[MAX_NODES];
    private final int[] nodes = new int[MAX_NODES];
    private final int[] localIndex;

    public StructuralIntegrity(World w) {
        this.w = w;
        localIndex = new int[World.SX * World.SY * World.SZ];
    }

    public static float maxSupport(int block, int q) { return Blocks.MAX_SUPPORT[block] * Items.TIER_STRENGTH[q]; }

    private boolean isAnchor(int x, int y, int z) {
        if (y <= 0) return true;
        if (!World.inBounds(x, y, z)) return false;
        int b = w.blocks[World.idx(x, y, z)];
        if (b == Blocks.AIR || !Blocks.SOLID[b]) return false;
        return (w.meta[World.idx(x, y, z)] & World.META_PLACED) == 0;
    }

    private boolean isStructural(int x, int y, int z) {
        if (!World.inBounds(x, y, z)) return false;
        int i = World.idx(x, y, z);
        int b = w.blocks[i];
        return b != Blocks.AIR && Blocks.SOLID[b] && (w.meta[i] & World.META_PLACED) != 0;
    }

    public float support(int x, int y, int z) { return (w.stab[World.idx(x, y, z)] & 0xff) / 16f; }

    /**
     * (cx,cy,cz) etrafındaki yerleştirilmiş blokları yeniden hesaplar ve desteksiz kalanları döndürür
     * (her biri {x,y,z}).
     */
    public List<int[]> recompute(int cx, int cy, int cz) {
        stamp++;
        if (stamp == Integer.MAX_VALUE) { java.util.Arrays.fill(mark, 0); stamp = 1; }
        int count = 0;
        // 1) Değişikliğe komşu yerleştirilmiş bloklardan BFS ile bağlı parçayı topla
        ArrayList<int[]> queue = new ArrayList<>();
        for (int[] d : N6) {
            int x = cx + d[0], y = cy + d[1], z = cz + d[2];
            if (isStructural(x, y, z)) queue.add(new int[]{x, y, z});
        }
        if (isStructural(cx, cy, cz)) queue.add(new int[]{cx, cy, cz});
        int head = 0;
        boolean truncated = false;
        while (head < queue.size()) {
            int[] p = queue.get(head++);
            int i = World.idx(p[0], p[1], p[2]);
            if (mark[i] == stamp) continue;
            if (Math.abs(p[0] - cx) > RADIUS || Math.abs(p[1] - cy) > RADIUS || Math.abs(p[2] - cz) > RADIUS) { truncated = true; continue; }
            if (count >= MAX_NODES) { truncated = true; break; }
            mark[i] = stamp;
            localIndex[i] = count;
            nodes[count] = i;
            value[count] = -1f;
            count++;
            for (int[] d : N6) {
                int x = p[0] + d[0], y = p[1] + d[1], z = p[2] + d[2];
                if (isStructural(x, y, z) && mark[World.idx(x, y, z)] != stamp) queue.add(new int[]{x, y, z});
            }
        }
        if (count == 0) return new ArrayList<>();

        // 2) Tohumlar: doğal zemine değenler ve hesaplama alanı dışında kalan (sabit kabul edilen) komşular
        PriorityQueue<float[]> pq = new PriorityQueue<>((a, b) -> Float.compare(b[0], a[0]));
        for (int k = 0; k < count; k++) {
            int i = nodes[k];
            int x = i % World.SX, z = (i / World.SX) % World.SZ, y = i / (World.SX * World.SZ);
            int b = w.blocks[i];
            int q = (w.meta[i] & World.META_Q_MASK) >> World.META_Q_SHIFT;
            float ms = maxSupport(b, q);
            float best = -1;
            if (isAnchor(x, y - 1, z)) best = ms;
            for (int d = 0; d < 4; d++) {
                int nx = x + N6[d][0], nz = z + N6[d][2];
                if (isAnchor(nx, y, nz)) best = Math.max(best, ms - Blocks.H_LOSS[b]);
                else if (isStructural(nx, y, nz) && mark[World.idx(nx, y, nz)] != stamp)
                    best = Math.max(best, Math.min(ms, support(nx, y, nz)) - Blocks.H_LOSS[b]);
            }
            if (isAnchor(x, y + 1, z)) best = Math.max(best, ms - Blocks.H_LOSS[b] * 1.5f); // tavana asılı
            if (isStructural(x, y - 1, z) && mark[World.idx(x, y - 1, z)] != stamp)
                best = Math.max(best, Math.min(ms, support(x, y - 1, z)) - Blocks.V_LOSS[b]);
            if (best > 0) { value[k] = best; pq.add(new float[]{best, k}); }
        }

        // 3) En büyük destek önce yayılır (Dijkstra benzeri, darboğaz yolu)
        while (!pq.isEmpty()) {
            float[] top = pq.poll();
            int k = (int) top[1];
            if (top[0] < value[k]) continue;
            int i = nodes[k];
            int x = i % World.SX, z = (i / World.SX) % World.SZ, y = i / (World.SX * World.SZ);
            float v = value[k];
            for (int d = 0; d < 6; d++) {
                int nx = x + N6[d][0], ny = y + N6[d][1], nz = z + N6[d][2];
                if (!World.inBounds(nx, ny, nz)) continue;
                int ni = World.idx(nx, ny, nz);
                if (mark[ni] != stamp) continue;
                int nk = localIndex[ni];
                int nb = w.blocks[ni];
                int nq = (w.meta[ni] & World.META_Q_MASK) >> World.META_Q_SHIFT;
                float loss;
                if (d == 4) loss = Blocks.V_LOSS[nb];          // komşu bu bloğun üstünde: dikey aktarım
                else if (d == 5) loss = Blocks.H_LOSS[nb] * 1.5f; // aşağıya asılı
                else loss = Blocks.H_LOSS[nb];
                float nv = Math.min(maxSupport(nb, nq), v) - loss;
                if (nv > value[nk] + 1e-4f) { value[nk] = nv; pq.add(new float[]{nv, nk}); }
            }
        }

        // 4) Sonuçları yaz
        List<int[]> fall = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            int i = nodes[k];
            float v = value[k];
            if (v <= 0.01f) {
                int x = i % World.SX, z = (i / World.SX) % World.SZ, y = i / (World.SX * World.SZ);
                fall.add(new int[]{x, y, z});
                w.stab[i] = 0;
            } else {
                int s = Math.round(v * 16f);
                w.stab[i] = (byte) Math.min(255, Math.max(1, s));
            }
        }
        return fall;
    }

    /** Tüm yerleştirilmiş blokları hesaplar (yükleme sonrası). */
    public void recomputeAll() {
        for (int y = 1; y < World.SY; y += RADIUS) for (int z = 0; z < World.SZ; z += RADIUS) for (int x = 0; x < World.SX; x += RADIUS) {
            // her bölgenin merkezindeki ilk yapı bloğundan başlat
            outer:
            for (int dy = 0; dy < RADIUS && y + dy < World.SY; dy++) for (int dz = 0; dz < RADIUS && z + dz < World.SZ; dz++)
                for (int dx = 0; dx < RADIUS && x + dx < World.SX; dx++) {
                    int xx = x + dx, yy = y + dy, zz = z + dz;
                    if (isStructural(xx, yy, zz) && w.stab[World.idx(xx, yy, zz)] == 0) { recompute(xx, yy, zz); break outer; }
                }
        }
    }
}
