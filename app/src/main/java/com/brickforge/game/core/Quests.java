package com.brickforge.game.core;

import java.util.ArrayList;
import java.util.List;

/** Aşamalı görevler (QuestSystem). İnşaat görevleri arazide hayalet "plan" blokları olarak görünür. */
public final class Quests {

    public static final class Stats {
        public int dug, mudMade, bricksMolded, bricksDried, qualityBricks, ordersDone, contractsDone, kilnBatches,
                placed, broken, crafted, cratesPlaced, earned;
        public boolean contractsUnlocked;
        public int[] toArray() { return new int[]{dug, mudMade, bricksMolded, bricksDried, qualityBricks, ordersDone, contractsDone, kilnBatches, placed, broken, crafted, cratesPlaced, earned}; }
        public void fromArray(int[] a) {
            dug = a[0]; mudMade = a[1]; bricksMolded = a[2]; bricksDried = a[3]; qualityBricks = a[4]; ordersDone = a[5];
            contractsDone = a[6]; kilnBatches = a[7]; placed = a[8]; broken = a[9]; crafted = a[10]; cratesPlaced = a[11]; earned = a[12];
        }
    }

    /** İnşaat planı: dolması gereken hücreler. */
    public static final class Blueprint {
        public final List<int[]> cells = new ArrayList<>();  // {x,y,z,cat}
        public static final int C_WALL = 0, C_ROOF = 1;
        public final boolean[] wallOk = new boolean[Blocks.COUNT];
        public int filled;

