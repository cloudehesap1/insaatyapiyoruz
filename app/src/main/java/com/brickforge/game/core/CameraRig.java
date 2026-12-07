package com.brickforge.game.core;

/** Üçüncü şahıs kamera: oyuncuyu takip eder, sürükle-döndür, iki parmakla yakınlaştır, duvarlara girmez. */
public final class CameraRig {
    public float yaw = (float) Math.PI, pitch = 0.42f;   // yaw: kameranın oyuncuya baktığı yön
    public float distance = 6.5f, distTarget = 6.5f;
    public float ex, ey, ez;                             // göz konumu
    public float tx, ty, tz;                             // bakılan nokta
    public float fx, fy, fz;                             // ileri vektör
    public boolean buildMode;
    public float sensitivity = 1f;
    private float smoothX, smoothY, smoothZ;
    private boolean init;
    private final VoxelRay ray = new VoxelRay();

    public void rotate(float dxPixels, float dyPixels) {
        yaw -= dxPixels * 0.0055f * sensitivity;
        pitch += dyPixels * 0.0045f * sensitivity;
        pitch = GameMath.clamp(pitch, -0.35f, 1.35f);
    }

    public void zoom(float factor) {
        distTarget = GameMath.clamp(distTarget / factor, 2.2f, 16f);
    }

    public void update(float dt, World w, float px, float py, float pz, float headH) {
        float k = init ? Math.min(1f, dt * 12f) : 1f;
        init = true;
        smoothX += (px - smoothX) * k;
        smoothY += (py - smoothY) * Math.min(1f, dt * 9f + (Math.abs(py - smoothY) > 3 ? 1 : 0));
        smoothZ += (pz - smoothZ) * k;
        float want = buildMode ? Math.min(distTarget, 5.0f) : distTarget;
        distance += (want - distance) * Math.min(1f, dt * 8f);

        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        // bakış yönü (kameradan hedefe)
        fx = (float) Math.sin(yaw) * cp; fz = (float) Math.cos(yaw) * cp; fy = -sp;
        // omuz üstü kaydırma: inşa modunda sağ omuz
        float rx = (float) Math.cos(yaw), rz = -(float) Math.sin(yaw);
        float shoulder = buildMode ? 0.85f : 0.35f;
        tx = smoothX - rx * shoulder;
        ty = smoothY + headH + (buildMode ? 0.35f : 0.1f);
        tz = smoothZ - rz * shoulder;

        float d = distance;
        // kamera çarpışması: hedeften geriye ışın
        if (ray.cast(w, tx, ty, tz, -fx, -fy, -fz, d + 0.3f, 1)) d = Math.max(0.6f, ray.dist - 0.3f);
        ex = tx - fx * d; ey = ty - fy * d; ez = tz - fz * d;
        // zemine gömülmesin
        int b = w.get(GameMath.floor(ex), GameMath.floor(ey), GameMath.floor(ez));
        if (b != Blocks.AIR && b != Blocks.WATER && Blocks.OPAQUE[b]) ey = GameMath.floor(ey) + 1.1f;
    }

    public void snap() { init = false; }
}
