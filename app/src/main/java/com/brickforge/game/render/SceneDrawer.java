package com.brickforge.game.render;

import com.brickforge.game.core.Blocks;
import com.brickforge.game.core.CharacterPose;
import com.brickforge.game.core.Destruction;
import com.brickforge.game.core.DryingSystem;
import com.brickforge.game.core.Economy;
import com.brickforge.game.core.Game;
import com.brickforge.game.core.GameMath;
import com.brickforge.game.core.Items;
import com.brickforge.game.core.Kiln;
import com.brickforge.game.core.Mixer;
import com.brickforge.game.core.MoldStation;
import com.brickforge.game.core.Player;
import com.brickforge.game.core.Press;
import com.brickforge.game.core.Quests;
import com.brickforge.game.core.Rack;
import com.brickforge.game.core.Station;
import com.brickforge.game.core.Trough;
import com.brickforge.game.core.Vehicle;
import com.brickforge.game.core.WorldGen;

/** Oyun durumundan bütün dinamik 3D modelleri (karakter, istasyonlar, araçlar, tuğlalar) kutularla kurar. */
final class SceneDrawer {
    static final int SKIN = 0xffe0b38c, SKIN_D = 0xffc99a74, HAIR = 0xff4a3426, SHIRT = 0xff3b6fa6, VEST = 0xffef8a22,
            STRIPE = 0xffe8e8d8, PANTS = 0xff2f3d58, BOOT = 0xff5a3e28, HELMET = 0xfff2c230, EYE = 0xff1d1d22,
            WOOD = 0xffa57746, WOOD_D = 0xff7a5532, METAL = 0xff9aa2a9, METAL_D = 0xff50565c, RUBBER = 0xff26282b,
            YELLOW = 0xfff0b52a, BELT = 0xff3a2a1c, WHITE = 0xffffffff;
    static final int W = Blocks.T_WHITE;

    private final CharacterPose pose = new CharacterPose();
    private final float[] geo = new float[6];

    void draw(Game g, BoxBatch lit, BoxBatch unlit, BoxBatch transp, BoxBatch crack, float time) {
        Player p = g.player;
        pose.compute(p, time);
        float night = 1f - g.time.daylight();
        if (g.driving == null) character(g, lit, unlit, p, night);
        for (Station s : g.stations) station(g, s, lit, unlit, transp, time);
        for (DryingSystem.Brick b : g.drying.bricks) {
            b.geometry(geo);
            lit.aabb(geo[0] - geo[3] / 2, geo[1], geo[2] - geo[5] / 2, geo[0] + geo[3] / 2, geo[1] + geo[4], geo[2] + geo[5] / 2, b.color(), W);
        }
        for (Vehicle v : g.vehicles) vehicle(g, v, lit, unlit, time);
        if (g.driving != null) {
            // sürücü: araç içinde oturan karakter
            Vehicle v = g.driving;
            lit.push(); lit.identity();
            lit.translate(v.x, v.y, v.z); lit.rotY(v.yaw);
            float[] seat = seatPos(v.type);
            lit.translate(seat[0], seat[1], seat[2]);
            characterBody(g, lit, unlit, night, true);
            lit.pop();
        }
        for (Destruction.Falling f : g.destruction.falling) {
            if (f.delay > 0) {
                lit.aabb(f.x - 0.5f, f.y - 0.5f, f.z - 0.5f, f.x + 0.5f, f.y + 0.5f, f.z + 0.5f, WHITE, Blocks.TILE_SIDE[f.block]);
                continue;
            }
            lit.push(); lit.identity(); lit.translate(f.x, f.y, f.z); lit.rotate(0, f.ax, f.az);
            lit.cube(0, 0, 0, 0.97f, 0.97f, 0.97f, WHITE, Blocks.TILE_SIDE[f.block]);
            lit.pop();
        }
        for (Destruction.Pickup pk : g.destruction.pickups) {
            lit.push(); lit.identity();
            lit.translate(pk.x, pk.y + 0.1f + (float) Math.sin(pk.age * 3f) * 0.07f, pk.z); lit.rotY(pk.age * 2f);
            itemCube(lit, pk.item, 0.3f);
            lit.pop();
        }
        preview(g, lit, transp, crack);
        blueprint(g, transp);
        markers(g, unlit, time);
    }

    private static float[] seatPos(int type) {
        switch (type) {
            case Vehicle.FORKLIFT: return new float[]{0, 0.55f, -0.25f};
            case Vehicle.EXCAVATOR: return new float[]{-0.2f, 0.75f, -0.1f};
            default: return new float[]{-0.45f, 0.75f, 1.45f};
        }
    }

    private void itemCube(BoxBatch b, int item, float s) {
        int blk = Items.BLOCK[item];
        if (blk > 0 && Items.KIND[item] == Items.K_BLOCK) b.cube(0, 0, 0, s, s, s, WHITE, Blocks.TILE_SIDE[blk]);
        else if (blk > 0) b.cube(0, 0, 0, s, s, s, WHITE, Blocks.TILE_TOP[blk]);
        else b.cube(0, 0, 0, s, s * 0.7f, s, Items.COLOR[item], W);
    }