        Blueprint walls(int x0, int z0, int x1, int z1, int y0, int h, int doorX, int doorZ, int doorH) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                for (int y = y0; y < y0 + h; y++) {
                    if (x == doorX && z == doorZ && y < y0 + doorH) continue;
                    cells.add(new int[]{x, y, z, C_WALL});
                }
            }
            return this;
        }

        Blueprint line(int x0, int z0, int x1, int z1, int y0, int h) {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int y = y0; y < y0 + h; y++) cells.add(new int[]{x, y, z, C_WALL});
            return this;
        }

        Blueprint roof(int x0, int z0, int x1, int z1, int y) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) cells.add(new int[]{x, y, z, C_ROOF});
            return this;
        }

        Blueprint allow(int... blocks) { for (int b : blocks) wallOk[b] = true; return this; }

        public boolean cellOk(World w, int[] c) {
            int b = w.get(c[0], c[1], c[2]);
            if (b == Blocks.AIR || b == Blocks.WATER || Blocks.isPlant(b)) return false;
            if (c[3] == C_ROOF) return Blocks.isBuilding(b);
            return wallOk[b] || b == Blocks.PENCERE || b == Blocks.KAPI;
        }

        public int count(World w) {
            int n = 0;
            for (int[] c : cells) if (cellOk(w, c)) n++;
            filled = n;
            return n;
        }
    }

    public static final int T_STAT = 0, T_BLUEPRINT = 1, T_SPECIAL = 2;

    public static final class Quest {
        public final String title, desc; public final int type, statIndex, target, reward; public final Blueprint bp;
        Quest(String title, String desc, int type, int statIndex, int target, int reward, Blueprint bp) {
            this.title = title; this.desc = desc; this.type = type; this.statIndex = statIndex; this.target = target; this.reward = reward; this.bp = bp;
        }
    }

    private static final int G = WorldGen.GROUND + 1;
    private static final int[] BRICKS = {Blocks.KERPIC, Blocks.KURU_TUGLA, Blocks.PISMIS_TUGLA, Blocks.RENKLI_TUGLA};
    private static final int[] SOLIDS = {Blocks.KERPIC, Blocks.KURU_TUGLA, Blocks.PISMIS_TUGLA, Blocks.RENKLI_TUGLA, Blocks.TAS_BLOK,
            Blocks.BETON, Blocks.BETON_BLOK, Blocks.AHSAP, Blocks.DEKOR_TAS, Blocks.SUTUN, Blocks.STONE};

    public static final Quest[] ALL = {
            new Quest("İlk toprağını kaz", "Kürekle bir toprak bloğu kaz", T_STAT, 0, 1, 20, null),
            new Quest("İlk çamurunu hazırla", "Teknede toprak/kil + su karıştır", T_STAT, 1, 1, 30, null),
            new Quest("İlk tuğlanı üret", "Kalıba çamur doldur, sıkıştır, düzle, temizle ve kaldır", T_STAT, 2, 1, 40, null),
            new Quest("İlk tuğlalarını kurut", "4 tuğlayı güneşte tamamen kurut", T_STAT, 3, 4, 60, null),
            new Quest("İlk tuğla duvarını inşa et", "Mavi plan üzerine 5x2 tuğla/kerpiç duvar ör", T_BLUEPRINT, 0, 0, 120,
                    new Blueprint().line(66, 52, 70, 52, G, 2).allow(BRICKS)),
            new Quest("Küçük bir depo oluştur", "Atölyede Depo Sandığı yap ve yerleştir", T_STAT, 11, 1, 100, null),
            new Quest("İlk malzeme siparişini tamamla", "Görevler > Siparişler'den kabul et, müşterinin evine teslim et", T_STAT, 5, 1, 150, null),
            new Quest("Bir bahçe duvarı inşa et", "L biçimli bahçe duvarını tamamla", T_BLUEPRINT, 0, 0, 250,
                    new Blueprint().line(55, 50, 62, 50, G, 2).line(55, 51, 55, 55, G, 2).allow(SOLIDS)),
            new Quest("Bir köy evi tamamla", "5x5 ev: duvarlar, kapı boşluğu ve çatı", T_BLUEPRINT, 0, 0, 600,
                    new Blueprint().walls(66, 55, 70, 59, G, 3, 68, 59, 2).roof(66, 55, 70, 59, G + 3).allow(SOLIDS)),
            new Quest("100 kaliteli tuğla üret", "İyi veya Mükemmel kalitede 100 tuğla/kerpiç kurut", T_STAT, 4, 100, 800, null),
            new Quest("Bir ahır inşa et", "7x5 ahır: geniş giriş ve çatı", T_BLUEPRINT, 0, 0, 900,
                    new Blueprint().walls(72, 52, 78, 56, G, 3, 75, 56, 2).roof(72, 52, 78, 56, G + 3).allow(SOLIDS)),
            new Quest("İlk üretim makineni aç", "Mağazadan bir makine al (karıştırıcı, mikser...)", T_SPECIAL, 1, 1, 500, null),
            new Quest("Büyük bir depo inşa et", "8x6 depo binası", T_BLUEPRINT, 0, 0, 1500,
                    new Blueprint().walls(55, 42, 62, 47, G, 3, 58, 47, 2).roof(55, 42, 62, 47, G + 3).allow(SOLIDS)),
            new Quest("İki katlı bir ev tamamla", "6x6, iki kat duvar, ara döşeme ve çatı", T_BLUEPRINT, 0, 0, 2500,
                    new Blueprint().walls(58, 80, 63, 85, G, 6, 60, 85, 2).roof(59, 81, 62, 84, G + 3).roof(58, 80, 63, 85, G + 6).allow(SOLIDS)),
            new Quest("Endüstriyel fırın kur", "Endüstriyel Fırın satın al ve yerleştir", T_SPECIAL, 2, 1, 3000, null),
            new Quest("Bir fabrikanın inşaatını tamamla", "10x8 fabrika binası, 4 kat yüksek duvarlar", T_BLUEPRINT, 0, 0, 6000,
                    new Blueprint().walls(68, 66, 77, 73, G, 4, 72, 66, 3).roof(68, 66, 77, 73, G + 4).allow(SOLIDS)),
            new Quest("Büyük bir inşaat sözleşmesi al", "Belediye sözleşmesini kabul et ve teslim et", T_STAT, 6, 1, 5000, null),
            new Quest("Kendi inşaat işletmeni geliştir", "50.000 ₺ birikim, 3 makine ve 1 araç", T_SPECIAL, 3, 1, 10000, null),
    };

    public int current = 0;
    public boolean allDone;

    public Quest active() { return current < ALL.length ? ALL[current] : null; }

    /** Görev ilerlemesi (0..1) ve metni. */
    public float progress(Game g) {
        Quest q = active();
        if (q == null) return 1f;
        switch (q.type) {
            case T_STAT: return Math.min(1f, g.stats.toArray()[q.statIndex] / (float) q.target);
            case T_BLUEPRINT: return q.bp.count(g.world) / (float) q.bp.cells.size();
            default: return special(g, q) ? 1f : 0f;
        }
    }

    public String progressText(Game g) {
        Quest q = active();
        if (q == null) return "Bütün görevler tamamlandı!";
        switch (q.type) {
            case T_STAT: return Math.min(g.stats.toArray()[q.statIndex], q.target) + "/" + q.target;
            case T_BLUEPRINT: return q.bp.filled + "/" + q.bp.cells.size() + " blok";
            default: return special(g, q) ? "Tamam" : "";
        }
    }

    private boolean special(Game g, Quest q) {
        switch (q.statIndex) {
            case 1: return g.upgrades.machines >= 1;
            case 2: for (Station s : g.stations) if (s instanceof Kiln && s.level == Kiln.L_INDUSTRIAL) return true; return false;
            case 3: return g.money >= 50000 && g.upgrades.machines >= 3 && !g.vehicles.isEmpty();
            default: return false;
        }
    }

    /** Tamamlananı ödüllendirip sonraki göreve geçer. Tamamlandıysa true. */
    public boolean check(Game g) {
        Quest q = active();
        if (q == null) return false;
        if (progress(g) >= 0.999f) {
            g.money += q.reward;
            g.msg("GÖREV TAMAMLANDI: " + q.title + "  +" + q.reward + " ₺");
            g.sound(Sfx.QUEST, g.player.x, g.player.y + 1, g.player.z);
            current++;
            if (current >= ALL.length) allDone = true;
            if (current >= 16) g.stats.contractsUnlocked = true;
            g.parts.sparkle(g.player.x, g.player.y + 2f, g.player.z, 0xffffd24a);
            return true;
        }
        return false;
    }
}
