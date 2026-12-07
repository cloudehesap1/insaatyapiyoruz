package com.brickforge.game.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Başlangıç dünyasını üretir: arazi, nehir, gölet, kil ocağı, köy, yollar, köprü, ağaçlar, eski harabe. */
public final class WorldGen {
    public static final int GROUND = 20;
    public static final int SPAWN_X = 64, SPAWN_Z = 67;

    /** Köydeki müşteri evleri (kapı önü teslim noktası). */
    public static final class House {
        public final String owner; public final int doorX, doorZ;
        House(String owner, int doorX, int doorZ) { this.owner = owner; this.doorX = doorX; this.doorZ = doorZ; }
    }

    public final List<House> houses = new ArrayList<>();
    public int marketX = 110, marketZ = 63;
    private final World w;
    private final Noise n1, n2, n3;
    private final Random rnd;

    public WorldGen(World w, int seed) {
        this.w = w;
        n1 = new Noise(seed);
        n2 = new Noise(seed + 101);
        n3 = new Noise(seed + 977);
        rnd = new Random(seed);
    }

    static float riverX(int z) { return 23f + (float) Math.sin(z / 13f) * 4f + (float) Math.sin(z / 5.3f) * 0.8f; }

    static final int POND_X = 51, POND_Z = 77;

    private float flatWeight(int x, int z) {
        // 1 = tamamen düz (başlangıç arazisi ve köy), 0 = doğal
        float a = rectWeight(x, z, 44, 40, 84, 86, 7);
        float b = rectWeight(x, z, 90, 46, 125, 82, 5);
        return Math.max(a, b);
    }

    private static float rectWeight(int x, int z, int x0, int z0, int x1, int z1, int ramp) {
        float dx = Math.max(Math.max(x0 - x, x - x1), 0);
        float dz = Math.max(Math.max(z0 - z, z - z1), 0);
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        return 1f - GameMath.smooth(d / ramp);
    }

    public int heightAt(int x, int z) {
        float base = GROUND + 1.6f + (n1.fbm2(x / 38f, z / 38f, 4) - 0.5f) * 8f;
        if (z < 44) base += (44 - z) * 0.32f * (0.5f + n2.fbm2(x / 20f, z / 20f, 3));
        if (x > 118) base += (x - 118) * 0.5f;
        float f = flatWeight(x, z);
        float h = GameMath.lerp(base, GROUND, f);
        // nehir yatağı
        float dr = Math.abs(x - riverX(z));
        if (dr < 7f) h = Math.min(h, GameMath.lerp(16f, GROUND - 1, GameMath.smooth((dr - 2.5f) / 4.5f)));
        // gölet
        float dp = dist(x, z, POND_X, POND_Z);
        if (dp < 7f) h = Math.min(h, GameMath.lerp(16f, GROUND, GameMath.smooth((dp - 3.2f) / 3.8f)));
        return GameMath.clamp(Math.round(h), 4, World.SY - 8);
    }

    private static float dist(float x, float z, float cx, float cz) {
        return (float) Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
    }

    public void generate() {
        int[] hm = new int[World.SX * World.SZ];
        for (int x = 0; x < World.SX; x++) for (int z = 0; z < World.SZ; z++) hm[z * World.SX + x] = heightAt(x, z);

        for (int x = 0; x < World.SX; x++) {
            for (int z = 0; z < World.SZ; z++) {
                int h = hm[z * World.SX + x];
                float dr = Math.abs(x - riverX(z));
                float dp = dist(x, z, POND_X, POND_Z);
                boolean nearWater = dr < 6.5f || dp < 6.2f;
                boolean clayZone = (dp >= 3.5f && dp < 9.5f && x < POND_X + 2) || (x >= 44 && x <= 49 && z >= 58 && z <= 67)
                        || (dr > 4f && dr < 8f && n3.value2(x / 6f, z / 6f) > 0.6f);
                boolean rocky = z < 34 && n2.fbm2(x / 9f, z / 9f, 3) > 0.58f;
                for (int y = 0; y <= h; y++) {
                    int id;
                    if (y == 0) id = Blocks.BEDROCK;
                    else if (y < h - 3) id = Blocks.STONE;
                    else if (y < h) id = clayZone ? Blocks.CLAY : (nearWater && h <= GROUND ? Blocks.SAND : Blocks.DIRT);
                    else {
                        if (rocky) id = Blocks.STONE;
                        else if (clayZone && !(nearWater && h < GROUND - 1)) id = Blocks.CLAY;
                        else if (nearWater && h <= GROUND) id = Blocks.SAND;
                        else id = Blocks.GRASS;
                    }
                    w.setRaw(x, y, z, id);
                }
                // su
                if (h < World.WATER_LEVEL) for (int y = h + 1; y <= World.WATER_LEVEL; y++) w.setRaw(x, y, z, Blocks.WATER);
            }
        }

        // kil ocağının kenarı için kilin altına da kil
        for (int x = 44; x <= 49; x++) for (int z = 58; z <= 67; z++) for (int y = GROUND - 4; y <= GROUND; y++) w.setRaw(x, y, z, Blocks.CLAY);

        roads(hm);
        bridge();
        village();
        ruin();
        trees(hm);
        rocks(hm);
        plants();
        w.markAllDirty();
    }