    // ------------------------------------------------------------------ karakter
    private void character(Game g, BoxBatch b, BoxBatch unlit, Player p, float night) {
        b.push(); b.identity();
        b.translate(p.x, p.y + pose.bodyBob, p.z);
        b.rotY(p.yaw);
        characterBody(g, b, unlit, night, false);
        // el arabası
        if (g.selected() == Items.EL_ARABASI && p.action == Player.A_NONE) {
            b.cube(0, 0.5f, 1.0f, 0.62f, 0.26f, 0.85f, 0xff3d8f4f, W);
            b.cube(0, 0.62f, 1.0f, 0.52f, 0.04f, 0.72f, 0xff2d6a3a, W);
            b.push(); b.translate(0, 0.2f, 1.48f); b.rotX(p.walkPhase * 2f);
            b.cube(0, 0, 0, 0.08f, 0.38f, 0.38f, RUBBER, W); b.cube(0, 0, 0, 0.1f, 0.12f, 0.12f, METAL, W);
            b.pop();
            b.cube(-0.24f, 0.55f, 0.45f, 0.05f, 0.05f, 0.75f, WOOD, W);
            b.cube(0.24f, 0.55f, 0.45f, 0.05f, 0.05f, 0.75f, WOOD, W);
            b.cube(-0.2f, 0.2f, 0.75f, 0.04f, 0.4f, 0.04f, METAL_D, W);
            b.cube(0.2f, 0.2f, 0.75f, 0.04f, 0.4f, 0.04f, METAL_D, W);
        }
        b.pop();
    }

    private void characterBody(Game g, BoxBatch b, BoxBatch unlit, float night, boolean seated) {
        CharacterPose ps = pose;
        // bacaklar
        for (int s = -1; s <= 1; s += 2) {
            float leg = s < 0 ? ps.legL : ps.legR, knee = s < 0 ? ps.kneeL : ps.kneeR;
            b.push(); b.translate(s * 0.125f, 0.86f, 0); b.rotX(leg);
            b.cube(0, -0.22f, 0, 0.22f, 0.45f, 0.24f, PANTS, W);
            b.push(); b.translate(0, -0.44f, 0); b.rotX(knee);
            b.cube(0, -0.19f, 0, 0.21f, 0.4f, 0.23f, PANTS, W);
            b.cube(0, -0.37f, 0.04f, 0.23f, 0.13f, 0.31f, BOOT, W);
            b.pop(); b.pop();
        }
        // gövde
        b.push(); b.translate(0, 0.86f, 0); b.rotY(ps.torsoTwist); b.rotX(ps.torsoLean);
        b.cube(0, 0.31f, 0, 0.5f, 0.62f, 0.27f, SHIRT, W);
        b.cube(0, 0.35f, 0, 0.53f, 0.5f, 0.29f, VEST, W);
        b.cube(0, 0.25f, 0, 0.54f, 0.05f, 0.3f, STRIPE, W);
        b.cube(0, 0.45f, 0, 0.54f, 0.04f, 0.3f, STRIPE, W);
        b.cube(0, 0.03f, 0, 0.51f, 0.07f, 0.28f, BELT, W);
        // kafa
        b.push(); b.translate(0, 0.62f, 0); b.rotX(ps.headPitch);
        b.cube(0, 0.2f, 0, 0.4f, 0.4f, 0.4f, SKIN, W);
        b.cube(0, 0.24f, -0.17f, 0.42f, 0.34f, 0.08f, HAIR, W);
        b.cube(0.09f, 0.22f, 0.2f, 0.06f, 0.07f, 0.02f, EYE, W);
        b.cube(-0.09f, 0.22f, 0.2f, 0.06f, 0.07f, 0.02f, EYE, W);
        b.cube(0, 0.15f, 0.21f, 0.06f, 0.07f, 0.04f, SKIN_D, W);
        b.cube(0, 0.07f, 0.2f, 0.14f, 0.03f, 0.02f, 0xff8a5a46, W);
        b.cube(0, 0.43f, 0, 0.46f, 0.14f, 0.46f, HELMET, W);
        b.cube(0, 0.37f, 0.06f, 0.5f, 0.04f, 0.58f, HELMET, W);
        b.pop();
        // kollar
        Player p = g.player;
        for (int s = -1; s <= 1; s += 2) {
            boolean right = s < 0; // karakterin sağı yerel -x
            float ax = right ? ps.armRx : ps.armLx, az = right ? ps.armRz : ps.armLz;
            b.push(); b.translate(s * 0.335f, 0.56f, 0); b.rotX(ax); b.rotZ(az);
            b.cube(0, -0.25f, 0, 0.17f, 0.5f, 0.19f, SHIRT, W);
            b.cube(0, -0.56f, 0, 0.15f, 0.13f, 0.17f, SKIN, W);
            if (right) heldItem(g, b, unlit, p, night, seated);
            b.pop();
        }
        // taşınan tuğlalar
        if (p.carrying > 0 && p.action == Player.A_NONE && !seated) {
            for (int i = 0; i < Math.min(5, p.carrying); i++)
                b.cube(0, 0.0f + i * 0.13f, 0.42f, 0.42f, 0.12f, 0.2f, 0xffb8794e, W);
        }
        b.pop();
    }

