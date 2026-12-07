package com.brickforge.game.core;

/** Voxel karakterin prosedürel animasyon pozu: yürüme, koşma, geri yürüme, zıplama, eğilme ve iş animasyonları. */
public final class CharacterPose {
    public float bodyBob, torsoLean, torsoTwist, headPitch;
    public float legL, legR, kneeL, kneeR;
    public float armLx, armLz, armRx, armRz;
    public float crouch;      // 0..1
    public boolean sitting;
    public float itemTilt;    // eldeki aletin ek açısı

    private static float ease(float t) { return t < 0.5f ? 2 * t * t : 1 - (float) Math.pow(-2 * t + 2, 2) / 2; }

    public void compute(Player p, float time) {
        bodyBob = torsoLean = torsoTwist = headPitch = 0;
        legL = legR = kneeL = kneeR = 0;
        armLx = armRx = 0; armLz = 0.08f; armRz = -0.08f;
        crouch = p.crouch ? 1f : 0f;
        sitting = p.driving;
        itemTilt = 0;

        if (p.driving) {
            legL = legR = -1.45f; kneeL = kneeR = 1.4f;
            armLx = armRx = -0.95f;
            armLz = 0.15f; armRz = -0.15f;
            return;
        }
        float spd = Math.min(1f, p.speedNow / Player.RUN);
        float ph = p.walkPhase * (p.backward ? -1f : 1f);
        float swing = (float) Math.sin(ph) * (0.35f + spd * 0.55f);
        if (p.speedNow > 0.3f && p.onGround) {
            legL = swing; legR = -swing;
            kneeL = Math.max(0, -(float) Math.sin(ph + 0.6f)) * 0.6f * (0.5f + spd);
            kneeR = Math.max(0, (float) Math.sin(ph + 0.6f)) * 0.6f * (0.5f + spd);
            armLx = -swing * 0.8f; armRx = swing * 0.8f;
            bodyBob = Math.abs((float) Math.cos(ph)) * 0.06f * (0.5f + spd);
            torsoLean = spd * 0.18f * (p.backward ? -0.5f : 1f);
        } else {
            // nefes alma
            bodyBob = (float) Math.sin(time * 2.2f) * 0.012f;
            armLz = 0.08f + (float) Math.sin(time * 2.2f) * 0.02f;
            armRz = -armLz;
        }
        if (!p.onGround && !p.inWater) {
            legL = -0.5f; legR = 0.3f; kneeL = 0.8f; kneeR = 0.3f;
            armLx = -0.4f; armRx = -0.4f; armLz = 0.5f; armRz = -0.5f;
        }
        if (p.inWater) { armLz = 0.9f + (float) Math.sin(time * 4) * 0.4f; armRz = -armLz; legL = (float) Math.sin(time * 5) * 0.4f; legR = -legL; }
        if (crouch > 0) { torsoLean += 0.35f; legL -= 0.6f; legR -= 0.6f; kneeL += 1.0f; kneeR += 1.0f; bodyBob -= 0.25f; }

        if (p.carrying > 0 && p.action == Player.A_NONE) { armLx = armRx = -1.25f; armLz = 0.12f; armRz = -0.12f; }

        float t = p.actionDur > 0 ? GameMath.clamp(p.actionTime / p.actionDur, 0, 1) : 0;
        float s = (float) Math.sin(t * Math.PI);
        switch (p.action) {
            case Player.A_DIG: // kürek: aşağı it, kaldır
                armRx = -0.5f - s * 0.7f; armLx = -0.9f - s * 0.5f; armRz = -0.2f; armLz = 0.25f;
                torsoLean += 0.15f + s * 0.35f; itemTilt = -s * 0.6f;
                legL -= s * 0.25f; kneeL += s * 0.4f;
                break;
            case Player.A_PICK: // kazma: tepeden vur
                armRx = -2.7f + ease(t) * 2.4f; armLx = armRx + 0.15f; armRz = -0.1f; armLz = 0.1f;
                torsoLean += -0.15f + ease(t) * 0.45f;
                break;
            case Player.A_HAMMER: // balyoz: iki elle tepeden
                armRx = armLx = -3.0f + ease(t) * 2.7f; armRz = -0.05f; armLz = 0.05f;
                torsoLean += -0.25f + ease(t) * 0.6f; legL -= 0.2f; kneeL += 0.3f; kneeR += 0.3f;
                break;
            case Player.A_MIX: { // dairesel karıştırma
                float c = (float) Math.cos(t * Math.PI * 2), sn = (float) Math.sin(t * Math.PI * 2);
                armRx = -1.0f + sn * 0.35f; armLx = -1.1f + sn * 0.3f; armRz = -0.2f + c * 0.25f; armLz = 0.2f + c * 0.25f;
                torsoLean += 0.35f; torsoTwist = c * 0.25f; itemTilt = -0.9f;
                break;
            }
            case Player.A_FILL: case Player.A_POUR: // dökme/doldurma
                armRx = armLx = -1.35f + s * 0.25f; armRz = -0.25f; armLz = 0.25f;
                torsoLean += 0.3f + s * 0.15f; itemTilt = s * 1.2f;
                break;
            case Player.A_PRESS: // sıkıştırma/düzleme: eğil, bastır
                armRx = armLx = -0.9f - s * 0.5f; torsoLean += 0.55f + s * 0.15f;
                legL -= 0.5f; legR -= 0.5f; kneeL += 0.9f; kneeR += 0.9f; bodyBob -= 0.2f;
                break;
            case Player.A_LIFT: // kalıp kaldırma / yük alma: çömel ve kalk
                torsoLean += 0.5f * (1 - t); armRx = armLx = -1.2f - (1 - t) * 0.3f;
                legL -= 0.7f * (1 - t); legR -= 0.7f * (1 - t); kneeL += 1.2f * (1 - t); kneeR += 1.2f * (1 - t); bodyBob -= 0.3f * (1 - t);
                break;
            case Player.A_PLACE: // uzan ve koy
                armRx = -0.4f - s * 1.1f; torsoLean += s * 0.2f;
                break;
            case Player.A_CRAFT: // tezgahta çekiçleme
                armRx = -1.6f + (float) Math.sin(t * Math.PI * 2) * 0.6f; armLx = -0.9f; torsoLean += 0.2f;
                break;
            default: break;
        }
    }
}