    private void roads(int[] hm) {
        // ana yol: merkezden köye
        for (int x = 60; x < 126; x++) for (int dz = -1; dz <= 1; dz++) roadAt(x, 63 + dz);
        // batıya köprüye
        for (int x = 30; x < 60; x++) for (int dz = -1; dz <= 1; dz++) roadAt(x, 63 + dz);
        // kuzey-güney patika
        for (int z = 44; z < 86; z++) roadAt(64, z);
        // araç park alanı
        for (int x = 80; x <= 86; x++) for (int z = 74; z <= 80; z++) roadAt(x, z);
    }

    private void roadAt(int x, int z) {
        if (x < 0 || z < 0 || x >= World.SX || z >= World.SZ) return;
        int y = w.topSolid(x, z);
        if (y < 0) return;
        int b = w.get(x, y, z);
        if (b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.SAND) w.setRaw(x, y, z, Blocks.GRAVEL);
    }

    private void bridge() {
        int y = GROUND;
        for (int x = 12; x <= 34; x++) {
            for (int z = 62; z <= 64; z++) {
                int top = w.topSolid(x, z);
                if (top < y) {
                    w.setRaw(x, y, z, Blocks.AHSAP);
                    w.meta[World.idx(x, y, z)] = (byte) (World.META_PLACED | (1 << World.META_Q_SHIFT));
                    for (int yy = y + 1; yy <= y + 2; yy++) clear(x, yy, z);
                }
            }
            // korkuluk
            for (int z : new int[]{61, 65}) {
                if (w.topSolid(x, z) < y) {
                    placeRaw(x, y + 1, z, Blocks.CIT, 0, 1);
                    placeRaw(x, y, z, Blocks.AHSAP, 0, 1);
                }
            }
            // ayaklar
            if (x % 5 == 0) for (int z : new int[]{62, 64}) for (int yy = y - 1; yy > 0; yy--) {
                if (Blocks.SOLID[w.get(x, yy, z)]) break;
                placeRaw(x, yy, z, Blocks.LOG, 0, 1);
            }
        }
    }

    private void clear(int x, int y, int z) { w.setRaw(x, y, z, Blocks.AIR); w.meta[World.idx(x, y, z)] = 0; }

    private void placeRaw(int x, int y, int z, int id, int rot, int q) {
        if (!World.inBounds(x, y, z)) return;
        w.setRaw(x, y, z, id);
        w.meta[World.idx(x, y, z)] = (byte) (World.META_PLACED | (rot & 3) | ((q & 3) << World.META_Q_SHIFT));
    }

    private static final String[] OWNERS = {"Ayşe Teyze", "Mehmet Usta", "Fatma Hanım", "Hasan Amca", "Elif Hanım", "Mustafa Bey"};

