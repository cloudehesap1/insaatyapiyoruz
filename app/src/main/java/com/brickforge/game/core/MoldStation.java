package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Tuğla kalıbı (BrickMoldSystem). Aşamalar: çamur doldur → sıkıştır → düzle → fazlayı temizle → kalıbı kaldır.
 * Kalıp kaldırıldığında yerde gerçek yaş tuğlalar kalır ve kalıp bir hücre ileri kayar.
 */
public final class MoldStation extends Station {
    public static final int S_EMPTY = 0, S_FILLED = 1, S_COMPACT = 2, S_LEVEL = 3, S_READY = 4, S_LIFTING = 5;
    public static final int A_FILL = 1, A_COMPACT = 2, A_LEVEL = 3, A_CLEAN = 4, A_LIFT = 5, A_PICKUP = 6;

    public int moldItem = Items.KALIP_1;
    public int stage = S_EMPTY;
    public int filled, mudItem, tierSum;
    public float work;          // mevcut aşamanın ilerlemesi 0..1
    public float liftT;         // kaldırma animasyonu 0..1
    public int seed = 1;

    public MoldStation() { super(MOLD); height = 0.3f; }

    public int size() { return Items.moldSize(moldItem); }

    public void setMold(int item) {
        moldItem = item;
        sx = size() > 4 ? 2 : 1;
        sz = 1;
    }

    public boolean concreteMold() { return moldItem == Items.KALIP_TAS || moldItem == Items.KALIP_DEKOR; }

    @Override public String title() { return Items.NAME[moldItem]; }

    @Override public String status(Game g) {
        switch (stage) {
            case S_EMPTY: return filled > 0 ? "Doldurulan: " + filled + "/" + size() : "Kalıp boş — " + (concreteMold() ? "taze beton" : "çamur") + " doldur";
            case S_FILLED: return "Çamuru sıkıştır";
            case S_COMPACT: return "Üst yüzeyi düzle";
            case S_LEVEL: return "Kenardaki fazla çamuru temizle";
            case S_READY: return "Kalıbı dikkatlice kaldır";
            default: return "Kaldırılıyor...";
        }
    }

    @Override public float progress() {
        if (stage == S_EMPTY) return filled / (float) size();
        if (stage == S_LIFTING) return liftT;
        if (stage >= S_FILLED && stage <= S_LEVEL) return work;
        return -1;
    }

    private int availableMud(Game g) {
        if (concreteMold()) return g.inv.total(Items.BETON_HARCI) > 0 ? Items.BETON_HARCI : 0;
        if (mudItem != 0 && filled > 0) return g.inv.total(mudItem) > 0 ? mudItem : 0;
        if (g.inv.total(Items.CAMUR_KIL) > 0) return Items.CAMUR_KIL;
        if (g.inv.total(Items.CAMUR_TOPRAK) > 0) return Items.CAMUR_TOPRAK;
        return 0;
    }

    @Override public void actions(Game g, List<Action> out) {
        switch (stage) {
            case S_EMPTY:
                out.add(new Action(A_FILL, concreteMold() ? "Beton Doldur" : "Çamur Doldur", availableMud(g) != 0, false));
                if (filled == 0) out.add(new Action(A_PICKUP, "Kalıbı Topla", true, false));
                break;
            case S_FILLED: out.add(new Action(A_COMPACT, "Sıkıştır", true, true)); break;
            case S_COMPACT: out.add(new Action(A_LEVEL, "Yüzeyi Düzle", true, true)); break;
            case S_LEVEL: out.add(new Action(A_CLEAN, "Fazlayı Temizle", true, true)); break;
            case S_READY: out.add(new Action(A_LIFT, "Kalıbı Kaldır", true, false)); break;
            default: break;
        }
    }

