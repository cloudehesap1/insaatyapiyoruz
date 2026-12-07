package com.brickforge.game.render;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.util.Log;

import com.brickforge.game.core.ChunkMesher;
import com.brickforge.game.core.Game;
import com.brickforge.game.core.GameMath;
import com.brickforge.game.core.Particles;
import com.brickforge.game.core.TextureAtlas;
import com.brickforge.game.core.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.HashMap;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 3.0 görüntüleyici. Oyun döngüsü de bu iş parçacığında, "synchronized(game)" altında çalışır.
 * Chunk tabanlı çizim, görüş konisi ayıklama, gölge haritası, gökyüzü, su, parçacıklar.
 */
public final class GLRenderer implements GLSurfaceView.Renderer {
    private static final String TAG = "BrickForge";

    public interface Host {
        boolean isPaused();
        boolean isAttract();
        int quality();
        void onLoadProgress(float p);
        void playSounds(Game g);
        void onFrameStats(float fps);
    }

    private final Game game;
    private final Host host;

    private Program chunkProg, waterProg, boxProg, shadowProg, skyProg, partProg;
    private int atlasTex, shadowTex, shadowFbo, shadowSize, quadIbo, skyVbo, partVbo, lineVbo;
    private boolean shadowOk;

    private World worldRef;
    private final int nChunks = World.CX * World.CY * World.CZ;
    private final int[] vboO = new int[nChunks], cntO = new int[nChunks], vboT = new int[nChunks], cntT = new int[nChunks], vboW = new int[nChunks], cntW = new int[nChunks];
    private final int[] builtVersion = new int[nChunks];
    private final boolean[] built = new boolean[nChunks];
    private boolean loading;
    private int loadCursor;
    private final ChunkMesher mesher = new ChunkMesher();
    private ByteBuffer meshBytes = ByteBuffer.allocateDirect(28 * 4 * 8192).order(ByteOrder.nativeOrder());

    private final BoxBatch lit = new BoxBatch(), unlit = new BoxBatch(), transp = new BoxBatch(), crack = new BoxBatch();
    private final SceneDrawer scene = new SceneDrawer();
    private FloatBuffer partBuf, lineBuf;
    private final float[] partData = new float[Particles.MAX * 8], lineData = new float[Particles.MAX * 16];

    private int width = 1, height = 1;
    private long lastNs;
    private float time, fpsAcc;
    private int fpsFrames;

    private final float[] lightVP = new float[16], lightView = new float[16], lightProj = new float[16];
    private final float[] planes = new float[24];
    private final float[] sunDir = new float[3], lightDir = new float[3];
    private final float[] skyTop = new float[3], skyHor = new float[3], sunCol = new float[3], skyAmb = new float[3], groundAmb = new float[3];
    private float lanternOn, nightK;
    private boolean useShadow;

    public GLRenderer(Game game, Host host) { this.game = game; this.host = host; }