    private void heldItem(Game g, BoxBatch b, BoxBatch unlit, Player p, float night, boolean seated) {
        if (seated) return;
        int it = g.selected();
        b.push(); b.translate(0, -0.6f, 0.03f);
        if (p.action == Player.A_MIX) it = Items.KARISTIRMA_KUREGI;
        if (p.action == Player.A_POUR && g.inv.total(Items.SU) > 0 && it != Items.KOVA) it = -1;
        switch (it) {
            case Items.KUREK:
                b.rotX(-1.0f + pose.itemTilt);
                b.cube(0, -0.42f, 0, 0.05f, 0.95f, 0.05f, WOOD, W);
                b.cube(0, -0.96f, 0, 0.24f, 0.28f, 0.04f, METAL, W);
                break;
            case Items.KARISTIRMA_KUREGI:
                b.rotX(-1.0f + pose.itemTilt);
                b.cube(0, -0.5f, 0, 0.05f, 1.1f, 0.05f, WOOD, W);
                b.cube(0, -1.05f, 0, 0.2f, 0.18f, 0.06f, WOOD_D, W);
                break;
            case Items.KAZMA:
                b.rotX(-1.2f);
                b.cube(0, -0.38f, 0, 0.05f, 0.85f, 0.05f, WOOD, W);
                b.cube(0, -0.8f, 0, 0.08f, 0.08f, 0.62f, METAL_D, W);
                break;
            case Items.BALYOZ:
                b.rotX(-1.2f);
                b.cube(0, -0.42f, 0, 0.06f, 0.92f, 0.06f, WOOD, W);
                b.cube(0, -0.9f, 0, 0.22f, 0.22f, 0.36f, METAL_D, W);
                break;
            case Items.KOVA: case -1: {
                b.cube(0, -0.18f, 0, 0.28f, 0.3f, 0.28f, METAL, W);
                if (g.inv.total(Items.SU) > 0) b.cube(0, -0.04f, 0, 0.24f, 0.02f, 0.24f, 0xff3a78b8, W);
                b.cube(0, 0.02f, 0, 0.3f, 0.02f, 0.02f, METAL_D, W);
                break;
            }
            default:
                if (Items.isMold(it)) { b.rotX(-1.4f); b.cube(0, -0.12f, 0.1f, 0.4f, 0.05f, 0.3f, WOOD, W); }
                else if (it > 0 && Items.KIND[it] == Items.K_KIT) { b.cube(0, -0.12f, 0.12f, 0.32f, 0.26f, 0.32f, Items.COLOR[it], W); }
                else if (it > 0 && g.inv.total(it) > 0) { b.translate(0, -0.08f, 0.1f); itemCube(b, it, 0.28f); }
        }
        b.pop();
    }

