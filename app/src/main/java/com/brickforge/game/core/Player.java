package com.brickforge.game.core;

import java.util.List;

/** Oyuncu karakteri: AABB fiziği, otomatik zıplama, animasyon durumu. */
public final class Player {
    public static final float W = 0.6f, H = 1.8f, H_CROUCH = 1.45f;
    public static final float WALK = 4.3f, RUN = 6.8f, CROUCH_SPEED = 1.9f, GRAVITY = 26f, JUMP_V = 8.6f;

    // animasyon eylemleri
    public static final int A_NONE = 0, A_DIG = 1, A_PICK = 2, A_MIX = 3, A_FILL = 4, A_LIFT = 5, A_PLACE = 6,
            A_HAMMER = 7, A_PRESS = 8, A_POUR = 9, A_CRAFT = 10;

    public float x, y, z, vx, vy, vz;
    public float yaw;               // karakterin baktığı yön (radyan, 0 = +z)
    public boolean onGround, inWater, crouch, running;
    public float moveX, moveZ;      // dünya uzayında istenen hareket (-1..1)
    public boolean jumpRequested;
    public boolean driving;
    public boolean backward;       // geri geri yürüme (kameraya dönük kalır)
    public float faceYaw;

    public int action = A_NONE;
    public float actionTime, actionDur;
    public float walkPhase, speedNow, airTime;
    public int carrying;            // taşınan tuğla sayısı (görsel)
    public float stepSoundTimer;
    public boolean stepEvent, landEvent, jumpEvent;
    public float lastFallSpeed;

    private final float[] boxes = new float[12];

    public float height() { return crouch ? H_CROUCH : H; }

    public void startAction(int a, float dur) {
        if (action == a && actionTime < actionDur * 0.6f) return;
        action = a; actionTime = 0; actionDur = dur;
    }

    public void update(float dt, World w, List<float[]> extra) {
        stepEvent = landEvent = jumpEvent = false;
        if (action != A_NONE) {
            actionTime += dt;
            if (actionTime >= actionDur) { action = A_NONE; actionTime = 0; }
        }
        if (driving) { vx = vz = vy = 0; speedNow = 0; return; }

        int feet = w.get(GameMath.floor(x), GameMath.floor(y + 0.4f), GameMath.floor(z));
        inWater = feet == Blocks.WATER;

        float ml = (float) Math.sqrt(moveX * moveX + moveZ * moveZ);
        float target = crouch ? CROUCH_SPEED : (running ? RUN : WALK);
        if (inWater) target *= 0.55f;
        if (backward) target *= 0.55f;
        float mx = 0, mz = 0;
        if (ml > 0.05f) {
            float k = Math.min(ml, 1f) / ml;
            mx = moveX * k * target; mz = moveZ * k * target;
            float want = backward ? faceYaw : (float) Math.atan2(moveX, moveZ);
            if (action == A_NONE || action == A_PLACE) yaw = GameMath.approachAngle(yaw, want, dt * 12f);
        }
        float accel = onGround ? 14f : 4f;
        vx += (mx - vx) * Math.min(1f, accel * dt);
        vz += (mz - vz) * Math.min(1f, accel * dt);

        if (inWater) {
            vy -= GRAVITY * 0.25f * dt;
            if (jumpRequested || ml > 0.05f && blockedAhead(w)) vy = Math.min(vy + 30f * dt, 3.2f);
            vy *= (1f - Math.min(1f, 2.5f * dt));
        } else {
            vy -= GRAVITY * dt;
            if (vy < -40f) vy = -40f;
        }
        if (jumpRequested && onGround && !inWater) { vy = JUMP_V; onGround = false; jumpEvent = true; }
        jumpRequested = false;

        // otomatik zıplama: önünde 1 blokluk basamak varsa
        if (onGround && ml > 0.2f && !crouch && blockedAhead(w) && canJumpOver(w)) { vy = JUMP_V; onGround = false; jumpEvent = true; }

        float fallSpeed = -vy;
        boolean wasGround = onGround;
        moveAxis(w, extra, 0, vx * dt);
        moveAxis(w, extra, 2, vz * dt);
        onGround = false;
        moveAxis(w, extra, 1, vy * dt);
        if (onGround && !wasGround && fallSpeed > 4f) { landEvent = true; lastFallSpeed = fallSpeed; }
        airTime = onGround ? 0 : airTime + dt;

        // dünyanın dışına düşmeyi engelle
        x = GameMath.clamp(x, 0.5f, World.SX - 0.5f);
        z = GameMath.clamp(z, 0.5f, World.SZ - 0.5f);
        if (y < 1) { y = w.topSolid(GameMath.floor(x), GameMath.floor(z)) + 1.01f; vy = 0; }

        speedNow = (float) Math.sqrt(vx * vx + vz * vz);
        walkPhase += speedNow * dt * 2.3f;
        if (onGround && speedNow > 0.8f) {
            stepSoundTimer -= dt * speedNow;
            if (stepSoundTimer <= 0) { stepSoundTimer = 1.6f; stepEvent = true; }
        }
    }

