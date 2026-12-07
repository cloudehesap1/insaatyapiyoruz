package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** Beton mikseri: 2 kum + 1 taş + 1 su → 2 taze beton. Tambur döner, motor sesi çıkar. */
public final class Mixer extends Station {
    public static final int A_LOAD = 1, A_RUN = 2, A_TAKE = 3, A_PICKUP = 4;
    public int batches, ready;
    public boolean running;
    public float timer, drum;

    public Mixer() { super(MIXER); sx = 2; sz = 2; height = 1.8f; }

    @Override public String title() { return "Beton Mikseri"; }

    @Override public String status(Game g) {
        return "Yüklü parti: " + batches + " · Hazır beton: " + ready + (running ? " · Karıştırılıyor" : "");
    }

    @Override public float progress() { return running ? timer / 6f : -1f; }

    private boolean canLoad(Game g) {
        return g.inv.total(Items.KUM) >= 2 && g.inv.total(Items.TAS) >= 1 && g.inv.total(Items.SU) >= 1 && batches < 4;
    }

    @Override public void actions(Game g, List<Action> out) {
        out.add(new Action(A_LOAD, "Yükle (2 Kum+1 Taş+1 Su)", canLoad(g), false));
        if (!running) out.add(new Action(A_RUN, "Çalıştır", batches > 0, false));
        out.add(new Action(A_TAKE, "Betonu Al (" + ready + ")", ready > 0, false));
        if (batches == 0 && ready == 0 && !running) out.add(new Action(A_PICKUP, "Mikseri Sök", true, false));
    }

    @Override public void perform(Game g, int id) {
        g.facePlayerTo(cx(), cz());
        switch (id) {
            case A_LOAD:
                if (!canLoad(g)) return;
                g.inv.takeBest(Items.KUM, 2); g.inv.takeBest(Items.TAS, 1); g.inv.takeBest(Items.SU, 1);
                batches++;
                g.player.startAction(Player.A_POUR, 0.6f);
                g.sound(Sfx.SHOVEL, cx(), y + 1, cz());
                break;
            case A_RUN:
                if (batches > 0) { running = true; timer = 0; }
                break;
            case A_TAKE:
                if (ready > 0) { g.inv.add(Items.BETON_HARCI, ready); g.msg(ready + " taze beton alındı"); ready = 0; g.sound(Sfx.MUD, cx(), y + 1, cz()); }
                break;
            case A_PICKUP:
                g.removeStation(this, Items.KIT_MIKSER);
                break;
        }
    }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        if (running) {
            drum += dt * 4f;
            timer += dt;
            if (timer >= 6f) {
                timer = 0; batches--; ready += 2;
                if (batches <= 0) { running = false; g.msg("Beton hazır"); }
            }
        } else drum += dt * 0.2f * 0;
    }

    @Override public void write(DataOutputStream o) throws IOException { super.write(o); o.writeInt(batches); o.writeInt(ready); }
    @Override public void read(DataInputStream in) throws IOException { super.read(in); batches = in.readInt(); ready = in.readInt(); }
}
