package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** Dünyada fiziksel olarak duran üretim istasyonu (tekne, kalıp, raf, fırın, tezgah, makine). */
public abstract class Station {
    public static final int TROUGH = 0, MOLD = 1, RACK = 2, KILN = 3, BENCH = 4, MIXER = 5, PRESS = 6;

    public final int type;
    public int x, y, z;        // taban hücresi (y = üzerinde durduğu zeminin bir üstü)
    public int rot;            // 0..3
    public int sx = 1, sz = 1; // grid ayak izi
    public float height = 1f;
    public int level;          // varyant/seviye
    public float anim;         // görsel animasyon zamanı

    protected Station(int type) { this.type = type; }

    /** Bağlama uygun eylem düğmeleri. */
    public abstract void actions(Game g, List<Action> out);

    public abstract void perform(Game g, int actionId);

    public void update(float dt, Game g) { anim += dt; }

    public abstract String title();

    /** Kısa durum satırı (ör. "Kıvam: İdeal"). */
    public String status(Game g) { return ""; }

    /** İlerleme çubuğu 0..1, yoksa -1. */
    public float progress() { return -1f; }

    public float cx() { return x + sx / 2f; }
    public float cz() { return z + sz / 2f; }

    public boolean occupies(int bx, int by, int bz) {
        return bx >= x && bx < x + sx && bz >= z && bz < z + sz && by >= y && by < y + Math.max(1, (int) Math.ceil(height));
    }

    public float[] box() { return new float[]{x + 0.05f, y, z + 0.05f, x + sx - 0.05f, y + height, z + sz - 0.05f}; }

    public void write(DataOutputStream o) throws IOException {
        o.writeInt(x); o.writeInt(y); o.writeInt(z); o.writeInt(rot); o.writeInt(level);
    }

    public void read(DataInputStream in) throws IOException {
        x = in.readInt(); y = in.readInt(); z = in.readInt(); rot = in.readInt(); level = in.readInt();
    }

    public static Station create(int type) {
        switch (type) {
            case TROUGH: return new Trough();
            case MOLD: return new MoldStation();
            case RACK: return new Rack();
            case KILN: return new Kiln();
            case BENCH: return new Bench();
            case MIXER: return new Mixer();
            case PRESS: return new Press();
            default: throw new IllegalArgumentException("type " + type);
        }
    }

    /** Bir eylem düğmesi. hold=true ise basılı tutuldukça tekrarlanır. */
    public static final class Action {
        public final int id;
        public final String label;
        public final boolean enabled, hold;
        public Action(int id, String label, boolean enabled, boolean hold) { this.id = id; this.label = label; this.enabled = enabled; this.hold = hold; }
    }
}