    // ------------------------------------------------------------------ istasyonlar
    private void station(Game g, Station s, BoxBatch b, BoxBatch unlit, BoxBatch tr, float time) {
        float x = s.x, y = s.y, z = s.z;
        if (s instanceof Trough) {
            Trough t = (Trough) s;
            float x1 = x + 2, z1 = z + 1;
            b.aabb(x + 0.05f, y, z + 0.08f, x1 - 0.05f, y + 0.12f, z1 - 0.08f, WOOD_D, Blocks.T_AHSAP);
            b.aabb(x + 0.05f, y, z + 0.08f, x1 - 0.05f, y + 0.7f, z + 0.17f, WOOD, Blocks.T_AHSAP);
            b.aabb(x + 0.05f, y, z1 - 0.17f, x1 - 0.05f, y + 0.7f, z1 - 0.08f, WOOD, Blocks.T_AHSAP);
            b.aabb(x + 0.05f, y, z + 0.17f, x + 0.14f, y + 0.7f, z1 - 0.17f, WOOD, Blocks.T_AHSAP);
            b.aabb(x1 - 0.14f, y, z + 0.17f, x1 - 0.05f, y + 0.7f, z1 - 0.17f, WOOD, Blocks.T_AHSAP);
            float fill = t.fillLevel();
            if (fill > 0) {
                float top = y + 0.12f + fill * 0.52f;
                int col = t.mudColor();
                boolean stirring = t.stirTimer < 0.6f;
                b.aabb(x + 0.14f, y + 0.12f, z + 0.17f, x1 - 0.14f, top, z1 - 0.17f, col, W);
                float cl = t.clumpiness();
                int n = (int) (10 * cl) + (stirring ? 5 : 0);
                for (int i = 0; i < n; i++) {
                    float hx = GameMath.hash01(i, s.x, 7), hz = GameMath.hash01(i, s.z, 9);
                    float sz = (0.1f + GameMath.hash01(i, 3, 3) * 0.14f) * (stirring && i >= n - 5 ? 0.8f : cl + 0.2f);
                    float wob = stirring ? (float) Math.sin(t.anim * 9f + i) * 0.04f : 0;
                    int c = i % 2 == 0 ? TrColor.shade(col, 1.12f) : TrColor.shade(col, 0.85f);
                    b.aabb(x + 0.25f + hx * 1.45f - sz / 2 + wob, top - sz * 0.3f, z + 0.25f + hz * 0.5f - sz / 2, x + 0.25f + hx * 1.45f + sz / 2 + wob, top + sz * 0.55f, z + 0.25f + hz * 0.5f + sz / 2, c, W);
                }
                if (t.water > 0 && t.mix < 0.25f)
                    tr.aabb(x + 0.15f, top - 0.01f, z + 0.18f, x1 - 0.15f, top + 0.02f, z1 - 0.18f, 0x993a78b8, W);
                else if (t.water > 0) // ıslak parlaklık
                    tr.aabb(x + 0.3f, top, z + 0.3f, x + 0.8f, top + 0.005f, z + 0.5f, 0x40ffffff, W);
            }
            if (g.upgrades.autoMixer) {
                b.aabb(x1 - 0.1f, y + 0.55f, z + 0.3f, x1 + 0.25f, y + 0.95f, z1 - 0.3f, 0xff2f6fa8, W);
                b.push(); b.identity(); b.translate(x + 1f, y + 0.75f, z + 0.5f);
                b.cube(0.4f, 0.1f, 0, 1.0f, 0.06f, 0.06f, METAL_D, W);
                b.rotY(t.autoRunning ? t.anim * 6f : 0);
                b.cube(0, -0.15f, 0, 0.06f, 0.4f, 0.06f, METAL, W);
                b.cube(0, -0.32f, 0, 0.5f, 0.12f, 0.04f, METAL, W);
                b.pop();
            }
        } else if (s instanceof MoldStation) {
            mold(g, (MoldStation) s, b);
        } else if (s instanceof Rack) {
            Rack r = (Rack) s;
            float x1 = x + r.sx, z1 = z + 1;
            float h = r.level == Rack.L_COVERED ? 2.1f : r.height;
            for (int i = 0; i <= r.sx; i++) {
                float px = Math.min(x + i, x1 - 0.08f);
                b.aabb(px, y, z + 0.05f, px + 0.08f, y + h, z + 0.13f, WOOD_D, Blocks.T_AHSAP);
                b.aabb(px, y, z1 - 0.13f, px + 0.08f, y + h, z1 - 0.05f, WOOD_D, Blocks.T_AHSAP);
            }
            for (int sh = 0; sh < r.shelves(); sh++) {
                float sy = y + 0.38f + sh * 0.5f;
                b.aabb(x + 0.04f, sy, z + 0.08f, x1 - 0.04f, sy + 0.04f, z1 - 0.08f, WOOD, Blocks.T_AHSAP);
            }
            if (r.level == Rack.L_COVERED) {
                b.aabb(x - 0.2f, y + h, z - 0.25f, x1 + 0.2f, y + h + 0.12f, z1 + 0.25f, WHITE, Blocks.T_CATI);
                b.aabb(x + 0.2f, y + h + 0.12f, z + 0.1f, x1 - 0.2f, y + h + 0.32f, z1 - 0.1f, WHITE, Blocks.T_CATI);
            }
        } else if (s instanceof Kiln) {
            kiln(g, (Kiln) s, b, unlit, time);
        } else if (s.type == Station.BENCH) {
            float x1 = x + 2, z1 = z + 1;
            b.aabb(x + 0.03f, y + 0.8f, z + 0.05f, x1 - 0.03f, y + 0.94f, z1 - 0.05f, WHITE, Blocks.T_AHSAP);
            float[][] legs = {{x + 0.1f, z + 0.12f}, {x1 - 0.2f, z + 0.12f}, {x + 0.1f, z1 - 0.22f}, {x1 - 0.2f, z1 - 0.22f}};
            for (float[] l : legs) b.aabb(l[0], y, l[1], l[0] + 0.1f, y + 0.8f, l[1] + 0.1f, WOOD_D, W);
            b.aabb(x + 0.15f, y + 0.25f, z + 0.15f, x1 - 0.15f, y + 0.3f, z1 - 0.15f, WOOD_D, W);
            // aletler
            b.aabb(x + 0.3f, y + 0.94f, z + 0.3f, x + 0.36f, y + 0.98f, z + 0.75f, WOOD, W);
            b.aabb(x + 0.25f, y + 0.94f, z + 0.68f, x + 0.42f, y + 1.0f, z + 0.78f, METAL_D, W);
            b.aabb(x + 1.4f, y + 0.94f, z + 0.2f, x + 1.8f, y + 1.15f, z + 0.45f, METAL, W);
            b.aabb(x + 0.9f, y + 0.94f, z + 0.55f, x + 1.25f, y + 0.97f, z + 0.85f, 0xffd8d0bd, W);
            com.brickforge.game.core.Bench bn = (com.brickforge.game.core.Bench) s;
            if (bn.recipe >= 0) {
                int out = com.brickforge.game.core.Crafting.ALL[bn.recipe].out;
                b.push(); b.identity(); b.translate(x + 1f, y + 1.15f + (float) Math.abs(Math.sin(bn.anim * 7)) * 0.03f, z + 0.5f); b.rotY(bn.anim * 0.5f);
                itemCube(b, out, 0.32f * Math.min(1f, 0.3f + bn.progress()));
                b.pop();
            }
        } else if (s instanceof Mixer) {
            Mixer m = (Mixer) s;
            b.aabb(x + 0.2f, y, z + 0.2f, x + 1.8f, y + 0.25f, z + 1.8f, METAL_D, W);
            b.aabb(x + 0.25f, y + 0.25f, z + 0.85f, x + 0.45f, y + 1.2f, z + 1.15f, METAL_D, W);
            b.aabb(x + 1.55f, y + 0.25f, z + 0.85f, x + 1.75f, y + 1.2f, z + 1.15f, METAL_D, W);
            b.aabb(x + 0.3f, y + 0.25f, z + 0.25f, x + 0.8f, y + 0.6f, z + 0.6f, 0xff2f6fa8, W);
            b.push(); b.identity(); b.translate(x + 1f, y + 1.15f, z + 1f); b.rotX(-0.45f);
            b.push(); b.rotate(0, 0, m.drum);
            b.cube(0, 0, 0, 1.0f, 1.0f, 1.25f, 0xffd9822b, W);
            b.rotate(0, 0, 0.785f);
            b.cube(0, 0, 0, 1.0f, 1.0f, 1.25f, 0xffc8741f, W);
            b.pop();
            b.cube(0, 0, 0.7f, 0.6f, 0.6f, 0.2f, 0xff3a3a3a, W);
            b.pop();
        } else if (s instanceof Press) {
            Press pr = (Press) s;
            b.aabb(x + 0.05f, y, z + 0.05f, x + 1.95f, y + 1.1f, z + 0.95f, 0xff2f6fa8, W);
            b.aabb(x + 0.2f, y + 1.1f, z + 0.15f, x + 1.8f, y + 1.55f, z + 0.85f, 0xff3d82c4, W);
            b.aabb(x + 0.4f, y + 1.15f, z + 0.3f, x + 1.6f, y + 1.56f, z + 0.7f, pr.mud > 0 ? Items.COLOR[pr.mudKind] : 0xff1f3f60, W);
            float py = y + 0.35f + (1f - pr.piston) * 0.4f;
            b.aabb(x + 0.75f, py, z + 0.9f, x + 1.25f, py + 0.25f, z + 1.05f, METAL, W);
            b.aabb(x - 1f, y, z + 1.0f, x + 3f, y + 0.04f, z + 1.02f, 0xff303030, W);
            unlit.aabb(x + 1.6f, y + 0.85f, z - 0.01f, x + 1.75f, y + 0.95f, z + 0.02f, pr.running ? (pr.blocked ? 0xffff3030 : 0xff40ff60) : 0xff404040, W);
        }
    }

