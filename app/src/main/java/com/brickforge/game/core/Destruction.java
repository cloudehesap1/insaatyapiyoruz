package com.brickforge.game.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Yıkım: desteksiz kalan bloklar fiziksel düşen parçalara dönüşür, yere çarpınca malzemesine göre parçalanır,
 * altındaki zayıf yapıya hasar vererek zincirleme çökme oluşturabilir. Yalnızca etkilenen parçalar simüle edilir.
 */
public final class Destruction {
    public static final int MAX_FALLING = 260;

    public static final class Falling {
        public int block, quality, rot;
        public float x, y, z, vx, vy, vz, ax, az, wx, wz, delay;
    }

    public static final class Pickup {
        public int item, tier, count;
        public float x, y, z, vy, age;
    }

    public interface Listener {
        void onImpact(int block, float x, float y, float z, float speed);
        /** Çarpma bir yapı bloğunu kırdıysa true döner (zincirleme). */
        boolean damageBlock(int x, int y, int z, float energy);
    }

    public final List<Falling> falling = new ArrayList<>();
    public final List<Pickup> pickups = new ArrayList<>();
    private final Random rnd = new Random(42);

    /** Bir bloğu düşen parçaya çevirir (dünyadan silme işini çağıran yapar). */
    public boolean addFalling(int block, int quality, int rot, int x, int y, int z, float delay) {
        if (falling.size() >= MAX_FALLING) return false;
        Falling f = new Falling();
        f.block = block; f.quality = quality; f.rot = rot;
        f.x = x + 0.5f; f.y = y + 0.5f; f.z = z + 0.5f;
        f.vx = (rnd.nextFloat() - 0.5f) * 0.8f; f.vz = (rnd.nextFloat() - 0.5f) * 0.8f; f.vy = 0;
        f.wx = (rnd.nextFloat() - 0.5f) * 3f; f.wz = (rnd.nextFloat() - 0.5f) * 3f;
        f.delay = delay;
        falling.add(f);
        return true;
    }

    public void addPickup(int item, int tier, int count, float x, float y, float z) {
        if (item <= 0 || count <= 0) return;
        // aynı yerde aynı eşya varsa birleştir
        for (Pickup p : pickups) {
            if (p.item == item && p.tier == tier && Math.abs(p.x - x) < 0.8f && Math.abs(p.z - z) < 0.8f && Math.abs(p.y - y) < 1f) { p.count += count; return; }
        }
        Pickup p = new Pickup();
        p.item = item; p.tier = tier; p.count = count; p.x = x; p.y = y; p.z = z; p.vy = 2.5f;
        pickups.add(p);
    }

    public void update(float dt, World w, Particles parts, Listener l) {
        for (int i = falling.size() - 1; i >= 0; i--) {
            Falling f = falling.get(i);
            if (f.delay > 0) { f.delay -= dt; continue; }
            f.vy -= 22f * dt;
            f.ax += f.wx * dt; f.az += f.wz * dt;
            float nx = f.x + f.vx * dt, ny = f.y + f.vy * dt, nz = f.z + f.vz * dt;
            int bx = GameMath.floor(nx), by = GameMath.floor(ny - 0.45f), bz = GameMath.floor(nz);
            int below = w.get(bx, by, bz);
            boolean hit = below != Blocks.AIR && Blocks.SOLID[below] || below == Blocks.WATER || ny < 1;
            if (hit) {
                float speed = -f.vy;
                // altındaki yapıya hasar (zincirleme çökme)
                float energy = Blocks.WEIGHT[f.block] * speed * speed * 0.5f;
                if (below != Blocks.WATER && w.isPlaced(bx, by, bz)) l.damageBlock(bx, by, bz, energy);
                parts.blockBurst(f.block, nx, by + 1.1f, nz, true);
                if (below == Blocks.WATER) parts.waterSplash(nx, by + 1f, nz, 10);
                l.onImpact(f.block, nx, by + 1f, nz, speed);
                // malzemenin bir kısmı kurtarılabilir
                float keep = speed < 6f ? 0.85f : (speed < 11f ? 0.5f : 0.3f);
                if (Blocks.MATERIAL[f.block] == Blocks.M_GLASS) keep = 0.05f;
                if (rnd.nextFloat() < keep && Blocks.DROP[f.block] > 0)
                    addPickup(Blocks.DROP[f.block], Math.max(0, f.quality - (speed > 8 ? 1 : 0)), 1, nx, by + 1.2f, nz);
                falling.remove(i);
                continue;
            }
            // yan duvarlara çarpma
            int sb = w.get(GameMath.floor(nx), GameMath.floor(ny), GameMath.floor(nz));
            if (sb != Blocks.AIR && Blocks.SOLID[sb]) { f.vx *= -0.3f; f.vz *= -0.3f; nx = f.x; nz = f.z; }
            f.x = nx; f.y = ny; f.z = nz;
            if (rnd.nextFloat() < 0.15f) parts.spawn(Particles.P_DUST, f.x, f.y, f.z, 0, 0.2f, 0, 0.8f, 0.25f, (Blocks.COLOR[f.block] & 0xffffff) | 0x66000000);
        }
        for (Pickup p : pickups) {
            p.age += dt;
            p.vy -= 12f * dt;
            float ny = p.y + p.vy * dt;
            int b = w.get(GameMath.floor(p.x), GameMath.floor(ny - 0.15f), GameMath.floor(p.z));
            if (b != Blocks.AIR && Blocks.SOLID[b]) { p.vy = 0; ny = GameMath.floor(ny - 0.15f) + 1.15f; }
            else if (b == Blocks.WATER) { p.vy = Math.max(p.vy, -0.5f); }
            p.y = ny;
            if (p.y < 0) p.y = w.topSolid(GameMath.floor(p.x), GameMath.floor(p.z)) + 1.2f;
        }
    }

    public void clear() { falling.clear(); pickups.clear(); }
}
