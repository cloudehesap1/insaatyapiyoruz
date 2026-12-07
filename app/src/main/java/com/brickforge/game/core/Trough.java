package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** Çamur hazırlama teknesi (MudProductionSystem): toprak/kil dök, su ekle, karıştır, kıvamı tuttur, çamuru al. */
public final class Trough extends Station {
    public static final int CAPACITY = 4;
    public static final int A_SOIL = 1, A_CLAY = 2, A_WATER = 3, A_MIX = 4, A_TAKE = 5, A_DUMP = 6;

    public int soil, clay, water;
    public float mix;           // 0..1
    public float stirTimer;     // görsel: son karıştırmadan beri
    public boolean autoRunning;

    public Trough() { super(TROUGH); sx = 2; sz = 1; height = 0.75f; }

    public int solids() { return soil + clay; }

    public float ratio() { return solids() == 0 ? 0 : water / (float) solids(); }

    public static int tierFor(float r) {
        float d = Math.abs(r - 0.5f);
        if (d < 0.09f) return 3;
        if (d < 0.2f) return 2;
        if (d < 0.36f) return 1;
        return 0;
    }

    public String consistency() {
        if (solids() == 0) return "Boş";
        if (water == 0) return "Kuru toprak";
        float r = ratio();
        if (r < 0.3f) return "Çok kuru";
        if (r < 0.42f) return "Kuru";
        if (r <= 0.6f) return "İdeal";
        if (r <= 0.8f) return "Sulu";
        return "Çok sulu";
    }

    @Override public String title() { return "Karıştırma Teknesi"; }

    @Override public String status(Game g) {
        String s = "Toprak " + soil + " · Kil " + clay + " · Su " + water + "  |  Kıvam: " + consistency();
        if (solids() > 0 && water > 0) s += "  |  Karışım %" + (int) (mix * 100);
        return s;
    }

    @Override public float progress() { return solids() > 0 && water > 0 ? mix : -1f; }

    @Override public void actions(Game g, List<Action> out) {
        boolean full = solids() >= CAPACITY;
        out.add(new Action(A_SOIL, "Toprak Dök", !full && g.inv.total(Items.TOPRAK) > 0 && mix < 1, false));
        out.add(new Action(A_CLAY, "Kil Dök", !full && g.inv.total(Items.KIL) > 0 && mix < 1, false));
        out.add(new Action(A_WATER, "Su Ekle", g.inv.total(Items.SU) > 0 && water < 6 && mix < 1, false));
        if (mix >= 1f) out.add(new Action(A_TAKE, "Çamuru Al", true, false));
        else out.add(new Action(A_MIX, "Karıştır", solids() > 0 && water > 0, true));
        if (solids() > 0 || water > 0) out.add(new Action(A_DUMP, "Boşalt", true, false));
    }

    @Override public void perform(Game g, int id) {
        float px = cx(), py = y + 0.6f, pz = cz();
        switch (id) {
            case A_SOIL:
            case A_CLAY: {
                int item = id == A_SOIL ? Items.TOPRAK : Items.KIL;
                if (solids() >= CAPACITY || g.inv.takeBest(item, 1) < 0) return;
                if (id == A_SOIL) soil++; else clay++;
                mix *= 0.5f;
                g.player.startAction(Player.A_POUR, 0.6f);
                g.parts.mudSplash(px, py + 0.3f, pz, Items.COLOR[item], 10);
                g.sound(Sfx.SHOVEL, px, py, pz);
                g.facePlayerTo(px, pz);
                break;
            }
            case A_WATER:
                if (g.inv.takeBest(Items.SU, 1) < 0) return;
                water++;
                mix *= 0.6f;
                g.player.startAction(Player.A_POUR, 0.7f);
                g.parts.waterSplash(px, py + 0.2f, pz, 12);
                g.sound(Sfx.POUR, px, py, pz);
                g.facePlayerTo(px, pz);
                break;
            case A_MIX:
                if (solids() == 0 || water == 0 || mix >= 1) return;
                boolean tool = g.inv.total(Items.KARISTIRMA_KUREGI) > 0 || g.inv.total(Items.KUREK) > 0;
                if (!tool) { g.msg("Karıştırmak için kürek gerekli"); return; }
                mix = Math.min(1f, mix + (g.inv.total(Items.KARISTIRMA_KUREGI) > 0 ? 0.075f : 0.05f));
                stirTimer = 0;
                g.player.startAction(Player.A_MIX, 0.5f);
                g.facePlayerTo(px, pz);
                if (g.parts.rf() < 0.6f) g.parts.mudSplash(px, py + 0.1f, pz, mudColor(), 3);
                g.sound(Sfx.MUD, px, py, pz);
                if (mix >= 1f) {
                    g.msg("Çamur hazır! Kıvam: " + consistency());
                    g.stats.mudMade++;
                    g.questCheck();
                }
                break;
            case A_TAKE: {
                if (mix < 1) return;
                int tier = tierFor(ratio());
                int item = clay >= soil ? Items.CAMUR_KIL : Items.CAMUR_TOPRAK;
                int n = solids();
                g.inv.add(item, tier, n);
                g.msg(n + " kova " + Items.display(item, tier) + " alındı");
                g.sound(Sfx.MUD, px, py, pz);
                g.player.startAction(Player.A_POUR, 0.5f);
                soil = clay = water = 0; mix = 0;
                break;
            }
            case A_DUMP:
                if (mix < 0.2f && water == 0) { g.inv.add(Items.TOPRAK, soil); g.inv.add(Items.KIL, clay); }
                g.parts.mudSplash(px, py, pz, mudColor(), 16);
                soil = clay = water = 0; mix = 0;
                g.msg("Tekne boşaltıldı");
                break;
        }
    }

    /** Görsel: içerik rengi (kuru topraktan ıslak çamura). */
    public int mudColor() {
        int dry = clay > soil ? 0xff9aa0a8 : 0xff7a5638;
        int wet = clay > soil ? 0xff5f5c5c : 0xff4a3322;
        if (water == 0) return dry;
        float t = Math.min(1f, 0.35f + mix * 0.65f);
        return lerpColor(dry, wet, t);
    }

    public static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return 0xff000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Görsel: 0 = düz ıslak yüzey, 1 = dağınık kuru topaklar. */
    public float clumpiness() { return water == 0 ? 1f : Math.max(0f, 1f - mix * 1.2f); }

    public float fillLevel() { return Math.min(1f, (solids() + water * 0.5f) / (CAPACITY + 2f)); }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        stirTimer += dt;
        autoRunning = false;
        if (g.upgrades.autoMixer && solids() > 0 && water > 0 && mix < 1f) {
            autoRunning = true;
            mix = Math.min(1f, mix + dt * 0.22f);
            stirTimer = 0;
            if (mix >= 1f) { g.stats.mudMade++; g.msg("Otomatik karıştırıcı: çamur hazır"); g.questCheck(); }
        }
    }

    @Override public void write(DataOutputStream o) throws IOException {
        super.write(o); o.writeInt(soil); o.writeInt(clay); o.writeInt(water); o.writeFloat(mix);
    }

    @Override public void read(DataInputStream in) throws IOException {
        super.read(in); soil = in.readInt(); clay = in.readInt(); water = in.readInt(); mix = in.readFloat();
    }
}
