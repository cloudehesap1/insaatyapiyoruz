package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Tuğla fırını (KilnSystem). Kurutulmuş kil tuğlalar odunla pişirilir. Sıcaklık yakıt miktarına bağlı yükselir,
 * ısı kaybıyla düşer. 850–1050°C aralığında pişirme kaliteli tuğla verir; yetersiz veya aşırı pişirme kaliteyi düşürür.
 * Kum yüksek sıcaklıkta cama dönüşür.
 */
public final class Kiln extends Station {
    public static final int L_BASIC = 0, L_ADVANCED = 1, L_AUTO = 2, L_INDUSTRIAL = 3;
    public static final int LOAD_NONE = 0, LOAD_BRICK = 1, LOAD_GLASS = 2;
    public static final int A_LOAD_BRICK = 1, A_LOAD_SAND = 2, A_FUEL = 3, A_LIGHT = 4, A_UNLOAD = 5, A_PICKUP = 6;
    public static final String[] LEVEL_NAME = {"Tuğla Fırını", "Gelişmiş Fırın", "Otomatik Fırın", "Endüstriyel Fırın"};

    public int load = LOAD_NONE, count, tierSum;
    public float fuel, temp = 20f, progress, goodTime, badTime, totalTime;
    public boolean lit;

    public Kiln() { super(KILN); }

    public void setLevel(int l) {
        level = l;
        sx = l == L_INDUSTRIAL ? 3 : 2; sz = 2; height = l == L_INDUSTRIAL ? 2.6f : 2.0f;
    }

    public int capacity() { return level == L_BASIC ? 12 : (level == L_INDUSTRIAL ? 48 : 24); }
    private float heatBase() { return level == L_BASIC ? 58f : (level == L_INDUSTRIAL ? 95f : 74f); }
    private float lossK() { return level == L_BASIC ? 0.05f : (level == L_INDUSTRIAL ? 0.038f : 0.042f); }
    public float idealMin() { return load == LOAD_GLASS ? 1050f : 850f; }
    public float idealMax() { return load == LOAD_GLASS ? 1250f : 1050f; }
    private float bakeTime() { return (level == L_INDUSTRIAL ? 45f : 60f) * (load == LOAD_GLASS ? 1.2f : 1f); }
    public boolean automatic() { return level >= L_AUTO; }

    @Override public String title() { return LEVEL_NAME[level]; }

    @Override public String status(Game g) {
        String l = load == LOAD_NONE ? "Boş" : (count + (load == LOAD_BRICK ? " tuğla" : " kum→cam"));
        String state = !lit ? "Sönük" : (temp < idealMin() ? "Isınıyor" : (temp > idealMax() ? "AŞIRI SICAK!" : "İdeal ısı"));
        return l + " · " + (int) temp + "°C (" + state + ") · Odun " + String.format(java.util.Locale.US, "%.1f", fuel)
                + (load != LOAD_NONE ? " · Pişme %" + (int) (progress * 100) : "");
    }

    @Override public float progress() { return load != LOAD_NONE ? progress : -1f; }

    @Override public void actions(Game g, List<Action> out) {
        boolean room = count < capacity();
        out.add(new Action(A_LOAD_BRICK, "Tuğla Yükle", room && (load != LOAD_GLASS) && progress == 0 && g.inv.total(Items.KURU_TUGLA) > 0, false));
        if (g.upgrades.recipeGlass) out.add(new Action(A_LOAD_SAND, "Kum Yükle (Cam)", room && load != LOAD_BRICK && progress == 0 && g.inv.total(Items.KUM) > 0, false));
        out.add(new Action(A_FUEL, "Odun Ekle", g.inv.total(Items.ODUN) > 0 && fuel < 6, false));
        if (!lit) out.add(new Action(A_LIGHT, "Ateş Yak", fuel > 0.2f, false));
        out.add(new Action(A_UNLOAD, progress >= 1 ? "Ürünü Al" : "Boşalt", count > 0, false));
        if (count == 0 && !lit) out.add(new Action(A_PICKUP, "Fırını Sök", true, false));
    }

    @Override public void perform(Game g, int id) {
        float px = cx(), py = y + 0.6f, pz = cz();
        g.facePlayerTo(px, pz);
        switch (id) {
            case A_LOAD_BRICK: case A_LOAD_SAND: {
                int item = id == A_LOAD_BRICK ? Items.KURU_TUGLA : Items.KUM;
                int n = Math.min(capacity() - count, g.inv.total(item));
                if (n <= 0) return;
                tierSum += g.inv.takeWorst(item, n) + (item == Items.KUM ? n : 0);
                count += n;
                load = id == A_LOAD_BRICK ? LOAD_BRICK : LOAD_GLASS;
                g.player.startAction(Player.A_PLACE, 0.6f);
                g.sound(Sfx.BRICK_PLACE, px, py, pz);
                g.msg(n + (item == Items.KUM ? " kum" : " tuğla") + " fırına yerleştirildi");
                break;
            }
            case A_FUEL:
                if (g.inv.takeBest(Items.ODUN, 1) < 0) return;
                fuel += 1f;
                g.player.startAction(Player.A_PLACE, 0.5f);
                g.sound(Sfx.HIT_WOOD, px, py, pz);
                break;
            case A_LIGHT:
                if (fuel <= 0.2f) return;
                lit = true;
                g.sound(Sfx.FIRE_LIGHT, px, py, pz);
                g.msg("Ateş yakıldı. Sıcaklığı " + (int) idealMin() + "–" + (int) idealMax() + "°C arasında tut");
                break;
            case A_UNLOAD:
                unload(g);
                break;
            case A_PICKUP:
                if (count == 0 && !lit) g.removeStation(this, level == L_BASIC ? Items.KIT_FIRIN : (level == L_ADVANCED ? Items.KIT_GELISMIS_FIRIN : (level == L_AUTO ? Items.KIT_OTOMATIK_FIRIN : Items.KIT_ENDUSTRIYEL_FIRIN)));
                break;
        }
    }

