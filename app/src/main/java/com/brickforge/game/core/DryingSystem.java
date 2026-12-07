package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Güneşte kurutma (DryingSystem). Yaş tuğlalar yerde veya raflarda kurur; güneş hızlandırır,
 * gece ve bulut yavaşlatır, yağmur açıkta duran yaş tuğlalara zarar verir. Renk kurudukça açılır.
 */
public final class DryingSystem {
    public static final int K_KERPIC = 0, K_TUGLA = 1, K_BETON = 2, K_DEKOR = 3;
    public static final String[] KIND_NAME = {"kerpiç", "kil tuğla", "beton blok", "dekoratif blok"};
    /** Kuruyunca verdiği eşya */
    public static final int[] DRY_ITEM = {Items.KERPIC, Items.KURU_TUGLA, Items.BETON_BLOK, Items.DEKOR_TAS};
    public static final int[] WET_ITEM = {Items.YAS_KERPIC, Items.YAS_TUGLA, 0, 0};
    public static final int[] WET_COLOR = {0xff4f3626, 0xff5d5754, 0xff6f7174, 0xff8e8a80};
    public static final int[] DRY_COLOR = {0xffc4a57a, 0xffd6c3a6, 0xffa3a6a8, 0xffdcd4c0};
    public static final float BASE_TIME = 170f; // açık güneşte tam kuruma süresi (sn)

    public static final class Brick {
        public int kind, tier;
        public int cx, cy, cz, slot, slots;   // yerdeyse hücre ve yuva
        public Rack rack; public int rackSlot;
        public float dryness;                 // 0..1
        public float rainDamage;
        public boolean covered;
        public int color() { return Trough.lerpColor(WET_COLOR[kind], DRY_COLOR[kind], GameMath.smooth(dryness)); }

        /** Dünya konumu ve boyutu: out = {x, y, z, sx, sy, sz} */
        public void geometry(float[] out) {
            if (rack != null) { rack.slotPos(rackSlot, out); return; }
            float zc = slots <= 1 ? 0.5f : (0.17f + slot * (0.66f / Math.max(1, slots - 1)));
            if (slots == 2) zc = 0.36f + slot * 0.28f;
            boolean block = kind >= K_BETON;
            out[0] = cx + 0.5f; out[1] = cy; out[2] = cz + zc;
            out[3] = block ? 0.6f : 0.7f; out[4] = block ? 0.3f : 0.16f; out[5] = block ? (slots <= 1 ? 0.6f : 0.19f) : 0.19f;
        }
    }

    public final List<Brick> bricks = new ArrayList<>();
    private final Random rnd = new Random(3);

    public void addGround(int kind, int tier, int cx, int cy, int cz, int slot, int slots) {
        Brick b = new Brick();
        b.kind = kind; b.tier = tier; b.cx = cx; b.cy = cy; b.cz = cz; b.slot = slot; b.slots = slots;
        bricks.add(b);
    }

    public int countAtCell(int x, int y, int z) {
        int n = 0;
        for (Brick b : bricks) if (b.rack == null && b.cx == x && b.cy == y && b.cz == z) n++;
        return n;
    }

    public List<Brick> atCell(int x, int y, int z) {
        List<Brick> l = new ArrayList<>();
        for (Brick b : bricks) if (b.rack == null && b.cx == x && b.cy == y && b.cz == z) l.add(b);
        return l;
    }

    public List<Brick> onRack(Rack r) {
        List<Brick> l = new ArrayList<>();
        for (Brick b : bricks) if (b.rack == r) l.add(b);
        return l;
    }

