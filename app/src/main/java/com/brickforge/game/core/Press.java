package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** Otomatik tuğla makinesi: yüklenen çamuru presleyip önündeki kurutma alanına yaş tuğla dizer. */
public final class Press extends Station {
    public static final int A_LOAD = 1, A_TOGGLE = 2, A_PICKUP = 3;
    public int mud, mudKind, tierSum;
    public boolean running, blocked;
    public float timer, piston;

    public Press() { super(PRESS); sx = 2; sz = 1; height = 1.6f; }

    @Override public String title() { return "Otomatik Tuğla Makinesi"; }

    @Override public String status(Game g) {
        return "Çamur haznesi: " + mud + "/24" + (running ? (blocked ? " · Çıkış alanı dolu!" : " · Çalışıyor") : " · Durdu");
    }

    @Override public float progress() { return running && !blocked ? timer / 2.5f : -1f; }

    @Override public void actions(Game g, List<Action> out) {
        boolean has = g.inv.total(Items.CAMUR_KIL) + g.inv.total(Items.CAMUR_TOPRAK) > 0;
        out.add(new Action(A_LOAD, "Çamur Yükle", has && mud < 24, false));
        out.add(new Action(A_TOGGLE, running ? "Durdur" : "Çalıştır", running || mud > 0, false));
        if (!running && mud == 0) out.add(new Action(A_PICKUP, "Makineyi Sök", true, false));
    }

    @Override public void perform(Game g, int id) {
        g.facePlayerTo(cx(), cz());
        switch (id) {
            case A_LOAD: {
                int item = g.inv.total(Items.CAMUR_KIL) > 0 ? Items.CAMUR_KIL : Items.CAMUR_TOPRAK;
                if (mud > 0 && item != mudKind && g.inv.total(mudKind) > 0) item = mudKind;
                if (mud > 0 && item != mudKind) { g.msg("Hazne farklı çamurla dolu"); return; }
                int n = Math.min(24 - mud, g.inv.total(item));
                if (n <= 0) return;
                tierSum += g.inv.takeBest(item, n);
                mud += n; mudKind = item;
                g.player.startAction(Player.A_POUR, 0.6f);
                g.sound(Sfx.MUD, cx(), y + 1, cz());
                break;
            }
            case A_TOGGLE: running = !running; break;
            case A_PICKUP: g.removeStation(this, Items.KIT_TUGLA_MAKINESI); break;
        }
    }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        blocked = false;
        if (!running) { piston *= 0.9f; return; }
        if (mud <= 0) { running = false; g.msg("Tuğla makinesinin çamuru bitti"); return; }
        timer += dt;
        piston = (float) Math.abs(Math.sin(timer / 2.5f * Math.PI));
        if (timer >= 2.5f) {
            timer = 0;
            // çıkış: makinenin önündeki (z+1) 4 hücre
            for (int c = 0; c < 4; c++) {
                int cx = x - 1 + c, cz = z + sz;
                int cy = y;
                if (!g.isFreeGround(cx, cy, cz)) continue;
                int n = g.drying.countAtCell(cx, cy, cz);
                if (n >= 4) continue;
                int tier = GameMath.clamp(Math.round(tierSum / (float) Math.max(1, mud)), 0, 3);
                g.drying.addGround(mudKind == Items.CAMUR_KIL ? DryingSystem.K_TUGLA : DryingSystem.K_KERPIC, tier, cx, cy, cz, n, 4);
                tierSum -= tier; mud--;
                g.stats.bricksMolded++;
                g.parts.mudSplash(cx + 0.5f, cy + 0.3f, cz + 0.5f, Items.COLOR[mudKind], 4);
                g.sound(Sfx.COMPACT, cx(), y + 1, cz());
                return;
            }
            blocked = true;
        }
    }

    @Override public void write(DataOutputStream o) throws IOException { super.write(o); o.writeInt(mud); o.writeInt(mudKind); o.writeInt(tierSum); o.writeBoolean(running); }
    @Override public void read(DataInputStream in) throws IOException { super.read(in); mud = in.readInt(); mudKind = in.readInt(); tierSum = in.readInt(); running = in.readBoolean(); }
}