    private void mold(Game g, MoldStation m, BoxBatch b) {
        float lift = m.stage == MoldStation.S_LIFTING ? GameMath.smooth(m.liftT) * 0.55f : 0f;
        int n = m.size();
        int per = Math.min(4, n);
        int mudCol = m.mudItem > 0 ? Items.COLOR[m.mudItem] : 0xff4a3322;
        int frameCol = m.concreteMold() ? METAL : WOOD;
        for (int c = 0; c < m.sx; c++) {
            float x = m.x + c, y = m.y + lift, z = m.z;
            // dış çerçeve
            b.aabb(x + 0.08f, y, z + 0.02f, x + 0.92f, y + 0.22f, z + 0.07f, frameCol, Blocks.T_AHSAP);
            b.aabb(x + 0.08f, y, z + 0.93f, x + 0.92f, y + 0.22f, z + 0.98f, frameCol, Blocks.T_AHSAP);
            b.aabb(x + 0.08f, y, z + 0.02f, x + 0.15f, y + 0.22f, z + 0.98f, frameCol, Blocks.T_AHSAP);
            b.aabb(x + 0.85f, y, z + 0.02f, x + 0.92f, y + 0.22f, z + 0.98f, frameCol, Blocks.T_AHSAP);
            // bölmeler ve tutamaklar
            for (int sIdx = 1; sIdx < per; sIdx++) {
                float zz = z + 0.07f + sIdx * (0.86f / per);
                b.aabb(x + 0.15f, y, zz - 0.02f, x + 0.85f, y + 0.2f, zz + 0.02f, frameCol, W);
            }
            b.aabb(x - 0.05f, y + 0.12f, z + 0.45f, x + 0.08f, y + 0.17f, z + 0.55f, WOOD_D, W);
            b.aabb(x + 0.92f, y + 0.12f, z + 0.45f, x + 1.05f, y + 0.17f, z + 0.55f, WOOD_D, W);
            // çamur dolgusu
            for (int sIdx = 0; sIdx < per; sIdx++) {
                int global = c * per + sIdx;
                boolean has = m.stage == MoldStation.S_EMPTY ? global < m.filled : true;
                if (!has) continue;
                float z0 = z + 0.07f + sIdx * (0.86f / per) + 0.02f, z1 = z + 0.07f + (sIdx + 1) * (0.86f / per) - 0.02f;
                float gy = m.y; // yaş tuğla zeminde kalır
                float h = m.stage == MoldStation.S_EMPTY || m.stage == MoldStation.S_FILLED ? 0.2f : (m.stage == MoldStation.S_COMPACT ? 0.18f : 0.17f);
                b.aabb(x + 0.15f, gy, z0, x + 0.85f, gy + h, z1, mudCol, W);
                // pürüzlü yüzey (düzlenmeden önce)
                if (m.stage <= MoldStation.S_COMPACT) {
                    int lumps = m.stage == MoldStation.S_COMPACT ? 2 : 4;
                    for (int k = 0; k < lumps; k++) {
                        float hx = GameMath.hash01(k, global, m.seed), hz = GameMath.hash01(global, k, m.seed + 3);
                        float sz = 0.08f + hx * 0.07f;
                        float lx = x + 0.2f + hx * 0.55f, lz = z0 + 0.03f + hz * Math.max(0.01f, (z1 - z0) - 0.1f);
                        b.aabb(lx, gy + h - 0.02f, lz, lx + sz, gy + h + 0.05f, lz + Math.min(sz, z1 - lz), TrColor.shade(mudCol, 1.1f), W);
                    }
                }
            }
            // fazla çamur çerçeve üstünde
            if (m.stage >= MoldStation.S_FILLED && m.stage <= MoldStation.S_LEVEL)
                for (int k = 0; k < 3; k++) {
                    float hx = GameMath.hash01(k, 5, m.seed);
                    b.aabb(x + 0.15f + hx * 0.6f, y + 0.22f, z + 0.01f, x + 0.25f + hx * 0.6f, y + 0.27f, z + 0.08f, mudCol, W);
                }
        }
    }