    @Override public void perform(Game g, int id) {
        float px = cx(), py = y + 0.2f, pz = cz();
        g.facePlayerTo(px, pz);
        switch (id) {
            case A_FILL: {
                if (stage != S_EMPTY) return;
                int m = availableMud(g);
                if (m == 0) { g.msg(concreteMold() ? "Taze beton yok (Beton Mikseri)" : "Önce teknede çamur hazırla"); return; }
                int ts = g.inv.takeBest(m, 1);
                if (ts < 0) return;
                mudItem = m; tierSum += ts; filled++;
                g.player.startAction(Player.A_FILL, 0.6f);
                g.parts.mudSplash(px, py + 0.2f, pz, Items.COLOR[m], 8);
                g.sound(Sfx.MUD, px, py, pz);
                if (filled >= size()) { stage = S_FILLED; work = 0; }
                break;
            }
            case A_COMPACT: case A_LEVEL: case A_CLEAN: {
                int expect = id == A_COMPACT ? S_FILLED : (id == A_LEVEL ? S_COMPACT : S_LEVEL);
                if (stage != expect) return;
                float step = id == A_COMPACT ? 0.2f : (id == A_LEVEL ? 0.25f : 0.34f);
                work += step;
                g.player.startAction(Player.A_PRESS, 0.4f);
                g.sound(id == A_COMPACT ? Sfx.COMPACT : Sfx.MUD, px, py, pz);
                if (g.parts.rf() < 0.7f) g.parts.mudSplash(px, py + 0.15f, pz, Items.COLOR[mudItem], id == A_CLEAN ? 6 : 3);
                if (work >= 0.999f) { stage++; work = 0; }
                break;
            }
            case A_LIFT:
                if (stage != S_READY) return;
                stage = S_LIFTING; liftT = 0;
                g.player.startAction(Player.A_LIFT, 0.9f);
                g.sound(Sfx.MOLD_LIFT, px, py, pz);
                break;
            case A_PICKUP:
                if (stage == S_EMPTY && filled == 0) g.removeStation(this, moldItem);
                break;
        }
    }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        if (stage == S_LIFTING) {
            liftT += dt / 0.8f;
            if (liftT >= 1f) finishLift(g);
        }
    }

    private void finishLift(Game g) {
        int n = size();
        int tier = GameMath.clamp(Math.round(tierSum / (float) Math.max(1, n)), 0, 3);
        int kind;
        if (moldItem == Items.KALIP_TAS) kind = DryingSystem.K_BETON;
        else if (moldItem == Items.KALIP_DEKOR) kind = DryingSystem.K_DEKOR;
        else kind = mudItem == Items.CAMUR_KIL ? DryingSystem.K_TUGLA : DryingSystem.K_KERPIC;
        int per = Math.min(4, n);
        int made = 0;
        for (int c = 0; c < sx && made < n; c++) {
            int cxCell = x + c, czCell = z;
            for (int s = 0; s < per && made < n; s++) {
                g.drying.addGround(kind, tier, cxCell, y, czCell, s, per);
                made++;
            }
        }
        g.stats.bricksMolded += made;
        g.msg(made + " yaş " + DryingSystem.KIND_NAME[kind] + " kalıptan çıktı");
        g.parts.mudSplash(cx(), y + 0.2f, cz(), Items.COLOR[mudItem], 6);
        stage = S_EMPTY; filled = 0; tierSum = 0; work = 0; liftT = 0; mudItem = 0;
        seed++;
        // kalıbı bir sonraki boş hücreye kaydır
        if (!g.shiftMold(this)) {
            g.removeStation(this, moldItem);
            g.msg("Kalıp envantere alındı (ileride boş yer yok)");
        }
        g.questCheck();
    }

    @Override public void write(DataOutputStream o) throws IOException {
        super.write(o); o.writeInt(moldItem); o.writeInt(stage == S_LIFTING ? S_READY : stage); o.writeInt(filled); o.writeInt(mudItem);
        o.writeInt(tierSum); o.writeFloat(work);
    }

    @Override public void read(DataInputStream in) throws IOException {
        super.read(in); setMold(in.readInt()); stage = in.readInt(); filled = in.readInt(); mudItem = in.readInt(); tierSum = in.readInt(); work = in.readFloat();
    }
}
