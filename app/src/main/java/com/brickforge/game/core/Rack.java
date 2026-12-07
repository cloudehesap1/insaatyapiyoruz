package com.brickforge.game.core;

import java.util.List;

/** Kurutma rafı: tuğlaları havalandırarak daha hızlı kurutur. Kapalı model yağmurdan korur. */
public final class Rack extends Station {
    public static final int L_SMALL = 0, L_BIG = 1, L_COVERED = 2;
    public static final int A_LOAD = 1, A_TAKE_DRY = 2, A_TAKE_ALL = 3, A_PICKUP = 4;

    public Rack() { super(RACK); height = 1.5f; }

    public void setLevel(int l) {
        level = l;
        sx = l == L_BIG ? 3 : 2; sz = 1;
        height = l == L_COVERED ? 2.2f : (l == L_BIG ? 1.9f : 1.4f);
    }

    public int shelves() { return level == L_SMALL ? 2 : 3; }
    public int perShelf() { return sx * 2; }
    public int capacity() { return shelves() * perShelf(); }
    public float speed() { return level == L_SMALL ? 1.5f : (level == L_BIG ? 1.6f : 2.0f); }

    public void slotPos(int slot, float[] out) {
        int shelf = slot / perShelf(), col = slot % perShelf();
        out[0] = x + 0.25f + col * 0.5f;
        out[1] = y + 0.42f + shelf * 0.5f + 0.04f;
        out[2] = z + 0.5f;
        out[3] = 0.19f; out[4] = 0.15f; out[5] = 0.72f;
    }

    @Override public String title() {
        return level == L_SMALL ? "Kurutma Rafı" : (level == L_BIG ? "Büyük Kurutma Rafı" : "Kapalı Kurutma Alanı");
    }

    @Override public String status(Game g) {
        List<DryingSystem.Brick> l = g.drying.onRack(this);
        int dry = 0; float avg = 0;
        for (DryingSystem.Brick b : l) { if (b.dryness >= 1) dry++; avg += b.dryness; }
        return "Raf: " + l.size() + "/" + capacity() + " · Kuru: " + dry + (l.isEmpty() ? "" : " · Ort. kuruluk %" + (int) (avg / l.size() * 100));
    }

    @Override public void actions(Game g, List<Action> out) {
        List<DryingSystem.Brick> l = g.drying.onRack(this);
        boolean hasWet = g.inv.total(Items.YAS_KERPIC) + g.inv.total(Items.YAS_TUGLA) > 0;
        out.add(new Action(A_LOAD, "Rafa Diz", hasWet && l.size() < capacity(), false));
        int dry = 0;
        for (DryingSystem.Brick b : l) if (b.dryness >= 1) dry++;
        out.add(new Action(A_TAKE_DRY, "Kuruları Al (" + dry + ")", dry > 0, false));
        if (!l.isEmpty()) out.add(new Action(A_TAKE_ALL, "Hepsini Al", true, false));
        else out.add(new Action(A_PICKUP, "Rafı Sök", true, false));
    }

    @Override public void perform(Game g, int id) {
        g.facePlayerTo(cx(), cz());
        List<DryingSystem.Brick> l = g.drying.onRack(this);
        switch (id) {
            case A_LOAD: {
                boolean[] used = new boolean[capacity()];
                for (DryingSystem.Brick b : l) if (b.rackSlot < used.length) used[b.rackSlot] = true;
                int placed = 0;
                for (int s = 0; s < used.length; s++) {
                    if (used[s]) continue;
                    int item, kind;
                    if (g.inv.total(Items.YAS_TUGLA) > 0) { item = Items.YAS_TUGLA; kind = DryingSystem.K_TUGLA; }
                    else if (g.inv.total(Items.YAS_KERPIC) > 0) { item = Items.YAS_KERPIC; kind = DryingSystem.K_KERPIC; }
                    else break;
                    int tier = g.inv.bestTier(item);
                    g.inv.take(item, tier, 1);
                    DryingSystem.Brick b = new DryingSystem.Brick();
                    b.kind = kind; b.tier = tier; b.rack = this; b.rackSlot = s; b.dryness = 0.25f;
                    g.drying.bricks.add(b);
                    placed++;
                }
                if (placed > 0) { g.player.startAction(Player.A_PLACE, 0.5f); g.sound(Sfx.BRICK_PLACE, cx(), y + 1, cz()); g.msg(placed + " tuğla rafa dizildi"); }
                break;
            }
            case A_TAKE_DRY: {
                java.util.ArrayList<DryingSystem.Brick> dry = new java.util.ArrayList<>();
                for (DryingSystem.Brick b : l) if (b.dryness >= 1) dry.add(b);
                int n = g.drying.collect(g, dry);
                if (n > 0) { g.player.startAction(Player.A_PLACE, 0.5f); g.sound(Sfx.CARRY, cx(), y + 1, cz()); g.msg(n + " kuru tuğla alındı"); g.questCheck(); }
                break;
            }
            case A_TAKE_ALL: {
                int n = g.drying.collect(g, l);
                if (n > 0) { g.sound(Sfx.CARRY, cx(), y + 1, cz()); g.questCheck(); }
                break;
            }
            case A_PICKUP:
                if (l.isEmpty()) g.removeStation(this, level == L_SMALL ? Items.KIT_RAF : (level == L_BIG ? Items.KIT_BUYUK_RAF : Items.KIT_KAPALI_RAF));
                break;
        }
    }
}
