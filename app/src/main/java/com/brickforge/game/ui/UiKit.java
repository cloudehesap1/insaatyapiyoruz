package com.brickforge.game.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Arayüz stil yardımcıları: modern, koyu yarı saydam paneller ve tuğla turuncusu vurgu rengi. */
final class UiKit {
    static final int ACCENT = 0xffe07a3f, ACCENT_D = 0xffb85a28, PANEL = 0xd81b1f26, PANEL_2 = 0xe6262b34,
            TEXT = 0xfff3efe8, TEXT_DIM = 0xffaab0b8, GOOD = 0xff5fd07a, BAD = 0xffff6a5a, GOLD = 0xffffd24a;

    private UiKit() {}

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable roundStroke(int color, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable g = round(color, radiusPx);
        g.setStroke(strokePx, strokeColor);
        return g;
    }

    static Drawable pressable(Context c, int color, float radiusDp) {
        GradientDrawable base = round(color, dp(c, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(0x55ffffff), base, round(Color.WHITE, dp(c, radiusDp)));
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setShadowLayer(3f, 0, 1f, 0xaa000000);
        return t;
    }

    static TextView button(Context c, String label, int color, float sp) {
        TextView b = text(c, label, sp, TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(pressable(c, color, 12));
        int ph = dp(c, 14), pv = dp(c, 9);
        b.setPadding(ph, pv, ph, pv);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    static void setEnabledLook(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.4f);
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    static LinearLayout.LayoutParams lpm(Context c, int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static String money(int m) {
        StringBuilder sb = new StringBuilder(Integer.toString(Math.abs(m)));
        for (int i = sb.length() - 3; i > 0; i -= 3) sb.insert(i, '.');
        return (m < 0 ? "-" : "") + sb + " ₺";
    }
}