    private void unload(Game g) {
        if (count <= 0) return;
        int base = GameMath.clamp(Math.round(tierSum / (float) count), 0, 3);
        if (progress < 0.35f) {
            // neredeyse hiç pişmemiş: geri ver
            if (load == LOAD_BRICK) g.inv.add(Items.KURU_TUGLA, base, count); else g.inv.add(Items.KUM, count);
            g.msg("Fırın boşaltıldı (pişmemiş)");
        } else {
            float good = totalTime > 0 ? goodTime / totalTime : 0;
            int tier = base;
            if (progress < 1f) tier -= 2;              // yetersiz pişirme
            else if (good < 0.5f) tier -= 2;
            else if (good < 0.8f) tier -= 1;
            else if (good > 0.95f && base < 3 && badTime < 1f) tier += 1;
            if (badTime > 12f) tier -= 1;               // aşırı pişirme
            tier = GameMath.clamp(tier, 0, 3);
            int lost = badTime > 20f ? Math.round(count * Math.min(0.5f, badTime / 120f)) : 0;
            int out = count - lost;
            int item = load == LOAD_BRICK ? Items.PISMIS_TUGLA : Items.CAM;
            g.inv.add(item, tier, out);
            g.stats.kilnBatches++;
            g.msg(out + " " + Items.display(item, tier) + " çıktı" + (lost > 0 ? " (" + lost + " aşırı ısıdan çatladı)" : ""));
            g.sound(Sfx.COIN, cx(), y + 1, cz());
            g.questCheck();
        }
        load = LOAD_NONE; count = 0; tierSum = 0; progress = 0; goodTime = badTime = totalTime = 0;
        g.player.startAction(Player.A_PLACE, 0.6f);
    }

    @Override public void update(float dt, Game g) {
        super.update(dt, g);
        if (automatic() && lit && fuel < 1.5f && temp < idealMin() + 80 && g.inv.takeBest(Items.ODUN, 1) >= 0) fuel += 1f;
        float heat = 0;
        if (lit) {
            if (fuel <= 0) { lit = false; fuel = 0; }
            else {
                float f = Math.min(fuel, 4f) / 4f;
                heat = heatBase() * (0.62f + 0.48f * f);
                if (automatic() && temp > (idealMin() + idealMax()) / 2f) heat *= 0.55f; // havalandırma kapağı
                fuel -= dt * 0.055f * (0.7f + f * 0.6f);
            }
        }
        temp += (heat - (temp - 20f) * lossK()) * dt;
        if (temp < 20) temp = 20;
        if (load != LOAD_NONE && count > 0 && progress < 1f) {
            float min = idealMin() - 100f;
            if (temp >= min) {
                progress = Math.min(1f, progress + dt / bakeTime());
                totalTime += dt;
                if (temp >= idealMin() && temp <= idealMax()) goodTime += dt;
            }
        }
        if (load != LOAD_NONE && temp > idealMax() + 60f) badTime += dt;
        // görsel/ses efektleri
        if (lit) {
            float k = Math.min(1f, temp / 1000f);
            float mouthX = x + sx / 2f, mouthZ = z - 0.05f;
            for (int i = 0; i < 2; i++) g.parts.fire(mouthX, y + 0.25f, mouthZ + 0.15f, 0.35f + k * 0.6f);
            g.parts.smoke(x + sx - 0.5f, y + height + 0.9f, z + sz - 0.5f, 0.12f + 0.25f * k);
        }
    }

    @Override public void write(DataOutputStream o) throws IOException {
        super.write(o);
        o.writeInt(load); o.writeInt(count); o.writeInt(tierSum); o.writeFloat(fuel); o.writeFloat(temp);
        o.writeFloat(progress); o.writeFloat(goodTime); o.writeFloat(badTime); o.writeFloat(totalTime); o.writeBoolean(lit);
    }

    @Override public void read(DataInputStream in) throws IOException {
        super.read(in); setLevel(level);
        load = in.readInt(); count = in.readInt(); tierSum = in.readInt(); fuel = in.readFloat(); temp = in.readFloat();
        progress = in.readFloat(); goodTime = in.readFloat(); badTime = in.readFloat(); totalTime = in.readFloat(); lit = in.readBoolean();
    }
}