    // ------------------------------------------------------------------ kurulum
    @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        chunkProg = new Program(Shaders.CHUNK_VS, Shaders.CHUNK_FS);
        waterProg = new Program(Shaders.CHUNK_VS, Shaders.WATER_FS);
        boxProg = new Program(Shaders.BOX_VS, Shaders.BOX_FS);
        shadowProg = new Program(Shaders.SHADOW_VS, Shaders.SHADOW_FS);
        skyProg = new Program(Shaders.SKY_VS, Shaders.SKY_FS);
        partProg = new Program(Shaders.PART_VS, Shaders.PART_FS);
        createAtlas();
        createQuadIndices();
        float[] tri = {-1, -1, 3, -1, -1, 3};
        int[] b = new int[3];
        GLES30.glGenBuffers(3, b, 0);
        skyVbo = b[0]; partVbo = b[1]; lineVbo = b[2];
        FloatBuffer fb = ByteBuffer.allocateDirect(tri.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(tri).flip();
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, tri.length * 4, fb, GLES30.GL_STATIC_DRAW);
        partBuf = ByteBuffer.allocateDirect(partData.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        lineBuf = ByteBuffer.allocateDirect(lineData.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        lit.init(); unlit.init(); transp.init(); crack.init();
        shadowSize = 0;
        ensureShadow();
        // bağlam yeniden oluşturulduysa bütün chunk'lar yeniden yüklenir
        java.util.Arrays.fill(vboO, 0); java.util.Arrays.fill(vboT, 0); java.util.Arrays.fill(vboW, 0);
        java.util.Arrays.fill(cntO, 0); java.util.Arrays.fill(cntT, 0); java.util.Arrays.fill(cntW, 0);
        java.util.Arrays.fill(built, false);
        worldRef = null;
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        lastNs = 0;
    }

    @Override public void onSurfaceChanged(GL10 unused, int w, int h) {
        width = Math.max(1, w); height = Math.max(1, h);
        synchronized (game) { game.aspect = width / (float) height; }
    }

    private void createAtlas() {
        TextureAtlas atlas = new TextureAtlas();
        ByteBuffer bb = ByteBuffer.allocateDirect(TextureAtlas.SIZE * TextureAtlas.SIZE * 4).order(ByteOrder.nativeOrder());
        for (int c : atlas.px) {
            bb.put((byte) ((c >> 16) & 0xff)); bb.put((byte) ((c >> 8) & 0xff)); bb.put((byte) (c & 0xff)); bb.put((byte) ((c >>> 24) & 0xff));
        }
        bb.flip();
        int[] t = new int[1];
        GLES30.glGenTextures(1, t, 0);
        atlasTex = t[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTex);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, TextureAtlas.SIZE, TextureAtlas.SIZE, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bb);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, 4);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
    }

    private void createQuadIndices() {
        int quads = 16384;
        ShortBuffer sb = ByteBuffer.allocateDirect(quads * 6 * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int q = 0; q < quads; q++) {
            int v = q * 4;
            sb.put((short) v); sb.put((short) (v + 1)); sb.put((short) (v + 2));
            sb.put((short) v); sb.put((short) (v + 2)); sb.put((short) (v + 3));
        }
        sb.flip();
        int[] b = new int[1];
        GLES30.glGenBuffers(1, b, 0);
        quadIbo = b[0];
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadIbo);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, quads * 6 * 2, sb, GLES30.GL_STATIC_DRAW);
    }

    private void ensureShadow() {
        int q = host.quality();
        int want = q == 0 ? 16 : (q == 1 ? 1024 : 2048);
        if (want == shadowSize) return;
        if (shadowTex != 0) { GLES30.glDeleteTextures(1, new int[]{shadowTex}, 0); GLES30.glDeleteFramebuffers(1, new int[]{shadowFbo}, 0); }
        shadowSize = want;
        int[] t = new int[1];
        GLES30.glGenTextures(1, t, 0);
        shadowTex = t[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex);
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_DEPTH_COMPONENT24, want, want);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL);
        int[] f = new int[1];
        GLES30.glGenFramebuffers(1, f, 0);
        shadowFbo = f[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex, 0);
        GLES30.glDrawBuffers(1, new int[]{GLES30.GL_NONE}, 0);
        GLES30.glReadBuffer(GLES30.GL_NONE);
        shadowOk = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE;
        if (!shadowOk) Log.w(TAG, "Gölge FBO eksik; gölgeler kapalı");
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    // ------------------------------------------------------------------ chunk yönetimi
    private void resetChunks() {
        for (int i = 0; i < nChunks; i++) {
            if (vboO[i] != 0) GLES30.glDeleteBuffers(1, new int[]{vboO[i]}, 0);
            if (vboT[i] != 0) GLES30.glDeleteBuffers(1, new int[]{vboT[i]}, 0);
            if (vboW[i] != 0) GLES30.glDeleteBuffers(1, new int[]{vboW[i]}, 0);
            vboO[i] = vboT[i] = vboW[i] = cntO[i] = cntT[i] = cntW[i] = 0;
            built[i] = false;
        }
        loading = true;
        loadCursor = 0;
    }

    private void buildChunk(int c) {
        int cx = c % World.CX, cz = (c / World.CX) % World.CZ, cy = c / (World.CX * World.CZ);
        builtVersion[c] = worldRef.chunkVersion[c];
        worldRef.chunkDirty[c] = false;
        mesher.build(worldRef, cx, cy, cz);
        cntO[c] = upload(c, vboO, mesher.opaque);
        cntT[c] = upload(c, vboT, mesher.transparent);
        cntW[c] = upload(c, vboW, mesher.water);
        built[c] = true;
    }

    private int upload(int c, int[] arr, ChunkMesher.Buf buf) {
        int quads = Math.min(buf.quads(), 16384);
        if (quads == 0) return 0;
        if (arr[c] == 0) { int[] b = new int[1]; GLES30.glGenBuffers(1, b, 0); arr[c] = b[0]; }
        int bytes = quads * 4 * ChunkMesher.STRIDE_INTS * 4;
        if (meshBytes.capacity() < bytes) meshBytes = ByteBuffer.allocateDirect(bytes * 2).order(ByteOrder.nativeOrder());
        meshBytes.clear();
        IntBuffer ib = meshBytes.asIntBuffer();
        ib.put(buf.data, 0, quads * 4 * ChunkMesher.STRIDE_INTS);
        meshBytes.limit(bytes);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, arr[c]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, bytes, meshBytes, GLES30.GL_STATIC_DRAW);
        return quads;
    }

    private void updateChunks() {
        if (loading) {
            long t0 = System.nanoTime();
            while (loadCursor < nChunks && System.nanoTime() - t0 < 30_000_000L) buildChunk(loadCursor++);
            host.onLoadProgress(loadCursor / (float) nChunks);
            if (loadCursor >= nChunks) loading = false;
            return;
        }
        // kirli chunk'ları oyuncuya yakın olandan başlayarak yeniden ör
        int budget = 6;
        for (int pass = 0; pass < 2 && budget > 0; pass++) {
            for (int c = 0; c < nChunks && budget > 0; c++) {
                if (!worldRef.chunkDirty[c] && builtVersion[c] == worldRef.chunkVersion[c]) continue;
                int cx = c % World.CX, cz = (c / World.CX) % World.CZ;
                float dx = cx * World.CS + 8 - game.player.x, dz = cz * World.CS + 8 - game.player.z;
                boolean near = dx * dx + dz * dz < 40 * 40;
                if (pass == 0 && !near) continue;
                buildChunk(c);
                budget--;
            }
        }
    }

    // ------------------------------------------------------------------ kare
    @Override public void onDrawFrame(GL10 unused) {
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 1 / 60f : (now - lastNs) / 1e9f;
        lastNs = now;
        if (dt > 0.1f) dt = 0.1f;
        time += dt;
        fpsAcc += dt; fpsFrames++;
        if (fpsAcc > 1f) { host.onFrameStats(fpsFrames / fpsAcc); fpsAcc = 0; fpsFrames = 0; }
        ensureShadow();
        synchronized (game) {
            if (game.world == null) {
                GLES30.glClearColor(0.08f, 0.09f, 0.11f, 1f);
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
                return;
            }
            if (game.world != worldRef) { worldRef = game.world; resetChunks(); }
            updateChunks();
            if (!loading) {
                if (host.isAttract()) game.updateAttract(dt);
                else if (!host.isPaused()) { game.update(dt); game.ambient(dt); }
                else game.updateCameraOnly(dt);
                host.playSounds(game);
            }
            render();
        }
    }

    private void computeLighting() {
        float s = game.time.sunHeight();
        float dl = game.time.daylight();
        nightK = 1f - dl;
        float ss = GameMath.clamp(1f - Math.abs(s) / 0.32f, 0, 1) * (s > -0.25f ? 1f : 0f);
        float cl = game.time.cloud, rn = game.time.rain;
        mix3(skyTop, 0.02f, 0.03f, 0.08f, 0.30f, 0.55f, 0.92f, dl);
        mixTo(skyTop, 0.32f, 0.34f, 0.60f, ss * 0.5f);
        mix3(skyHor, 0.05f, 0.06f, 0.12f, 0.72f, 0.83f, 0.95f, dl);
        mixTo(skyHor, 0.98f, 0.62f, 0.40f, ss * 0.75f);
        mix3(sunCol, 0.12f, 0.15f, 0.26f, 1.05f, 0.97f, 0.86f, dl);
        mixTo(sunCol, 1.15f, 0.62f, 0.32f, ss * 0.65f);
        mix3(skyAmb, 0.10f, 0.12f, 0.20f, 0.44f, 0.50f, 0.60f, dl);
        float gray = 0.55f * dl + 0.08f;
        mixTo(skyTop, gray * 0.85f, gray * 0.88f, gray * 0.95f, cl * 0.6f);
        mixTo(skyHor, gray, gray, gray * 1.02f, cl * 0.5f);
        scale3(sunCol, 1f - cl * 0.55f - rn * 0.15f);
        float ambBoost = 1f + cl * 0.15f;
        scale3(skyAmb, ambBoost * (1f - rn * 0.15f));
        groundAmb[0] = skyAmb[0] * 0.62f; groundAmb[1] = skyAmb[1] * 0.55f; groundAmb[2] = skyAmb[2] * 0.45f;
        game.time.sunDir(sunDir);
        if (s > -0.08f) { lightDir[0] = sunDir[0]; lightDir[1] = sunDir[1]; lightDir[2] = sunDir[2]; }
        else { lightDir[0] = -sunDir[0]; lightDir[1] = -sunDir[1]; lightDir[2] = -sunDir[2]; }
        if (lightDir[1] < 0.12f) {
            // ufka çok yakınken ışık yönünü yukarı kaldır (çok uzun gölgeleri önle)
            lightDir[1] = 0.12f;
            float l = (float) Math.sqrt(lightDir[0] * lightDir[0] + lightDir[1] * lightDir[1] + lightDir[2] * lightDir[2]);
            lightDir[0] /= l; lightDir[1] /= l; lightDir[2] /= l;
        }
        lanternOn = GameMath.clamp((0.55f - dl) * 2.2f, 0, 1) * 1.5f;
    }

    private static void mix3(float[] o, float r0, float g0, float b0, float r1, float g1, float b1, float t) {
        o[0] = r0 + (r1 - r0) * t; o[1] = g0 + (g1 - g0) * t; o[2] = b0 + (b1 - b0) * t;
    }

    private static void mixTo(float[] o, float r, float g, float b, float t) {
        o[0] += (r - o[0]) * t; o[1] += (g - o[1]) * t; o[2] += (b - o[2]) * t;
    }

    private static void scale3(float[] o, float k) { o[0] *= k; o[1] *= k; o[2] *= k; }

    private float viewDistance() {
        int q = host.quality();
        return q == 0 ? 56f : (q == 1 ? 84f : 120f);
    }

    private void render() {
        computeLighting();
        int q = host.quality();
        game.parts.budget = q == 0 ? 0.45f : (q == 1 ? 0.8f : 1f);
        useShadow = q > 0 && shadowOk && Math.abs(game.time.sunHeight()) > 0.04f;

        // dinamik nesneleri topla
        lit.begin(); unlit.begin(); transp.begin(); crack.begin();
        scene.draw(game, lit, unlit, transp, crack, time);
        lit.upload(); unlit.upload(); transp.upload(); crack.upload();

        // ışık matrisi
        float R = q == 2 ? 46f : 36f;
        float cx = (float) Math.floor(game.player.x), cy = (float) Math.floor(game.player.y), cz = (float) Math.floor(game.player.z);
        GameMath.lookAt(lightView, cx + lightDir[0] * 90, cy + lightDir[1] * 90, cz + lightDir[2] * 90, cx, cy, cz, 0, 1, 0);
        GameMath.ortho(lightProj, -R, R, -R, R, 10f, 190f);
        GameMath.mul(lightVP, lightProj, lightView);

        if (useShadow) shadowPass(cx, cz, R);

        // ana geçiş
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, width, height);
        GLES30.glClearColor(skyHor[0], skyHor[1], skyHor[2], 1f);
        GLES30.glDepthMask(true);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        drawSky();

        float vd = viewDistance();
        extractPlanes(game.viewProj);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTex);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);

        // opak chunk'lar
        chunkProg.use();
        setLighting(chunkProg, vd);
        chunkProg.m4("uVP", game.viewProj);
        chunkProg.f("uTime", time);
        chunkProg.f("uWater", 0f);
        chunkProg.f("uBlend", 0f);
        for (int c = 0; c < nChunks; c++) if (cntO[c] > 0 && visible(c, vd)) drawChunk(vboO[c], cntO[c], true);

        // kutular (opak)
        boxProg.use();
        setLighting(boxProg, vd);
        boxProg.m4("uVP", game.viewProj);
        boxProg.f("uUnlit", 0f); boxProg.f("uCrack", 0f);
        lit.draw(quadIbo, true);
        boxProg.f("uUnlit", 1f);
        unlit.draw(quadIbo, true);

        // saydam: su, cam, önizleme, parçacıklar
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDepthMask(false);
        waterProg.use();
        setLighting(waterProg, vd);
        waterProg.m4("uVP", game.viewProj);
        waterProg.f("uTime", time);
        waterProg.f("uWater", 1f);
        waterProg.v3("uSkyTop", skyTop);
        for (int c = 0; c < nChunks; c++) if (cntW[c] > 0 && visible(c, vd)) drawChunk(vboW[c], cntW[c], true);
        // cam ve pencereler
        chunkProg.use();
        chunkProg.f("uBlend", 1f);
        for (int c = 0; c < nChunks; c++) if (cntT[c] > 0 && visible(c, vd)) drawChunk(vboT[c], cntT[c], true);
        chunkProg.f("uBlend", 0f);

        boxProg.use();
        boxProg.f("uUnlit", 0f); boxProg.f("uCrack", 0f);
        transp.draw(quadIbo, true);
        boxProg.f("uCrack", Math.max(0.05f, game.breakProgress));
        crack.draw(quadIbo, true);
        boxProg.f("uCrack", 0f);

        drawParticles();
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void shadowPass(float cx, float cz, float R) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo);
        GLES30.glViewport(0, 0, shadowSize, shadowSize);
        GLES30.glDepthMask(true);
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL);
        GLES30.glPolygonOffset(2.0f, 4.0f);
        shadowProg.use();
        shadowProg.m4("uLightVP", lightVP);
        float rr = R + 16;
        for (int c = 0; c < nChunks; c++) {
            if (cntO[c] <= 0) continue;
            int ccx = c % World.CX, ccz = (c / World.CX) % World.CZ;
            float mx = ccx * World.CS + 8, mz = ccz * World.CS + 8;
            if (Math.abs(mx - cx) > rr + 8 || Math.abs(mz - cz) > rr + 8) continue;
            drawChunk(vboO[c], cntO[c], false);
        }
        lit.draw(quadIbo, false);
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    private void drawChunk(int vbo, int quads, boolean all) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        int stride = ChunkMesher.STRIDE_INTS * 4;
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0);
        if (all) {
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 12);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, stride, 20);
            GLES30.glEnableVertexAttribArray(3);
            GLES30.glVertexAttribPointer(3, 4, GLES30.GL_UNSIGNED_BYTE, true, stride, 24);
        } else {
            GLES30.glDisableVertexAttribArray(1);
            GLES30.glDisableVertexAttribArray(2);
            GLES30.glDisableVertexAttribArray(3);
        }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadIbo);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, quads * 6, GLES30.GL_UNSIGNED_SHORT, 0);
    }

    private void setLighting(Program p, float vd) {
        p.i("uTex", 0);
        p.i("uShadow", 1);
        p.v3("uSunDir", lightDir);
        p.v3("uSunCol", sunCol);
        p.v3("uSkyAmb", skyAmb);
        p.v3("uGroundAmb", groundAmb);
        p.v3("uFogCol", skyHor);
        p.f("uFogDensity", 1.5f / vd);
        p.v3f("uCamPos", game.cam.ex, game.cam.ey, game.cam.ez);
        p.f("uShadowOn", useShadow ? 1f : 0f);
        p.f("uShadowTexel", 1f / Math.max(16, shadowSize));
        p.m4("uLightVP", lightVP);
        p.v3f("uLantern", game.player.x, game.player.y + 1.3f, game.player.z);
        p.f("uLanternOn", lanternOn);
    }

    private void drawSky() {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(false);
        skyProg.use();
        skyProg.m4("uInvVP", game.invViewProj);
        skyProg.v3f("uCamPos", game.cam.ex, game.cam.ey, game.cam.ez);
        skyProg.v3("uSunDir", sunDir);
        skyProg.v3("uSkyTop", skyTop);
        skyProg.v3("uSkyHorizon", skyHor);
        skyProg.v3("uSunCol", sunCol);
        skyProg.f("uTime", time);
        skyProg.f("uCloud", game.time.cloud);
        skyProg.f("uNight", nightK);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0);
        GLES30.glDisableVertexAttribArray(1);
        GLES30.glDisableVertexAttribArray(2);
        GLES30.glDisableVertexAttribArray(3);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(true);
    }

    private void drawParticles() {
        Particles p = game.parts;
        int n = 0, nl = 0;
        float light = 0.35f + 0.65f * (1f - nightK);
        for (int i = 0; i < p.count; i++) {
            float lifeK = p.life[i] / p.maxLife[i];
            float a = p.a[i];
            int t = p.type[i];
            if (t == Particles.P_DUST || t == Particles.P_SMOKE) a *= Math.min(1f, lifeK * 1.5f);
            else if (t == Particles.P_FIRE) a *= lifeK;
            else if (lifeK < 0.3f) a *= lifeK / 0.3f;
            if (t == Particles.P_RAIN) {
                int o = nl * 16;
                lineData[o] = p.px[i]; lineData[o + 1] = p.py[i]; lineData[o + 2] = p.pz[i];
                lineData[o + 3] = p.r[i]; lineData[o + 4] = p.g[i]; lineData[o + 5] = p.b[i]; lineData[o + 6] = a; lineData[o + 7] = 1;
                lineData[o + 8] = p.px[i] - p.vx[i] * 0.035f; lineData[o + 9] = p.py[i] - p.vy[i] * 0.035f; lineData[o + 10] = p.pz[i] - p.vz[i] * 0.035f;
                lineData[o + 11] = p.r[i]; lineData[o + 12] = p.g[i]; lineData[o + 13] = p.b[i]; lineData[o + 14] = a * 0.3f; lineData[o + 15] = 1;
                nl++;
                continue;
            }
            int o = n * 8;
            partData[o] = p.px[i]; partData[o + 1] = p.py[i]; partData[o + 2] = p.pz[i];
            partData[o + 3] = p.r[i]; partData[o + 4] = p.g[i]; partData[o + 5] = p.b[i]; partData[o + 6] = a;
            boolean emissive = t == Particles.P_FIRE || t == Particles.P_SPARK;
            partData[o + 7] = emissive ? -p.size[i] : p.size[i];
            n++;
        }
        partProg.use();
        partProg.m4("uVP", game.viewProj);
        partProg.f("uScreenH", height);
        partProg.v3f("uLightMul", light, light, light * 1.02f);
        GLES30.glDisableVertexAttribArray(3);
        if (n > 0) {
            partBuf.clear(); partBuf.put(partData, 0, n * 8); partBuf.flip();
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, partVbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 32, partBuf, GLES30.GL_STREAM_DRAW);
            bindPart();
            partProg.f("uLines", 0f);
            GLES30.glDrawArrays(GLES30.GL_POINTS, 0, n);
        }
        if (nl > 0) {
            lineBuf.clear(); lineBuf.put(lineData, 0, nl * 16); lineBuf.flip();
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, lineVbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, nl * 64, lineBuf, GLES30.GL_STREAM_DRAW);
            bindPart();
            partProg.f("uLines", 1f);
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, nl * 2);
        }
    }

    private void bindPart() {
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 32, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 32, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, 32, 28);
    }

    // ------------------------------------------------------------------ ayıklama
    private void extractPlanes(float[] m) {
        for (int i = 0; i < 6; i++) {
            int row = i / 2;
            float sgn = (i % 2 == 0) ? 1 : -1;
            float a = m[3] + sgn * m[row], b = m[7] + sgn * m[4 + row], c = m[11] + sgn * m[8 + row], d = m[15] + sgn * m[12 + row];
            float l = (float) Math.sqrt(a * a + b * b + c * c);
            planes[i * 4] = a / l; planes[i * 4 + 1] = b / l; planes[i * 4 + 2] = c / l; planes[i * 4 + 3] = d / l;
        }
    }

    private boolean visible(int c, float vd) {
        int cx = c % World.CX, cz = (c / World.CX) % World.CZ, cy = c / (World.CX * World.CZ);
        float x0 = cx * World.CS, y0 = cy * World.CS, z0 = cz * World.CS;
        float mx = x0 + 8 - game.cam.ex, mz = z0 + 8 - game.cam.ez;
        if (mx * mx + mz * mz > (vd + 12) * (vd + 12)) return false;
        for (int i = 0; i < 6; i++) {
            float a = planes[i * 4], b = planes[i * 4 + 1], cc = planes[i * 4 + 2], d = planes[i * 4 + 3];
            float px = a >= 0 ? x0 + World.CS : x0, py = b >= 0 ? y0 + World.CS : y0, pz = cc >= 0 ? z0 + World.CS : z0;
            if (a * px + b * py + cc * pz + d < 0) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ gölgelendirici programı
    static final class Program {
        final int id;
        private final HashMap<String, Integer> loc = new HashMap<>();
        private final float[] v3 = new float[3];

        Program(String vs, String fs) {
            int v = compile(GLES30.GL_VERTEX_SHADER, vs), f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
            id = GLES30.glCreateProgram();
            GLES30.glAttachShader(id, v);
            GLES30.glAttachShader(id, f);
            GLES30.glLinkProgram(id);
            int[] ok = new int[1];
            GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) Log.e(TAG, "Program bağlanamadı: " + GLES30.glGetProgramInfoLog(id));
        }

        private static int compile(int type, String src) {
            int s = GLES30.glCreateShader(type);
            GLES30.glShaderSource(s, src);
            GLES30.glCompileShader(s);
            int[] ok = new int[1];
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) Log.e(TAG, "Gölgelendirici derlenemedi: " + GLES30.glGetShaderInfoLog(s));
            return s;
        }

        void use() { GLES30.glUseProgram(id); }

        int l(String n) {
            Integer i = loc.get(n);
            if (i == null) { i = GLES30.glGetUniformLocation(id, n); loc.put(n, i); }
            return i;
        }

        void f(String n, float v) { int i = l(n); if (i >= 0) GLES30.glUniform1f(i, v); }
        void i(String n, int v) { int i = l(n); if (i >= 0) GLES30.glUniform1i(i, v); }
        void v3(String n, float[] v) { int i = l(n); if (i >= 0) GLES30.glUniform3f(i, v[0], v[1], v[2]); }
        void v3f(String n, float a, float b, float c) { int i = l(n); if (i >= 0) GLES30.glUniform3f(i, a, b, c); }
        void m4(String n, float[] m) { int i = l(n); if (i >= 0) GLES30.glUniformMatrix4fv(i, 1, false, m, 0); }
    }
}
