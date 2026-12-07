package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** Atölye tezgahı: tarifleri zamanla, karakter çalışırken üretir. Oyuncu yakında kalmalıdır. */
public final class Bench extends Station {
    public static final int A_MENU = 1, A_CANCEL = 2, A_PICKUP = 3;
    public int recipe = -1, remaining;
    public float timer;

    public Bench() { super(BENCH); sx = 2; sz = 1; height = 0.95f; }

    @Override public String title() { return "Atölye Tezgahı"; }

    @Override public String status(Game g) {
        if (recipe < 0) return "Üretim menüsünden bir tarif seç";
        return "Üretiliyor: " + Crafting.ALL[recipe].name + " (kalan " + remaining + ")";
    }

    @Override public float progress() { return recipe >= 0 ? timer / Crafting.ALL[recipe].time : -1f; }

    @Override public void actions(Game g, List<Action> out) {
        out.add(new Action(A_MENU, "Üretim Menüsü", true, false));
        if (recipe >= 0) out.add(new Action(A_CANCEL, "Durdur", true, false));
        else out.add(new Action(A_PICKUP, "Tezgahı Sök", true, false));
    }

    @Override public void perform(Game g, int id) {
        if (id == A_MENU) g.requestMenu(Game.MENU_CRAFT);
        else if (id == A_CANCEL) { recipe = -1; remaining = 0; timer = 0; }
        else if (id == A_PICKUP && recipe < 0) g.removeStation(this, Items.KIT_TEZGAH);
    }

    public boolean start(Game g, int r, int n) {
        Crafting.Recipe rc = Crafting.ALL[r];
        if (!Crafting.unlocked(rc, g.upgrades) || !Crafting.canCraft(rc, g.inv)) return false;
        recipe = r; remaining = n; timer = 0;
        return true;
    }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        if (recipe < 0) return;
        float d = (float) Math.hypot(g.player.x - cx(), g.player.z - cz());
        if (d > 4.5f) return; // usta başında değilse iş durur
        Crafting.Recipe rc = Crafting.ALL[recipe];
        if (!Crafting.canCraft(rc, g.inv)) { g.msg("Malzeme bitti: " + rc.name); recipe = -1; return; }
        g.player.startAction(Player.A_CRAFT, 0.45f);
        int before = (int) (timer / 0.45f);
        timer += dt;
        if ((int) (timer / 0.45f) != before) g.sound(Sfx.HAMMER, cx(), y + 1, cz());
        if (timer >= rc.time) {
            timer = 0;
            int tierSum = 0, qn = 0;
            for (int i = 0; i < rc.in.length; i += 2) {
                int t = g.inv.takeBest(rc.in[i], rc.in[i + 1]);
                if (Items.QUALITY[rc.in[i]]) { tierSum += t; qn += rc.in[i + 1]; }
            }
            int tier = qn > 0 ? GameMath.clamp(Math.round(tierSum / (float) qn), 0, 3) : 1;
            g.inv.add(rc.out, tier, rc.outCount);
            g.parts.sparkle(cx(), y + 1.1f, cz(), 0xffffe9a0);
            g.msg(rc.outCount + " " + Items.display(rc.out, tier) + " üretildi");
            g.stats.crafted++;
            remaining--;
            if (remaining <= 0) recipe = -1;
            g.questCheck();
        }
    }

    @Override public void write(DataOutputStream o) throws IOException { super.write(o); }
    @Override public void read(DataInputStream in) throws IOException { super.read(in); recipe = -1; }
}
