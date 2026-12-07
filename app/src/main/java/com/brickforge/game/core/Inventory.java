package com.brickforge.game.core;

/** Kalite kademeli envanter + 9 gözlü hızlı erişim çubuğu. */
public final class Inventory {
    public final int[] counts = new int[Items.COUNT * 4];
    public final int[] hotbar = new int[9];
    public int selected = 0;

    public int count(int item, int tier) { return counts[item * 4 + tier]; }

    public int total(int item) {
        int i = item * 4;
        return counts[i] + counts[i + 1] + counts[i + 2] + counts[i + 3];
    }

    public static int defaultTier(int item) { return Items.QUALITY[item] ? 1 : 1; }

    public void add(int item, int tier, int n) {
        if (item <= 0 || item >= Items.COUNT || n <= 0) return;
        if (!Items.QUALITY[item]) tier = 1;
        counts[item * 4 + tier] += n;
        if (Items.KIND[item] != Items.K_TOOL || true) autoHotbar(item);
    }

    public void add(int item, int n) { add(item, 1, n); }

    /** En iyi kaliteden başlayarak tüketir. Tüketilen kalite toplamını (ortalama için) döner, yetersizse -1. */
    public int takeBest(int item, int n) {
        if (total(item) < n) return -1;
        int tierSum = 0;
        for (int t = 3; t >= 0 && n > 0; t--) {
            int i = item * 4 + t;
            int k = Math.min(n, counts[i]);
            counts[i] -= k; n -= k; tierSum += k * t;
        }
        return tierSum;
    }

    /** En düşük kaliteden başlayarak tüketir. */
    public int takeWorst(int item, int n) {
        if (total(item) < n) return -1;
        int tierSum = 0;
        for (int t = 0; t < 4 && n > 0; t++) {
            int i = item * 4 + t;
            int k = Math.min(n, counts[i]);
            counts[i] -= k; n -= k; tierSum += k * t;
        }
        return tierSum;
    }

    public boolean take(int item, int tier, int n) {
        if (!Items.QUALITY[item]) tier = 1;
        int i = item * 4 + tier;
        if (counts[i] < n) return false;
        counts[i] -= n;
        return true;
    }

    /** Mevcut en iyi kademe; yoksa -1. */
    public int bestTier(int item) {
        for (int t = 3; t >= 0; t--) if (counts[item * 4 + t] > 0) return t;
        return -1;
    }

    public int capacityUsed() {
        int s = 0;
        for (int it = 1; it < Items.COUNT; it++) if (Items.countsCapacity(it)) s += total(it);
        return s;
    }

    public int selectedItem() { return hotbar[selected]; }

    /** Yeni alınan eşyayı boş bir hızlı erişim gözüne koyar. */
    public void autoHotbar(int item) {
        for (int h : hotbar) if (h == item) return;
        for (int i = 0; i < hotbar.length; i++) if (hotbar[i] == 0) { hotbar[i] = item; return; }
    }

    /** Biten (sıfıra inen, alet olmayan) eşyaları çubuktan kaldırır. */
    public void cleanHotbar() {
        for (int i = 0; i < hotbar.length; i++) {
            int it = hotbar[i];
            if (it != 0 && !Items.isTool(it) && total(it) <= 0) hotbar[i] = 0;
        }
    }

    public void clear() {
        java.util.Arrays.fill(counts, 0);
        java.util.Arrays.fill(hotbar, 0);
        selected = 0;
    }
}
