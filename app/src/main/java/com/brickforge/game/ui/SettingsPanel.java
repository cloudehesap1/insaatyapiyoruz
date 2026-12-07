package com.brickforge.game.ui;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Ayarlar paneli (ana menü ve oyun içi menüde ortak). */
final class SettingsPanel {
    private SettingsPanel() {}

    static void build(Context c, LinearLayout parent, Settings s, Runnable onChange) {
        parent.addView(UiKit.text(c, "Grafik kalitesi", 13, UiKit.TEXT, true));
        LinearLayout q = UiKit.row(c);
        String[] names = {"Düşük", "Orta", "Yüksek"};
        String[] desc = {"Gölgesiz, kısa görüş, en akıcı", "Gölgeli, dengeli", "Keskin gölge, uzak görüş"};
        TextView info = UiKit.text(c, desc[s.quality], 11, UiKit.TEXT_DIM, false);
        TextView[] bs = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int lvl = i;
            bs[i] = UiKit.button(c, names[i], i == s.quality ? UiKit.ACCENT : 0xff3a3f48, 13);
            bs[i].setOnClickListener(v -> {
                s.quality = lvl; s.save();
                for (int k = 0; k < 3; k++) bs[k].setBackground(UiKit.pressable(c, k == lvl ? UiKit.ACCENT : 0xff3a3f48, 12));
                info.setText(desc[lvl]);
                onChange.run();
            });
            q.addView(bs[i], UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 8, 4));
        }
        parent.addView(q);
        parent.addView(info);
        slider(c, parent, "Ses düzeyi", 0, 100, s.volume, v -> { s.volume = v; s.save(); onChange.run(); });
        slider(c, parent, "Kamera hassasiyeti", 40, 200, s.sensitivity, v -> { s.sensitivity = v; s.save(); onChange.run(); });
    }

    interface IntCb { void set(int v); }

    private static void slider(Context c, LinearLayout parent, String label, int min, int max, int value, IntCb cb) {
        TextView t = UiKit.text(c, label + ": " + value, 13, UiKit.TEXT, true);
        t.setPadding(0, UiKit.dp(c, 10), 0, 0);
        parent.addView(t);
        SeekBar sb = new SeekBar(c);
        sb.setMax(max - min);
        sb.setProgress(value - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) { t.setText(label + ": " + (p + min)); }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { cb.set(seekBar.getProgress() + min); }
        });
        parent.addView(sb, UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
}