    private void kiln(Game g, Kiln k, BoxBatch b, BoxBatch unlit, float time) {
        float x = k.x, y = k.y, z = k.z, x1 = x + k.sx, z1 = z + k.sz;
        float heat = GameMath.clamp((k.temp - 200f) / 900f, 0, 1);
        int body = TrColor.lerp(0xffffffff, 0xffffc8a8, heat * 0.6f);
        b.aabb(x + 0.05f, y, z + 0.05f, x1 - 0.05f, y + 1.25f, z1 - 0.05f, body, Blocks.T_PISMIS);
        b.aabb(x + 0.25f, y + 1.25f, z + 0.25f, x1 - 0.25f, y + 1.7f, z1 - 0.25f, body, Blocks.T_PISMIS);
        b.aabb(x + 0.5f, y + 1.7f, z + 0.5f, x1 - 0.5f, y + 1.9f, z1 - 0.5f, body, Blocks.T_PISMIS);
        b.aabb(x1 - 0.75f, y + 1.5f, z1 - 0.75f, x1 - 0.3f, y + k.height + 0.8f, z1 - 0.3f, body, Blocks.T_PISMIS);
        float mx = x + k.sx / 2f;
        b.aabb(mx - 0.38f, y + 0.08f, z + 0.0f, mx + 0.38f, y + 0.68f, z + 0.07f, 0xff1a1210, W);
        b.aabb(mx - 0.45f, y + 0.68f, z - 0.02f, mx + 0.45f, y + 0.78f, z + 0.07f, 0xff6a6a6a, Blocks.T_TAS_BLOK);
        if (k.level >= Kiln.L_ADVANCED) {
            b.aabb(x + 0.03f, y + 0.4f, z + 0.03f, x1 - 0.03f, y + 0.48f, z1 - 0.03f, METAL_D, W);
            b.aabb(x + 0.03f, y + 0.95f, z + 0.03f, x1 - 0.03f, y + 1.03f, z1 - 0.03f, METAL_D, W);
        }
        if (k.automatic()) {
            b.aabb(x1 - 0.02f, y + 0.5f, z + 0.3f, x1 + 0.2f, y + 1.1f, z + 0.8f, 0xff4a4f55, W);
            unlit.aabb(x1 + 0.2f, y + 0.95f, z + 0.4f, x1 + 0.22f, y + 1.02f, z + 0.5f, k.lit ? 0xff40ff60 : 0xffff4040, W);
        }
        // görünür tuğla yığını (kapak üstünden)
        if (k.count > 0) {
            int c = k.load == Kiln.LOAD_GLASS ? 0xffd9c58c : TrColor.lerp(0xffc8b49a, 0xffa8482e, Math.min(1f, k.progress));
            b.aabb(mx - 0.3f, y + 0.1f, z + 0.1f, mx + 0.3f, y + 0.1f + Math.min(0.5f, 0.05f * k.count), z + 0.2f, c, W);
        }
        if (k.lit) {
            float flick = 0.75f + 0.25f * (float) Math.sin(time * 23f) * (float) Math.sin(time * 7f);
            int glow = TrColor.lerp(0xff802000, 0xffffc040, heat * flick);
            unlit.aabb(mx - 0.33f, y + 0.1f, z + 0.06f, mx + 0.33f, y + 0.1f + 0.45f * (0.5f + heat * 0.5f), z + 0.08f, glow, W);
        }
    }

