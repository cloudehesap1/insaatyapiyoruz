package com.brickforge.game.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.brickforge.game.core.Blocks;
import com.brickforge.game.core.Items;
import com.brickforge.game.core.TextureAtlas;

/** Eşya simgeleri: bloklar dokulu izometrik küp, aletler vektör çizim. Hepsi kodla üretilir. */
final class Icons {
    private static final int S = 96;
    private static final Bitmap[] cache = new Bitmap[Items.COUNT];
    private static Bitmap[] tiles;

    private Icons() {}

    private static void initTiles() {
        if (tiles != null) return;
        TextureAtlas atlas = new TextureAtlas();
        Bitmap all = Bitmap.createBitmap(atlas.px, TextureAtlas.SIZE, TextureAtlas.SIZE, Bitmap.Config.ARGB_8888);
        tiles = new Bitmap[Blocks.T_COUNT];
        for (int t = 0; t < Blocks.T_COUNT; t++) {
            int x = (t % TextureAtlas.GRID) * TextureAtlas.TILE, y = (t / TextureAtlas.GRID) * TextureAtlas.TILE;
            tiles[t] = Bitmap.createBitmap(all, x, y, TextureAtlas.TILE, TextureAtlas.TILE);
        }
    }

    static synchronized Bitmap get(int item) {
        if (item <= 0 || item >= Items.COUNT) return null;
        if (cache[item] != null) return cache[item];
        initTiles();
        Bitmap b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int blk = Items.BLOCK[item];
        int kind = Items.KIND[item];
        if (kind == Items.K_BLOCK && blk > 0 || (kind == Items.K_RESOURCE && blk > 0 && item != Items.BETON_HARCI)) {
            cube(c, Blocks.TILE_TOP[blk], Blocks.TILE_SIDE[blk], Blocks.SHAPE[blk]);
        } else if (kind == Items.K_TOOL) {
            tool(c, item);
        } else if (kind == Items.K_KIT) {
            crate(c, Items.COLOR[item]);
        } else {
            blob(c, item);
        }
        cache[item] = b;
        return b;
    }

    private static void face(Canvas c, Bitmap tile, float[] dst, float bright) {
        Matrix m = new Matrix();
        float n = TextureAtlas.TILE;
        float[] src = {0, 0, n, 0, n, n, 0, n};
        m.setPolyToPoly(src, 0, dst, 0, 4);
        Paint p = new Paint();
        p.setFilterBitmap(false);
        ColorMatrix cm = new ColorMatrix();
        cm.setScale(bright, bright, bright, 1f);
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        c.drawBitmap(tile, m, p);
    }

    private static void cube(Canvas c, int top, int side, int shape) {
        float cx = S / 2f, w = S * 0.42f, h = S * 0.24f, d = S * 0.46f;
        float ty = S * 0.12f;
        if (shape == Blocks.S_SLAB) { ty += d * 0.5f; d *= 0.5f; }
        // üst yüz: eşkenar dörtgen
        face(c, tiles[top], new float[]{cx, ty, cx + w, ty + h, cx, ty + 2 * h, cx - w, ty + h}, 1.08f);
        // sol yüz
        face(c, tiles[side], new float[]{cx - w, ty + h, cx, ty + 2 * h, cx, ty + 2 * h + d, cx - w, ty + h + d}, 0.82f);
        // sağ yüz
        face(c, tiles[side], new float[]{cx, ty + 2 * h, cx + w, ty + h, cx + w, ty + h + d, cx, ty + 2 * h + d}, 0.66f);
    }

    private static void crate(Canvas c, int color) {
        cube(c, Blocks.T_DEPO_TOP, Blocks.T_DEPO, Blocks.S_CUBE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawRoundRect(new RectF(S * 0.56f, S * 0.56f, S * 0.94f, S * 0.94f), S * 0.08f, S * 0.08f, p);
        p.setColor(0xffffffff);
        p.setStrokeWidth(S * 0.05f);
        c.drawLine(S * 0.66f, S * 0.75f, S * 0.84f, S * 0.75f, p);
        c.drawLine(S * 0.75f, S * 0.66f, S * 0.75f, S * 0.84f, p);
    }

    private static void blob(Canvas c, int item) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int col = Items.COLOR[item];
        if (item == Items.SU) {
            bucket(c, true);
            return;
        }
        if (item == Items.YAS_KERPIC || item == Items.YAS_TUGLA) {
            p.setColor(col);
            c.drawRoundRect(new RectF(S * 0.14f, S * 0.38f, S * 0.86f, S * 0.68f), S * 0.06f, S * 0.06f, p);
            p.setColor(0x33ffffff);
            c.drawRect(S * 0.18f, S * 0.40f, S * 0.82f, S * 0.46f, p);
            p.setColor(0xff4fa3e0);
            c.drawCircle(S * 0.78f, S * 0.28f, S * 0.07f, p);
            return;
        }
        // çamur/harç: kova içinde
        if (item == Items.CAMUR_TOPRAK || item == Items.CAMUR_KIL || item == Items.HARC || item == Items.BETON_HARCI) {
            bucket(c, false);
            p.setColor(col);
            c.drawOval(new RectF(S * 0.24f, S * 0.24f, S * 0.76f, S * 0.42f), p);
            p.setColor(0x33ffffff);
            c.drawOval(new RectF(S * 0.34f, S * 0.27f, S * 0.5f, S * 0.33f), p);
            return;
        }
        p.setColor(col);
        c.drawCircle(S / 2f, S / 2f, S * 0.3f, p);
    }

