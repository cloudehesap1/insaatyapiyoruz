package com.brickforge.game.render;

import android.opengl.GLES30;

import com.brickforge.game.core.GameMath;
import com.brickforge.game.core.TextureAtlas;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Her karede yeniden doldurulan kutu toplayıcı: karakter, istasyon, araç, düşen blok gibi bütün dinamik
 * nesneler CPU'da dönüştürülüp tek bir çizim çağrısıyla çizilir (çizim çağrısı sayısını düşük tutar).
 * Basit bir dönüşüm yığını sunar (push/pop/translate/rotate).
 */
final class BoxBatch {
    static final int FLOATS = 12; // pos3 nrm3 uv2 col4
    static final int MAX_QUADS = 16000;

    private final float[] data = new float[MAX_QUADS * 4 * FLOATS];
    private int quads;
    private FloatBuffer fb;
    private int vbo;

    private final float[][] stack = new float[24][16];
    private int sp;
    private final float[] tmp = new float[16], rot = new float[16];
    private final float[] p = new float[3];

    // birim küp: yüz başına 4 köşe (-0.5..0.5)
    private static final float[][][] FV = {
            {{-.5f, -.5f, .5f}, {-.5f, .5f, .5f}, {-.5f, .5f, -.5f}, {-.5f, -.5f, -.5f}},
            {{.5f, -.5f, -.5f}, {.5f, .5f, -.5f}, {.5f, .5f, .5f}, {.5f, -.5f, .5f}},
            {{-.5f, -.5f, .5f}, {-.5f, -.5f, -.5f}, {.5f, -.5f, -.5f}, {.5f, -.5f, .5f}},
            {{-.5f, .5f, -.5f}, {-.5f, .5f, .5f}, {.5f, .5f, .5f}, {.5f, .5f, -.5f}},
            {{-.5f, -.5f, -.5f}, {-.5f, .5f, -.5f}, {.5f, .5f, -.5f}, {.5f, -.5f, -.5f}},
            {{.5f, -.5f, .5f}, {.5f, .5f, .5f}, {-.5f, .5f, .5f}, {-.5f, -.5f, .5f}}};
    private static final float[][] FN = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
    private static final float[][] UV = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};

    void init() {
        int[] b = new int[1];
        GLES30.glGenBuffers(1, b, 0);
        vbo = b[0];
        fb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    void begin() { quads = 0; sp = 0; GameMath.identity(stack[0]); }
    int quads() { return quads; }

    void push() { if (sp < stack.length - 1) { System.arraycopy(stack[sp], 0, stack[sp + 1], 0, 16); sp++; } }
    void pop() { if (sp > 0) sp--; }
    void identity() { GameMath.identity(stack[sp]); }

    void translate(float x, float y, float z) {
        float[] m = stack[sp];
        m[12] += m[0] * x + m[4] * y + m[8] * z;
        m[13] += m[1] * x + m[5] * y + m[9] * z;
        m[14] += m[2] * x + m[6] * y + m[10] * z;
    }

    void rotate(float ry, float rx, float rz) {
        if (ry == 0 && rx == 0 && rz == 0) return;
        GameMath.model(rot, 0, 0, 0, ry, rx, rz, 1, 1, 1);
        GameMath.mul(tmp, stack[sp], rot);
        System.arraycopy(tmp, 0, stack[sp], 0, 16);
    }

    void rotY(float a) { rotate(a, 0, 0); }
    void rotX(float a) { rotate(0, a, 0); }
    void rotZ(float a) { rotate(0, 0, a); }

    /** Geçerli çerçevede merkezi (cx,cy,cz), boyutu (sx,sy,sz) olan kutu. */
    void cube(float cx, float cy, float cz, float sx, float sy, float sz, int argb, int tile) {
        cube(cx, cy, cz, sx, sy, sz, ((argb >> 16) & 0xff) / 255f, ((argb >> 8) & 0xff) / 255f, (argb & 0xff) / 255f, ((argb >>> 24) & 0xff) / 255f, tile);
    }

    void cube(float cx, float cy, float cz, float sx, float sy, float sz, float r, float g, float b, float a, int tile) {
        if (quads + 6 > MAX_QUADS) return;
        float[] m = stack[sp];
        float u0 = TextureAtlas.u0(tile) + 0.3f / TextureAtlas.SIZE, v0 = TextureAtlas.v0(tile) + 0.3f / TextureAtlas.SIZE;
        float us = 1f / TextureAtlas.GRID - 0.6f / TextureAtlas.SIZE;
        for (int f = 0; f < 6; f++) {
            float nx = m[0] * FN[f][0] + m[4] * FN[f][1] + m[8] * FN[f][2];
            float ny = m[1] * FN[f][0] + m[5] * FN[f][1] + m[9] * FN[f][2];
            float nz = m[2] * FN[f][0] + m[6] * FN[f][1] + m[10] * FN[f][2];
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nl > 0) { nx /= nl; ny /= nl; nz /= nl; }
            for (int i = 0; i < 4; i++) {
                float lx = cx + FV[f][i][0] * sx, ly = cy + FV[f][i][1] * sy, lz = cz + FV[f][i][2] * sz;
                int o = (quads * 4 + i) * FLOATS;
                data[o] = m[0] * lx + m[4] * ly + m[8] * lz + m[12];
                data[o + 1] = m[1] * lx + m[5] * ly + m[9] * lz + m[13];
                data[o + 2] = m[2] * lx + m[6] * ly + m[10] * lz + m[14];
                data[o + 3] = nx; data[o + 4] = ny; data[o + 5] = nz;
                data[o + 6] = u0 + UV[i][0] * us; data[o + 7] = v0 + UV[i][1] * us;
                data[o + 8] = r; data[o + 9] = g; data[o + 10] = b; data[o + 11] = a;
            }
            quads++;
        }
    }

    /** Dünya koordinatlarında eksen hizalı kutu (köşe noktalarıyla). */
    void aabb(float x0, float y0, float z0, float x1, float y1, float z1, int argb, int tile) {
        push(); identity();
        cube((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, x1 - x0, y1 - y0, z1 - z0, argb, tile);
        pop();
    }

    /** VBO'ya yükler; çizim için bağlama yapar. */
    void upload() {
        if (quads == 0) return;
        fb.clear();
        fb.put(data, 0, quads * 4 * FLOATS);
        fb.flip();
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quads * 4 * FLOATS * 4, fb, GLES30.GL_STREAM_DRAW);
    }

    /** upload() sonrası çağrılır. withAll=false ise yalnızca konum (gölge geçişi). */
    void draw(int quadIbo, boolean withAll) {
        if (quads == 0) return;
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        int stride = FLOATS * 4;
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0);
        if (withAll) {
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24);
            GLES30.glEnableVertexAttribArray(3);
            GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, stride, 32);
        } else {
            GLES30.glDisableVertexAttribArray(1);
            GLES30.glDisableVertexAttribArray(2);
            GLES30.glDisableVertexAttribArray(3);
        }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadIbo);
        int remaining = quads, first = 0;
        // 16 bit indeks sınırı: 16384 dörtgen = 65536 köşe; tek seferde en fazla 16000
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, remaining * 6, GLES30.GL_UNSIGNED_SHORT, first);
    }
}
