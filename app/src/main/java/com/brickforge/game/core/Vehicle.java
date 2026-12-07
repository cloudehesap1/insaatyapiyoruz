package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Sürülebilir araç (VehicleSystem): forklift, mini ekskavatör, yük kamyonu. Yük taşır, araziye uyar. */
public final class Vehicle {
    public static final int FORKLIFT = 0, EXCAVATOR = 1, TRUCK = 2;
    public static final String[] NAME = {"Forklift", "Mini Ekskavatör", "Yük Kamyonu"};
    public static final int[] CAPACITY = {140, 40, 320};
    public static final float[] MAX_SPEED = {7.5f, 4.2f, 12.5f};
    public static final float[] LENGTH = {2.2f, 2.6f, 4.4f};
    public static final float[] WIDTH = {1.3f, 1.6f, 2.0f};

    public int type;
    public float x, y, z, yaw, speed, steer, wheelRot, arm, armTarget, forks;
    public final int[] cargo = new int[Items.COUNT * 4];
    public boolean engineOn;
    public float bump;

    public int cargoCount() { int s = 0; for (int c : cargo) s += c; return s; }

    public int cargoTotal(int item) { int i = item * 4; return cargo[i] + cargo[i + 1] + cargo[i + 2] + cargo[i + 3]; }

    /** Envanterdeki yükleri (alet/kit hariç) araca aktarır. */
    public int loadFrom(Inventory inv) {
        int moved = 0;
        for (int it = 1; it < Items.COUNT; it++) {
            if (!Items.countsCapacity(it) || it == Items.SU) continue;
            for (int t = 0; t < 4; t++) {
                int room = CAPACITY[type] - cargoCount();
                if (room <= 0) return moved;
                int n = Math.min(room, inv.counts[it * 4 + t]);
                if (n <= 0) continue;
                inv.counts[it * 4 + t] -= n; cargo[it * 4 + t] += n; moved += n;
            }
        }
        inv.cleanHotbar();
        return moved;
    }

    public int unloadTo(Inventory inv, int room) {
        int moved = 0;
        for (int i = 0; i < cargo.length && room > 0; i++) {
            int n = Math.min(room, cargo[i]);
            if (n <= 0) continue;
            cargo[i] -= n; room -= n; moved += n;
            inv.add(i / 4, i % 4, n);
        }
        return moved;
    }

    public void update(float dt, World w, float throttle, float steerIn) {
        float max = MAX_SPEED[type];
        float target = throttle * max * (throttle < 0 ? 0.45f : 1f);
        float acc = Math.abs(target) > Math.abs(speed) ? 5f : 7f;
        speed += GameMath.clamp(target - speed, -acc * dt, acc * dt);
        steer += (steerIn - steer) * Math.min(1f, dt * 6f);
        float turn = steer * (type == TRUCK ? 0.55f : 0.9f) * GameMath.clamp(speed / 3f, -1f, 1f);
        if (type == EXCAVATOR && Math.abs(speed) < 0.3f) turn = steer * 1.2f; // palet: yerinde döner
        yaw = GameMath.wrapAngle(yaw + turn * dt * 1.6f);
        float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw);
        float nx = x + fx * speed * dt, nz = z + fz * speed * dt;
        nx = GameMath.clamp(nx, 2f, World.SX - 2f);
        nz = GameMath.clamp(nz, 2f, World.SZ - 2f);
        float ground = groundUnder(w, nx, nz, fx, fz);
        if (ground - y > 1.2f) { speed = -speed * 0.2f; bump = 1f; } // duvar/yüksek basamak
        else {
            x = nx; z = nz;
            if (ground > y) y += Math.min(ground - y, dt * 6f);
            else y = Math.max(ground, y - dt * 9f);
        }
        wheelRot += speed * dt * 2.2f;
        arm += (armTarget - arm) * Math.min(1f, dt * 3f);
        bump *= Math.max(0, 1f - dt * 4f);
        engineOn = true;
    }

    /** Araç gövdesinin köşeleri altındaki en yüksek zemin (üst yüzey). */
    public float groundUnder(World w, float px, float pz, float fx, float fz) {
        float hl = LENGTH[type] * 0.45f, hw = WIDTH[type] * 0.45f;
        float rx = fz, rz = -fx;
        float best = 0;
        for (int i = 0; i < 4; i++) {
            float a = (i & 1) == 0 ? hl : -hl, b = (i & 2) == 0 ? hw : -hw;
            float sx = px + fx * a + rx * b, sz = pz + fz * a + rz * b;
            int bx = GameMath.floor(sx), bz = GameMath.floor(sz);
            for (int yy = Math.min(World.SY - 1, GameMath.floor(y) + 2); yy >= 0; yy--) {
                int bl = w.get(bx, yy, bz);
                if (bl != Blocks.AIR && Blocks.SOLID[bl]) { best = Math.max(best, yy + 1f); break; }
            }
        }
        return best;
    }

    public void write(DataOutputStream o) throws IOException {
        o.writeInt(type); o.writeFloat(x); o.writeFloat(y); o.writeFloat(z); o.writeFloat(yaw);
        o.writeInt(cargo.length);
        for (int c : cargo) o.writeInt(c);
    }

    public static Vehicle read(DataInputStream in) throws IOException {
        Vehicle v = new Vehicle();
        v.type = in.readInt(); v.x = in.readFloat(); v.y = in.readFloat(); v.z = in.readFloat(); v.yaw = in.readFloat();
        int n = in.readInt();
        for (int i = 0; i < n; i++) { int c = in.readInt(); if (i < v.cargo.length) v.cargo[i] = c; }
        return v;
    }
}