    private static void bucket(Canvas c, boolean water) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path b = new Path();
        b.moveTo(S * 0.22f, S * 0.32f); b.lineTo(S * 0.78f, S * 0.32f); b.lineTo(S * 0.7f, S * 0.86f); b.lineTo(S * 0.3f, S * 0.86f); b.close();
        p.setColor(0xff9aa6b2); c.drawPath(b, p);
        p.setColor(0xff6c7782); c.drawRect(S * 0.24f, S * 0.5f, S * 0.76f, S * 0.55f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(S * 0.04f); p.setColor(0xff5a636c);
        c.drawArc(new RectF(S * 0.22f, S * 0.1f, S * 0.78f, S * 0.56f), 180, 180, false, p);
        p.setStyle(Paint.Style.FILL);
        if (water) { p.setColor(0xff3a8ad0); c.drawOval(new RectF(S * 0.24f, S * 0.27f, S * 0.76f, S * 0.4f), p); }
    }

    private static void tool(Canvas c, int item) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        int wood = 0xffa57746, metal = 0xffb6bec6, dark = 0xff50565c;
        switch (item) {
            case Items.KUREK: case Items.KARISTIRMA_KUREGI:
                p.setColor(wood); p.setStrokeWidth(S * 0.07f);
                c.drawLine(S * 0.25f, S * 0.2f, S * 0.62f, S * 0.62f, p);
                p.setColor(item == Items.KUREK ? metal : 0xff7a5532);
                c.save(); c.rotate(-41, S * 0.7f, S * 0.72f);
                c.drawRoundRect(new RectF(S * 0.58f, S * 0.58f, S * 0.82f, S * 0.92f), S * 0.05f, S * 0.05f, p);
                c.restore();
                p.setColor(dark); p.setStrokeWidth(S * 0.1f);
                c.drawLine(S * 0.2f, S * 0.15f, S * 0.28f, S * 0.24f, p);
                break;
            case Items.KAZMA:
                p.setColor(wood); p.setStrokeWidth(S * 0.07f);
                c.drawLine(S * 0.25f, S * 0.85f, S * 0.62f, S * 0.32f, p);
                p.setColor(metal); p.setStrokeWidth(S * 0.09f);
                Path h = new Path();
                h.moveTo(S * 0.3f, S * 0.18f); h.quadTo(S * 0.62f, S * 0.18f, S * 0.85f, S * 0.48f);
                p.setStyle(Paint.Style.STROKE); c.drawPath(h, p); p.setStyle(Paint.Style.FILL);
                break;
            case Items.BALYOZ:
                p.setColor(wood); p.setStrokeWidth(S * 0.08f);
                c.drawLine(S * 0.22f, S * 0.86f, S * 0.6f, S * 0.36f, p);
                p.setColor(dark);
                c.save(); c.rotate(37, S * 0.64f, S * 0.3f);
                c.drawRoundRect(new RectF(S * 0.44f, S * 0.18f, S * 0.86f, S * 0.42f), S * 0.04f, S * 0.04f, p);
                c.restore();
                break;
            case Items.KOVA:
                bucket(c, false);
                break;
            case Items.EL_ARABASI: {
                p.setColor(0xff3d8f4f);
                Path t = new Path();
                t.moveTo(S * 0.18f, S * 0.36f); t.lineTo(S * 0.82f, S * 0.36f); t.lineTo(S * 0.7f, S * 0.6f); t.lineTo(S * 0.28f, S * 0.6f); t.close();
                c.drawPath(t, p);
                p.setColor(0xff26282b); c.drawCircle(S * 0.66f, S * 0.74f, S * 0.12f, p);
                p.setColor(metal); c.drawCircle(S * 0.66f, S * 0.74f, S * 0.04f, p);
                p.setColor(wood); p.setStrokeWidth(S * 0.05f);
                c.drawLine(S * 0.08f, S * 0.3f, S * 0.3f, S * 0.48f, p);
                c.drawLine(S * 0.32f, S * 0.6f, S * 0.3f, S * 0.82f, p);
                break;
            }
            default:
                if (Items.isMold(item)) {
                    int n = Items.moldSize(item);
                    int col = (item == Items.KALIP_TAS || item == Items.KALIP_DEKOR) ? 0xff9aa2a9 : wood;
                    p.setColor(col);
                    RectF r = new RectF(S * 0.12f, S * 0.24f, S * 0.88f, S * 0.76f);
                    c.drawRoundRect(r, S * 0.05f, S * 0.05f, p);
                    p.setColor(0xff3a2a1c);
                    int cols = Math.min(4, n), rows = n > 4 ? 2 : 1;
                    float cw = (r.width() - S * 0.08f) / cols, ch = (r.height() - S * 0.08f) / rows;
                    for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++)
                        c.drawRect(r.left + S * 0.04f + i * cw + S * 0.02f, r.top + S * 0.04f + j * ch + S * 0.02f,
                                r.left + S * 0.04f + (i + 1) * cw - S * 0.02f, r.top + S * 0.04f + (j + 1) * ch - S * 0.02f, p);
                    if (item == Items.KALIP_DEKOR) { p.setColor(0xffd8d0bd); c.drawCircle(S / 2f, S / 2f, S * 0.08f, p); }
                }
        }
    }
}
