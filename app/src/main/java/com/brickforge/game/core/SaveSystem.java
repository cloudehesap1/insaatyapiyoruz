package com.brickforge.game.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Kayıt sistemi: bütün dünya, oyuncu, envanter, istasyonlar, kuruyan tuğlalar, araçlar, ekonomi ve görevler
 * sıkıştırılmış ikili dosyaya yazılır. Önce geçici dosyaya yazılıp sonra yerine taşınır (güvenli kayıt).
 */
public final class SaveSystem {
    private static final int MAGIC = 0x42524b46; // "BRKF"
    private static final int VERSION = 3;

    public static final class Info {
        public boolean exists; public int money, day, quest; public long modified; public float playTime;
    }

    public static void save(Game g, File file) throws IOException {
        File tmp = new File(file.getPath() + ".tmp");
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(new FileOutputStream(tmp)), 1 << 16))) {
            o.writeInt(MAGIC); o.writeInt(VERSION);
            // özet (kayıt listesi için)
            o.writeInt(g.money); o.writeInt(g.time.day); o.writeInt(g.quests.current); o.writeFloat(g.playTime);
            o.writeInt(g.seed);
            World w = g.world;
            o.write(w.blocks); o.write(w.meta); o.write(w.stab);
            for (boolean b : w.zoneOwned) o.writeBoolean(b);
            // oyuncu ve kamera
            Player p = g.player;
            o.writeFloat(p.x); o.writeFloat(p.y); o.writeFloat(p.z); o.writeFloat(p.yaw);
            o.writeFloat(g.cam.yaw); o.writeFloat(g.cam.pitch); o.writeFloat(g.cam.distTarget);
            // envanter
            o.writeInt(g.inv.counts.length);
            for (int c : g.inv.counts) o.writeInt(c);
            for (int h : g.inv.hotbar) o.writeInt(h);
            o.writeInt(g.inv.selected);
            o.writeInt(g.buckets);
            // zaman
            o.writeFloat(g.time.time); o.writeInt(g.time.day); o.writeInt(g.time.weather); o.writeFloat(g.time.weatherTimer);
            // geliştirmeler, görev, istatistik
            g.upgrades.write(o);
            o.writeInt(g.quests.current);
            int[] st = g.stats.toArray();
            o.writeInt(st.length);
            for (int s : st) o.writeInt(s);
            o.writeBoolean(g.stats.contractsUnlocked);
            // istasyonlar
            o.writeInt(g.stations.size());
            for (Station s : g.stations) { o.writeInt(s.type); s.write(o); }
            g.drying.write(o, g.stations);
            // araçlar
            o.writeInt(g.vehicles.size());
            for (Vehicle v : g.vehicles) v.write(o);
            g.economy.write(o);
            // yerdeki eşyalar
            o.writeInt(g.destruction.pickups.size());
            for (Destruction.Pickup pk : g.destruction.pickups) {
                o.writeInt(pk.item); o.writeInt(pk.tier); o.writeInt(pk.count); o.writeFloat(pk.x); o.writeFloat(pk.y); o.writeFloat(pk.z);
            }
            o.writeInt(MAGIC);
        }
        if (file.exists() && !file.delete()) throw new IOException("eski kayıt silinemedi");
        if (!tmp.renameTo(file)) throw new IOException("kayıt taşınamadı");
    }

    public static void load(Game g, File file) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(new FileInputStream(file)), 1 << 16))) {
            if (in.readInt() != MAGIC) throw new IOException("geçersiz kayıt");
            int ver = in.readInt();
            if (ver != VERSION) throw new IOException("kayıt sürümü uyumsuz");
            g.money = in.readInt(); in.readInt(); in.readInt(); g.playTime = in.readFloat();
            g.seed = in.readInt();
            World w = new World();
            in.readFully(w.blocks); in.readFully(w.meta); in.readFully(w.stab);
            for (int i = 0; i < w.zoneOwned.length; i++) w.zoneOwned[i] = in.readBoolean();
            g.world = w;
            // köy/ev konumları deterministik: aynı tohumla yeniden hesapla (dünyaya yazmadan)
            World scratch = new World();
            WorldGen wg = new WorldGen(scratch, g.seed);
            wg.generate();
            g.worldGen = wg;
            Player p = g.player;
            p.x = in.readFloat(); p.y = in.readFloat(); p.z = in.readFloat(); p.yaw = in.readFloat();
            p.vx = p.vy = p.vz = 0;
            g.cam.yaw = in.readFloat(); g.cam.pitch = in.readFloat(); g.cam.distTarget = in.readFloat();
            int n = in.readInt();
            g.inv.clear();
            for (int i = 0; i < n; i++) { int c = in.readInt(); if (i < g.inv.counts.length) g.inv.counts[i] = c; }
            for (int i = 0; i < 9; i++) g.inv.hotbar[i] = in.readInt();
            g.inv.selected = in.readInt();
            g.buckets = in.readInt();
            g.time.time = in.readFloat(); g.time.day = in.readInt(); g.time.weather = in.readInt(); g.time.weatherTimer = in.readFloat();
            g.upgrades.read(in);
            g.quests.current = in.readInt();
            g.quests.allDone = g.quests.current >= Quests.ALL.length;
            int sl = in.readInt();
            int[] st = new int[Math.max(sl, 13)];
            for (int i = 0; i < sl; i++) st[i] = in.readInt();
            g.stats.fromArray(st);
            g.stats.contractsUnlocked = in.readBoolean();
            g.stations.clear();
            int sc = in.readInt();
            for (int i = 0; i < sc; i++) {
                Station s = Station.create(in.readInt());
                s.read(in);
                if (s instanceof Rack) ((Rack) s).setLevel(s.level);
                g.stations.add(s);
            }
            g.drying.read(in, g.stations);
            g.vehicles.clear();
            int vc = in.readInt();
            for (int i = 0; i < vc; i++) g.vehicles.add(Vehicle.read(in));
            g.economy.read(in);
            g.afterLoad();
            int pc = in.readInt();
            for (int i = 0; i < pc; i++) {
                int item = in.readInt(), tier = in.readInt(), count = in.readInt();
                float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
                g.destruction.addPickup(item, tier, count, x, y, z);
            }
            if (in.readInt() != MAGIC) throw new IOException("kayıt eksik");
        }
    }

    public static Info info(File file) {
        Info i = new Info();
        if (!file.exists()) return i;
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new FileInputStream(file)))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) return i;
            i.money = in.readInt(); i.day = in.readInt(); i.quest = in.readInt(); i.playTime = in.readFloat();
            i.exists = true; i.modified = file.lastModified();
        } catch (IOException e) { i.exists = false; }
        return i;
    }
}