    public void update(float dt, Game g) {
        float sun = g.time.sunFactor();
        float rain = g.time.rain;
        for (int i = bricks.size() - 1; i >= 0; i--) {
            Brick b = bricks.get(i);
            boolean covered = b.rack != null && b.rack.level == Rack.L_COVERED || g.roofAbove(b.rack != null ? b.rack.x : b.cx, b.rack != null ? b.rack.y : b.cy, b.rack != null ? b.rack.z : b.cz);
            b.covered = covered;
            float rate = 1f / BASE_TIME;
            if (b.kind >= K_BETON) rate *= 0.8f;           // beton kürlenir, güneşe daha az bağlı
            float s = b.kind >= K_BETON ? Math.max(0.5f, sun) : sun;
            if (b.rack != null) rate *= b.rack.speed();
            if (covered) s = Math.max(s * 0.8f, 0.35f);    // kapalı alanda hava akımıyla kurur
            if (!covered && rain > 0.3f && b.kind < K_BETON) {
                // yağmur: kuruma geriler, çok yaş tuğla bozulabilir
                b.dryness = Math.max(0, b.dryness - dt * rain * 0.002f);
                if (b.dryness < 0.6f) {
                    b.rainDamage += dt * rain * 0.01f;
                    if (b.rainDamage > 1f) {
                        b.rainDamage = 0;
                        if (b.tier > 0) { b.tier--; g.msgOnce("rain", "Yağmur açıktaki yaş tuğlalara zarar veriyor!"); }
                        else if (rnd.nextFloat() < 0.5f) {
                            float[] geo = new float[6]; b.geometry(geo);
                            g.parts.mudSplash(geo[0], geo[1] + 0.1f, geo[2], b.color(), 8);
                            bricks.remove(i);
                            g.msgOnce("rainloss", "Bir yaş tuğla yağmurda eriyip dağıldı");
                            continue;
                        }
                    }
                }
                continue;
            }
            if (b.dryness < 1f) {
                b.dryness = Math.min(1f, b.dryness + dt * rate * s);
                if (b.dryness >= 1f) { g.stats.bricksDried++; g.questCheckLater(); }
            }
        }
    }

    /** Bir yerdeki tuğlaları toplar: kuruyanlar kuru eşya, yaşlar yaş eşya olur (erken taşıma bozabilir). */
    public int collect(Game g, List<Brick> list) {
        int got = 0, broken = 0, deformed = 0;
        for (Brick b : list) {
            if (g.inv.capacityUsed() >= g.capacity()) { g.msg("Envanter dolu!"); break; }
            if (b.dryness >= 1f) {
                g.inv.add(DRY_ITEM[b.kind], b.tier, 1);
                if (b.tier >= 2 && (b.kind == K_TUGLA || b.kind == K_KERPIC)) g.stats.qualityBricks++;
                got++;
            } else {
                if (b.kind >= K_BETON) { g.msgOnce("cure", "Beton henüz kürlenmedi, bekle"); continue; }
                int tier = b.tier;
                if (b.dryness < 0.3f) {
                    float r = rnd.nextFloat();
                    if (r < 0.15f) { broken++; bricks.remove(b); continue; }
                    if (r < 0.5f) { tier = Math.max(0, tier - 1); deformed++; }
                }
                g.inv.add(WET_ITEM[b.kind], tier, 1);
                got++;
            }
            bricks.remove(b);
        }
        if (broken > 0 || deformed > 0) g.msg("Çok erken taşındı: " + deformed + " şekil kaybetti, " + broken + " parçalandı");
        return got;
    }

    public void write(DataOutputStream o, List<Station> stations) throws IOException {
        o.writeInt(bricks.size());
        for (Brick b : bricks) {
            o.writeInt(b.kind); o.writeInt(b.tier); o.writeInt(b.cx); o.writeInt(b.cy); o.writeInt(b.cz);
            o.writeInt(b.slot); o.writeInt(b.slots); o.writeInt(b.rack == null ? -1 : stations.indexOf(b.rack));
            o.writeInt(b.rackSlot); o.writeFloat(b.dryness);
        }
    }

    public void read(DataInputStream in, List<Station> stations) throws IOException {
        bricks.clear();
        int n = in.readInt();
        for (int i = 0; i < n; i++) {
            Brick b = new Brick();
            b.kind = in.readInt(); b.tier = in.readInt(); b.cx = in.readInt(); b.cy = in.readInt(); b.cz = in.readInt();
            b.slot = in.readInt(); b.slots = in.readInt();
            int ri = in.readInt();
            b.rackSlot = in.readInt(); b.dryness = in.readFloat();
            if (ri >= 0 && ri < stations.size() && stations.get(ri) instanceof Rack) b.rack = (Rack) stations.get(ri);
            bricks.add(b);
        }
    }
}