    private void village() {
        int[][] spots = {{95, 52, 0}, {106, 52, 0}, {117, 52, 0}, {95, 70, 2}, {106, 70, 2}, {117, 70, 2}};
        int[] walls = {Blocks.PISMIS_TUGLA, Blocks.KERPIC, Blocks.AHSAP, Blocks.TAS_BLOK, Blocks.PISMIS_TUGLA, Blocks.KURU_TUGLA};
        for (int i = 0; i < spots.length; i++) {
            int[] s = spots[i];
            // pazar yeri için ortadaki güney evi yok
            house(s[0], s[1], walls[i], s[2] == 0, OWNERS[i]);
        }
        // pazar tezgahı (yol kenarı)
        int mx = marketX, mz = marketZ;
        for (int dx = -1; dx <= 1; dx++) {
            placeRaw(mx + dx, GROUND + 1, mz + 2, Blocks.AHSAP, 0, 1);
            placeRaw(mx + dx, GROUND + 3, mz + 2, Blocks.CATI, 2, 1);
        }
        placeRaw(mx - 1, GROUND + 2, mz + 2, Blocks.CIT, 0, 1);
        placeRaw(mx + 1, GROUND + 2, mz + 2, Blocks.CIT, 0, 1);
        // kuyu
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) { w.setRaw(100 + dx, GROUND, 62 + dz, Blocks.WATER); continue; }
            placeRaw(100 + dx, GROUND + 1, 62 + dz, Blocks.TAS_BLOK, 0, 2);
        }
        // köy çitleri
        for (int x = 90; x <= 124; x++) {
            if (Math.abs(x - 106) < 2) continue;
            placeRaw(x, GROUND + 1, 45, Blocks.CIT, 0, 1);
            placeRaw(x, GROUND + 1, 81, Blocks.CIT, 0, 1);
        }
    }

    /** 5x5 ev: duvarlar, kapı, pencereler, beşik çatı. doorSouth: kapı +z yüzünde. */
    private void house(int x0, int z0, int wall, boolean doorSouth, String owner) {
        int y0 = GROUND + 1;
        for (int x = x0; x <= x0 + 4; x++) for (int z = z0; z <= z0 + 4; z++) {
            placeRaw(x, GROUND, z, Blocks.TAS_BLOK, 0, 2); // temel
            boolean edge = x == x0 || x == x0 + 4 || z == z0 || z == z0 + 4;
            for (int y = y0; y < y0 + 3; y++) if (edge) placeRaw(x, y, z, wall, 0, 2); else clear(x, y, z);
        }
        int dz = doorSouth ? z0 + 4 : z0;
        placeRaw(x0 + 2, y0, dz, Blocks.KAPI, doorSouth ? 0 : 2, 2);
        clear(x0 + 2, y0 + 1, dz);
        placeRaw(x0 + 2, y0 + 1, dz, wall, 0, 2);
        placeRaw(x0, y0 + 1, z0 + 2, Blocks.PENCERE, 1, 2);
        placeRaw(x0 + 4, y0 + 1, z0 + 2, Blocks.PENCERE, 1, 2);
        placeRaw(x0 + 1, y0 + 1, doorSouth ? z0 : z0 + 4, Blocks.PENCERE, 0, 2);
        placeRaw(x0 + 3, y0 + 1, doorSouth ? z0 : z0 + 4, Blocks.PENCERE, 0, 2);
        int ry = y0 + 3;
        for (int x = x0 - 1; x <= x0 + 5; x++) {
            placeRaw(x, ry, z0 - 1, Blocks.CATI, 2, 2);
            placeRaw(x, ry, z0 + 5, Blocks.CATI, 0, 2);
            placeRaw(x, ry + 1, z0, Blocks.CATI, 2, 2);
            placeRaw(x, ry + 1, z0 + 4, Blocks.CATI, 0, 2);
            placeRaw(x, ry + 2, z0 + 1, Blocks.CATI, 2, 2);
            placeRaw(x, ry + 2, z0 + 3, Blocks.CATI, 0, 2);
            placeRaw(x, ry + 3, z0 + 2, Blocks.DOSEME, 0, 2);
            if (x >= x0 && x <= x0 + 4) {
                for (int z = z0; z <= z0 + 4; z++) if (w.get(x, ry, z) == Blocks.AIR) placeRaw(x, ry, z, Blocks.AHSAP, 0, 2);
            }
        }
        // üçgen alınlıklar
        for (int x : new int[]{x0, x0 + 4}) {
            for (int z = z0 + 1; z <= z0 + 3; z++) placeRaw(x, ry + 1, z, wall, 0, 2);
            placeRaw(x, ry + 2, z0 + 2, wall, 0, 2);
        }
        houses.add(new House(owner, x0 + 2, doorSouth ? z0 + 6 : z0 - 2));
    }

    /** Başlangıç arazisinde yıkılabilir eski kerpiç ev. */
    private void ruin() {
        int x0 = 73, z0 = 79, y0 = GROUND + 1;
        for (int x = x0; x <= x0 + 6; x++) for (int z = z0; z <= z0 + 4; z++) {
            boolean edge = x == x0 || x == x0 + 6 || z == z0 || z == z0 + 4;
            if (!edge) continue;
            int hgt = 3 - (rnd.nextFloat() < 0.25f ? 1 : 0) - (x > x0 + 4 && z == z0 ? 2 : 0);
            for (int y = y0; y < y0 + hgt; y++) if (rnd.nextFloat() > 0.08f) placeRaw(x, y, z, Blocks.KERPIC, 0, rnd.nextInt(2));
        }
        // kısmen duran ahşap tavan kirişi
        for (int x = x0; x <= x0 + 3; x++) if (w.get(x, y0 + 2, z0) != Blocks.AIR) placeRaw(x, y0 + 3, z0 + 1, Blocks.AHSAP, 0, 0);
        for (int x = x0; x <= x0 + 2; x++) placeRaw(x, y0 + 3, z0 + 2, Blocks.AHSAP, 0, 0);
        placeRaw(x0, y0 + 3, z0 + 1, Blocks.AHSAP, 0, 0);
        placeRaw(x0, y0 + 3, z0, Blocks.AHSAP, 0, 0);
    }

    private boolean workArea(int x, int z) { return x >= 46 && x <= 84 && z >= 47 && z <= 86; }

    private void trees(int[] hm) {
        for (int i = 0; i < 260; i++) {
            int x = 2 + rnd.nextInt(World.SX - 4), z = 2 + rnd.nextInt(World.SZ - 4);
            if (workArea(x, z) || (x > 88 && z > 44 && z < 84)) continue;
            if (Math.abs(z - 63) < 3) continue;
            int y = w.topSolid(x, z);
            if (y < 0 || w.get(x, y, z) != Blocks.GRASS) continue;
            tree(x, y + 1, z);
        }
        // arazi kenarında birkaç süs ağacı
        int[][] deco = {{46, 48}, {83, 48}, {47, 85}, {84, 70}, {60, 85}};
        for (int[] d : deco) { int y = w.topSolid(d[0], d[1]); if (y > 0 && w.get(d[0], y, d[1]) == Blocks.GRASS) tree(d[0], y + 1, d[1]); }
    }

    private void tree(int x, int y, int z) {
        int hgt = 4 + rnd.nextInt(3);
        for (int i = 0; i < hgt; i++) w.setRaw(x, y + i, z, Blocks.LOG);
        int top = y + hgt;
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) {
            float d = dx * dx + dz * dz + dy * dy * 1.6f;
            if (d > 5.2f + rnd.nextFloat()) continue;
            int xx = x + dx, yy = top + dy, zz = z + dz;
            if (World.inBounds(xx, yy, zz) && w.get(xx, yy, zz) == Blocks.AIR) w.setRaw(xx, yy, zz, Blocks.LEAVES);
        }
    }

    private void rocks(int[] hm) {
        for (int i = 0; i < 70; i++) {
            int x = 2 + rnd.nextInt(World.SX - 4), z = 2 + rnd.nextInt(World.SZ - 4);
            if (z > 50 && workArea(x, z)) continue;
            if (x > 88 && z > 44 && z < 84) continue;
            int y = w.topSolid(x, z);
            if (y < 0 || w.get(x, y, z) != Blocks.GRASS) continue;
            int s = 1 + rnd.nextInt(2);
            for (int dx = 0; dx < s; dx++) for (int dz = 0; dz < s; dz++) for (int dy = 1; dy <= s - (dx + dz) / 2; dy++)
                if (w.get(x + dx, y + dy, z + dz) == Blocks.AIR) w.setRaw(x + dx, y + dy, z + dz, Blocks.STONE);
        }
        // başlangıç arazisinin kuzeyinde taş ocağı
        for (int x = 74; x <= 80; x++) for (int z = 46; z <= 49; z++) {
            int y = w.topSolid(x, z);
            int hh = (x == 74 || x == 80 || z == 49) ? 1 : 2;
            for (int dy = 0; dy <= hh; dy++) w.setRaw(x, y + dy, z, Blocks.STONE);
        }
    }

    private void plants() {
        for (int x = 0; x < World.SX; x++) for (int z = 0; z < World.SZ; z++) {
            int y = w.topSolid(x, z);
            if (y < 0 || y >= World.SY - 2 || w.get(x, y, z) != Blocks.GRASS || w.get(x, y + 1, z) != Blocks.AIR) continue;
            float r = GameMath.hash01(x, 7, z);
            float dens = workArea(x, z) ? 0.25f : 1f;
            float c = n3.value2(x / 7f, z / 7f);
            if (r < 0.16f * dens * c * 1.6f) w.setRaw(x, y + 1, z, Blocks.TALLGRASS);
            else if (r > 1f - 0.035f * dens * (1.4f - c)) w.setRaw(x, y + 1, z, (GameMath.hash01(z, 3, x) < 0.5f) ? Blocks.FLOWER_R : Blocks.FLOWER_Y);
        }
    }
}