    // ------------------------------------------------------------------ araçlar
    private void vehicle(Game g, Vehicle v, BoxBatch b, BoxBatch unlit, float time) {
        b.push(); b.identity();
        b.translate(v.x, v.y + (float) Math.sin(time * 30f) * 0.01f * (g.driving == v ? 1 : 0), v.z);
        b.rotY(v.yaw);
        int cargo = v.cargoCount();
        switch (v.type) {
            case Vehicle.FORKLIFT: {
                b.cube(0, 0.6f, 0.05f, 1.2f, 0.6f, 1.6f, YELLOW, W);
                b.cube(0, 0.8f, -0.75f, 1.22f, 0.75f, 0.45f, 0xff2b2b2b, W);
                b.cube(0, 0.98f, -0.2f, 0.5f, 0.14f, 0.5f, 0xff222222, W);
                b.cube(0, 1.25f, -0.42f, 0.5f, 0.5f, 0.1f, 0xff222222, W);
                float[][] posts = {{0.5f, -0.5f}, {-0.5f, -0.5f}, {0.5f, 0.55f}, {-0.5f, 0.55f}};
                for (float[] pp : posts) b.cube(pp[0], 1.5f, pp[1], 0.07f, 1.5f, 0.07f, 0xff333333, W);
                b.cube(0, 2.25f, 0.02f, 1.12f, 0.06f, 1.2f, 0xff333333, W);
                b.cube(0.4f, 1.35f, 0.95f, 0.1f, 2.3f, 0.1f, METAL_D, W);
                b.cube(-0.4f, 1.35f, 0.95f, 0.1f, 2.3f, 0.1f, METAL_D, W);
                float fh = 0.15f + (cargo > 0 ? 0.25f : 0f);
                b.cube(0, fh + 0.25f, 1.0f, 0.9f, 0.5f, 0.06f, METAL_D, W);
                b.cube(0.25f, fh, 1.45f, 0.12f, 0.05f, 0.95f, METAL, W);
                b.cube(-0.25f, fh, 1.45f, 0.12f, 0.05f, 0.95f, METAL, W);
                if (cargo > 0) {
                    b.cube(0, fh + 0.08f, 1.45f, 0.9f, 0.1f, 0.9f, WOOD, Blocks.T_AHSAP);
                    float h = Math.min(0.9f, 0.15f + cargo * 0.006f);
                    b.cube(0, fh + 0.13f + h / 2, 1.45f, 0.8f, h, 0.8f, WHITE, Blocks.T_PISMIS);
                }
                wheels(b, v, new float[][]{{0.62f, 0.3f, 0.55f}, {-0.62f, 0.3f, 0.55f}, {0.62f, 0.25f, -0.6f}, {-0.62f, 0.25f, -0.6f}}, 0.6f);
                unlit.push(); unlit.identity(); unlit.translate(v.x, v.y, v.z); unlit.rotY(v.yaw);
                unlit.cube(0, 2.32f, -0.3f, 0.12f, 0.08f, 0.12f, 0xffffa020, W);
                unlit.pop();
                break;
            }
            case Vehicle.EXCAVATOR: {
                b.cube(0.62f, 0.32f, 0, 0.42f, 0.6f, 2.3f, RUBBER, W);
                b.cube(-0.62f, 0.32f, 0, 0.42f, 0.6f, 2.3f, RUBBER, W);
                for (int i = 0; i < 7; i++) {
                    float tz = -1.05f + ((i * 0.35f + v.wheelRot * 0.15f) % 2.3f + 2.3f) % 2.3f - 0.05f;
                    b.cube(0.62f, 0.63f, tz, 0.44f, 0.03f, 0.12f, 0xff3a3c40, W);
                    b.cube(-0.62f, 0.63f, tz, 0.44f, 0.03f, 0.12f, 0xff3a3c40, W);
                }
                b.cube(0, 0.75f, 0, 0.9f, 0.3f, 1.4f, 0xff3a3c40, W);
                b.cube(0, 1.05f, -0.1f, 1.6f, 0.4f, 1.8f, YELLOW, W);
                b.cube(0, 1.2f, -0.95f, 1.5f, 0.6f, 0.4f, 0xff3a3c40, W);
                b.cube(-0.25f, 1.75f, -0.15f, 0.9f, 0.95f, 0.95f, YELLOW, W);
                b.cube(-0.25f, 1.8f, 0.34f, 0.8f, 0.7f, 0.02f, 0xff9cc8dc, W);
                b.push(); b.translate(0.35f, 1.3f, 0.7f); b.rotX(-0.55f + v.arm * 0.75f);
                b.cube(0, 0, 0.95f, 0.26f, 0.28f, 1.9f, YELLOW, W);
                b.push(); b.translate(0, 0, 1.85f); b.rotX(1.1f - v.arm * 0.9f);
                b.cube(0, -0.6f, 0, 0.2f, 1.25f, 0.2f, YELLOW, W);
                b.push(); b.translate(0, -1.2f, 0); b.rotX(-0.4f + v.arm * 1.2f);
                b.cube(0, -0.12f, 0.18f, 0.62f, 0.36f, 0.42f, METAL_D, W);
                for (int t = -2; t <= 2; t++) b.cube(t * 0.13f, -0.32f, 0.36f, 0.06f, 0.1f, 0.06f, METAL, W);
                b.pop(); b.pop(); b.pop();
                break;
            }
            default: {
                b.cube(0, 0.75f, 0, 1.9f, 0.3f, 4.3f, 0xff2a2a2a, W);
                b.cube(0, 1.5f, 1.45f, 1.95f, 1.3f, 1.3f, 0xffc0392b, W);
                b.cube(0, 1.8f, 2.11f, 1.65f, 0.55f, 0.02f, 0xff9cc8dc, W);
                b.cube(0.7f, 1.0f, 2.11f, 0.3f, 0.15f, 0.03f, 0xffffffcc, W);
                b.cube(-0.7f, 1.0f, 2.11f, 0.3f, 0.15f, 0.03f, 0xffffffcc, W);
                b.cube(0, 1.0f, -0.65f, 1.95f, 0.15f, 2.9f, WHITE, Blocks.T_AHSAP);
                b.cube(0.95f, 1.35f, -0.65f, 0.06f, 0.6f, 2.9f, 0xffa33025, W);
                b.cube(-0.95f, 1.35f, -0.65f, 0.06f, 0.6f, 2.9f, 0xffa33025, W);
                b.cube(0, 1.35f, -2.08f, 1.95f, 0.6f, 0.06f, 0xffa33025, W);
                if (cargo > 0) {
                    float h = Math.min(0.9f, 0.1f + cargo * 0.003f);
                    b.cube(0, 1.08f + h / 2, -0.65f, 1.7f, h, 2.6f, WHITE, Blocks.T_PISMIS);
                }
                wheels(b, v, new float[][]{{0.9f, 0.42f, 1.4f}, {-0.9f, 0.42f, 1.4f}, {0.9f, 0.42f, -0.4f}, {-0.9f, 0.42f, -0.4f}, {0.9f, 0.42f, -1.35f}, {-0.9f, 0.42f, -1.35f}}, 0.84f);
            }
        }
        b.pop();
    }

    private void wheels(BoxBatch b, Vehicle v, float[][] pos, float size) {
        for (float[] w : pos) {
            b.push(); b.translate(w[0], w[1], w[2]); b.rotX(v.wheelRot);
            b.cube(0, 0, 0, 0.28f, size, size, RUBBER, W);
            b.cube(0, 0, 0, 0.3f, size * 0.4f, size * 0.4f, METAL, W);
            b.rotX(0.785f);
            b.cube(0, 0, 0, 0.27f, size, size, RUBBER, W);
            b.pop();
        }
    }