    private boolean blockedAhead(World w) {
        float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw);
        int bx = GameMath.floor(x + fx * 0.55f), bz = GameMath.floor(z + fz * 0.55f), by = GameMath.floor(y + 0.1f);
        int b = w.get(bx, by, bz);
        return b != Blocks.AIR && Blocks.SOLID[b] && w.collisionBoxes(bx, by, bz, boxes) > 0;
    }

    private boolean canJumpOver(World w) {
        float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw);
        int bx = GameMath.floor(x + fx * 0.55f), bz = GameMath.floor(z + fz * 0.55f), by = GameMath.floor(y + 0.1f);
        for (int dy = 1; dy <= 2; dy++) {
            int b = w.get(bx, by + dy, bz);
            if (b != Blocks.AIR && Blocks.SOLID[b]) return false;
        }
        int b0 = w.get(bx, by, bz);
        return Blocks.SHAPE[b0] != Blocks.S_FENCE;
    }

    /** Tek eksende hareket ve çarpışma çözümü. axis 0=x,1=y,2=z */
    private void moveAxis(World w, List<float[]> extra, int axis, float d) {
        if (d == 0) return;
        float hw = W / 2f, h = height();
        float minX = x - hw, maxX = x + hw, minY = y, maxY = y + h, minZ = z - hw, maxZ = z + hw;
        if (axis == 0) { minX += d; maxX += d; }
        else if (axis == 1) { minY += d; maxY += d; }
        else { minZ += d; maxZ += d; }
        float best = d;
        int x0 = GameMath.floor(minX), x1 = GameMath.floor(maxX), y0 = GameMath.floor(minY), y1 = GameMath.floor(maxY - 0.001f);
        int z0 = GameMath.floor(minZ), z1 = GameMath.floor(maxZ);
        for (int bx = x0; bx <= x1; bx++) for (int by = y0; by <= y1; by++) for (int bz = z0; bz <= z1; bz++) {
            int n = w.collisionBoxes(bx, by, bz, boxes);
            for (int k = 0; k < n; k++) {
                int o = k * 6;
                best = clip(axis, best, bx + boxes[o], by + boxes[o + 1], bz + boxes[o + 2], bx + boxes[o + 3], by + boxes[o + 4], bz + boxes[o + 5], hw, h);
            }
        }
        if (extra != null) for (float[] e : extra) best = clip(axis, best, e[0], e[1], e[2], e[3], e[4], e[5], hw, h);
        // basamak çıkma (yarım blok/merdiven)
        if (axis != 1 && Math.abs(best) < Math.abs(d) * 0.5f && onGroundish()) {
            float oldY = y;
            float stepUp = stepHeight(w, extra, axis, d);
            if (stepUp > 0 && stepUp <= 0.55f) {
                y = oldY + stepUp + 0.001f;
                if (axis == 0) x += d; else z += d;
                return;
            }
        }
        if (axis == 0) x += best;
        else if (axis == 1) {
            y += best;
            if (best != d) { if (d < 0) onGround = true; vy = 0; }
        } else z += best;
        if (axis == 0 && best != d) vx = 0;
        if (axis == 2 && best != d) vz = 0;
    }

    private boolean onGroundish() { return onGround || airTime < 0.1f; }

    private float stepHeight(World w, List<float[]> extra, int axis, float d) {
        float hw = W / 2f;
        float nx = x + (axis == 0 ? d : 0), nz = z + (axis == 2 ? d : 0);
        float top = y;
        int x0 = GameMath.floor(nx - hw), x1 = GameMath.floor(nx + hw), z0 = GameMath.floor(nz - hw), z1 = GameMath.floor(nz + hw);
        int by = GameMath.floor(y);
        for (int bx = x0; bx <= x1; bx++) for (int bz = z0; bz <= z1; bz++) {
            int n = w.collisionBoxes(bx, by, bz, boxes);
            for (int k = 0; k < n; k++) {
                int o = k * 6;
                float bxa = bx + boxes[o], bxb = bx + boxes[o + 3], bza = bz + boxes[o + 2], bzb = bz + boxes[o + 5];
                if (nx + hw <= bxa || nx - hw >= bxb || nz + hw <= bza || nz - hw >= bzb) continue;
                top = Math.max(top, by + boxes[o + 4]);
            }
        }
        float up = top - y;
        if (up <= 0) return 0;
        // üstte boşluk var mı
        int hy0 = GameMath.floor(top + 0.01f), hy1 = GameMath.floor(top + height());
        for (int bx = x0; bx <= x1; bx++) for (int bz = z0; bz <= z1; bz++) for (int yy = hy0; yy <= hy1; yy++) {
            if (yy == by) continue;
            if (w.collisionBoxes(bx, yy, bz, boxes) > 0) return 0;
        }
        return up;
    }

    private float clip(int axis, float d, float ax0, float ay0, float az0, float ax1, float ay1, float az1, float hw, float h) {
        float minX = x - hw, maxX = x + hw, minY = y, maxY = y + h, minZ = z - hw, maxZ = z + hw;
        final float eps = 1e-4f;
        if (axis == 0) {
            if (maxY <= ay0 + eps || minY >= ay1 - eps || maxZ <= az0 + eps || minZ >= az1 - eps) return d;
            if (d > 0 && maxX <= ax0 + eps) d = Math.min(d, ax0 - maxX - eps);
            else if (d < 0 && minX >= ax1 - eps) d = Math.max(d, ax1 - minX + eps);
        } else if (axis == 1) {
            if (maxX <= ax0 + eps || minX >= ax1 - eps || maxZ <= az0 + eps || minZ >= az1 - eps) return d;
            if (d > 0 && maxY <= ay0 + eps) d = Math.min(d, ay0 - maxY - eps);
            else if (d < 0 && minY >= ay1 - eps) d = Math.max(d, ay1 - minY + eps);
        } else {
            if (maxX <= ax0 + eps || minX >= ax1 - eps || maxY <= ay0 + eps || minY >= ay1 - eps) return d;
            if (d > 0 && maxZ <= az0 + eps) d = Math.min(d, az0 - maxZ - eps);
            else if (d < 0 && minZ >= az1 - eps) d = Math.max(d, az1 - minZ + eps);
        }
        return d;
    }

    /** Oyuncu kutusu bir hücreyle kesişiyor mu (blok koyma kontrolü). */
    public boolean intersectsCell(int bx, int by, int bz) {
        float hw = W / 2f - 0.02f;
        return x + hw > bx && x - hw < bx + 1 && y + height() - 0.02f > by && y + 0.02f < by + 1 && z + hw > bz && z - hw < bz + 1;
    }
}