    // ------------------------------------------------------------------ önizleme, plan, işaretler
    private void preview(Game g, BoxBatch lit, BoxBatch tr, BoxBatch crack) {
        if (g.previewShow) {
            int it = g.selected();
            int col = g.previewValid ? 0x6640ff70 : 0x66ff4040;
            float sx = 1, sz = 1, h = 1;
            if (Items.isMold(it)) { sx = Items.moldSize(it) > 4 ? 2 : 1; h = 0.25f; }
            else if (Items.KIND[it] == Items.K_KIT) { Station st = g.makeStationFromKit(it); if (st != null) { sx = st.sx; sz = st.sz; h = st.height; } }
            else if (Items.KIND[it] == Items.K_WET) h = 0.2f;
            float pulse = 0.01f;
            tr.aabb(g.previewX - pulse, g.previewY, g.previewZ - pulse, g.previewX + sx + pulse, g.previewY + h + pulse, g.previewZ + sz + pulse, col, W);
            // yön oku (döndürülebilir bloklar)
            int blk = Items.BLOCK[it];
            if (blk > 0 && Blocks.ROTATABLE[blk]) {
                float[][] d = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
                float[] dd = d[g.previewRot];
                float cx = g.previewX + 0.5f + dd[0] * 0.55f, cz = g.previewZ + 0.5f + dd[1] * 0.55f;
                tr.aabb(cx - 0.08f, g.previewY + 0.05f, cz - 0.08f, cx + 0.08f, g.previewY + 0.35f, cz + 0.08f, 0xccffffff, W);
            }
        } else if (g.aimHit && g.driving == null && !Blocks.isPlant(g.aim.block)) {
            outline(lit, g.aim.x, g.aim.y, g.aim.z, 0xff1a1a1a);
        }
        if (g.breakX >= 0 && g.breakProgress > 0.02f) {
            int x = g.breakX, y = g.breakY, z = g.breakZ;
            crack.aabb(x - 0.01f, y - 0.01f, z - 0.01f, x + 1.01f, y + 1.01f, z + 1.01f, WHITE, Blocks.T_CRACK);
        }
    }

    /** Hedef bloğun ince kenar çizgisi (Minecraft tarzı seçim çerçevesi). */
    private void outline(BoxBatch b, int x, int y, int z, int col) {
        float t = 0.025f, e = 0.004f;
        float x0 = x - e, y0 = y - e, z0 = z - e, x1 = x + 1 + e, y1 = y + 1 + e, z1 = z + 1 + e;
        for (int i = 0; i < 4; i++) {
            float ax = (i & 1) == 0 ? x0 : x1 - t, az = (i & 2) == 0 ? z0 : z1 - t;
            b.aabb(ax, y0, az, ax + t, y1, az + t, col, W);                 // dikey kenarlar
            float yy = (i & 1) == 0 ? y0 : y1 - t, zz = (i & 2) == 0 ? z0 : z1 - t;
            b.aabb(x0, yy, zz, x1, yy + t, zz + t, col, W);                  // x yönü
            float xx = (i & 1) == 0 ? x0 : x1 - t;
            b.aabb(xx, (i & 2) == 0 ? y0 : y1 - t, z0, xx + t, ((i & 2) == 0 ? y0 : y1 - t) + t, z1, col, W); // z yönü
        }
    }

    private void blueprint(Game g, BoxBatch tr) {
        Quests.Quest q = g.quests.active();
        if (q == null || q.bp == null) return;
        for (int[] c : q.bp.cells) {
            if (Math.abs(c[0] + 0.5f - g.player.x) > 34 || Math.abs(c[2] + 0.5f - g.player.z) > 34) continue;
            if (q.bp.cellOk(g.world, c)) continue;
            int col = c[3] == Quests.Blueprint.C_ROOF ? 0x50f5b03f : 0x5040a8ff;
            tr.aabb(c[0] + 0.06f, c[1] + 0.06f, c[2] + 0.06f, c[0] + 0.94f, c[1] + 0.94f, c[2] + 0.94f, col, W);
        }
    }

    private void markers(Game g, BoxBatch u, float time) {
        float bob = (float) Math.sin(time * 2.5f) * 0.15f;
        for (Economy.Order o : g.economy.active) {
            WorldGen.House h = g.worldGen.houses.get(o.house);
            int y = g.world.topSolid(h.doorX, h.doorZ) + 1;
            diamond(u, h.doorX + 0.5f, y + 2.2f + bob, h.doorZ + 0.5f, 0xffffd24a, time);
        }
        int my = g.world.topSolid(g.worldGen.marketX, g.worldGen.marketZ) + 1;
        diamond(u, g.worldGen.marketX + 0.5f, my + 3.2f + bob, g.worldGen.marketZ + 0.5f, 0xff5fe07a, time);
        Quests.Quest q = g.quests.active();
        if (q != null && q.bp != null && !q.bp.cells.isEmpty()) {
            int[] c = q.bp.cells.get(0);
            diamond(u, c[0] + 0.5f, c[1] + 3.5f + bob, c[2] + 0.5f, 0xff40a8ff, time);
        }
    }

    private void diamond(BoxBatch u, float x, float y, float z, int col, float time) {
        u.push(); u.identity(); u.translate(x, y, z); u.rotY(time * 1.5f); u.rotate(0, 0.785f, 0.785f);
        u.cube(0, 0, 0, 0.35f, 0.35f, 0.35f, col, W);
        u.pop();
    }

    /** Renk yardımcıları. */
    static final class TrColor {
        static int shade(int c, float k) {
            int r = Math.min(255, (int) (((c >> 16) & 0xff) * k)), g = Math.min(255, (int) (((c >> 8) & 0xff) * k)), b = Math.min(255, (int) ((c & 0xff) * k));
            return (c & 0xff000000) | (r << 16) | (g << 8) | b;
        }
        static int lerp(int a, int b, float t) {
            t = GameMath.clamp(t, 0, 1);
            int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff, br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
            return 0xff000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
        }
    }
}
