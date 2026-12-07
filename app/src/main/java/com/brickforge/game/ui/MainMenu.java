package com.brickforge.game.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.brickforge.game.core.Quests;
import com.brickforge.game.core.SaveSystem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Ana menü: Yeni Oyun, Devam Et, Ayarlar, Kayıtlar. Arkada canlı 3D dünya döner. */
@SuppressLint("ViewConstructor")
final class MainMenu extends FrameLayout {
    static final int SLOTS = 3;

    interface Callbacks {
        void newGame(int slot);
        void loadSlot(int slot);
        void deleteSlot(int slot);
        SaveSystem.Info slotInfo(int slot);
        Settings settings();
        void applySettings();
    }

    private final Callbacks cb;
    private final LinearLayout side;
    private final ScrollView subScroll;
    private final LinearLayout sub;
    private TextView cont;

    MainMenu(Context c, Callbacks cb) {
        super(c);
        this.cb = cb;
        setClickable(true);
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xf0121418, 0xb0121418, 0x00121418});
        LinearLayout left = UiKit.col(c);
        left.setBackground(grad);
        left.setGravity(Gravity.CENTER_VERTICAL);
        int p = UiKit.dp(c, 28);
        left.setPadding(p, UiKit.dp(c, 12), p * 3, UiKit.dp(c, 12));
        TextView t1 = UiKit.text(c, "BRICKFORGE", 40, UiKit.ACCENT, true);
        t1.setLetterSpacing(0.06f);
        TextView t2 = UiKit.text(c, "USTA İNŞAATÇI", 20, UiKit.TEXT, true);
        t2.setLetterSpacing(0.2f);
        TextView t3 = UiKit.text(c, "Toprağı kaz, çamuru kar, tuğlanı dök, imparatorluğunu kur.", 12, UiKit.TEXT_DIM, false);
        left.addView(t1);
        left.addView(t2);
        left.addView(t3, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 16));
        side = UiKit.col(c);
        left.addView(side);
        addView(left, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START));

        addMain(c, "Yeni Oyun", UiKit.ACCENT, () -> showSlots(true));
        cont = addMain(c, "Devam Et", 0xff2f8a4f, () -> {
            int s = cb.settings().lastSlot;
            if (s >= 0 && cb.slotInfo(s).exists) cb.loadSlot(s); else showSlots(false);
        });
        addMain(c, "Ayarlar", 0xff3a3f48, this::showSettings);
        addMain(c, "Kayıtlar", 0xff3a3f48, () -> showSlots(false));

        subScroll = new ScrollView(c);
        sub = UiKit.col(c);
        int sp = UiKit.dp(c, 14);
        sub.setPadding(sp, sp, sp, sp);
        subScroll.addView(sub);
        subScroll.setBackground(UiKit.round(UiKit.PANEL_2, UiKit.dp(c, 18)));
        LayoutParams sl = new LayoutParams(UiKit.dp(c, 380), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.CENTER_VERTICAL);
        sl.rightMargin = UiKit.dp(c, 28);
        addView(subScroll, sl);
        subScroll.setVisibility(GONE);

        TextView ver = UiKit.text(c, "Çevrimdışı · Tek oyunculu · Bütün sesler ve dokular cihazda üretilir", 10, 0x88ffffff, false);
        LayoutParams vl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        vl.setMargins(0, 0, UiKit.dp(c, 12), UiKit.dp(c, 8));
        addView(ver, vl);
    }

    private TextView addMain(Context c, String label, int color, Runnable r) {
        TextView b = UiKit.button(c, label, color, 17);
        b.setOnClickListener(v -> r.run());
        side.addView(b, UiKit.lpm(c, UiKit.dp(c, 230), ViewGroup.LayoutParams.WRAP_CONTENT, 0, 5, 0, 5));
        return b;
    }

    void refresh() {
        int s = cb.settings().lastSlot;
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) if (cb.slotInfo(i).exists) any = true;
        UiKit.setEnabledLook(cont, any);
        subScroll.setVisibility(GONE);
    }

    private void showSlots(boolean forNew) {
        Context c = getContext();
        sub.removeAllViews();
        sub.addView(UiKit.text(c, forNew ? "Yeni oyun için yuva seç" : "Kayıtlar", 18, UiKit.TEXT, true));
        SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", new Locale("tr"));
        for (int i = 0; i < SLOTS; i++) {
            final int slot = i;
            SaveSystem.Info info = cb.slotInfo(i);
            LinearLayout row = UiKit.row(c);
            row.setBackground(UiKit.round(0x33ffffff, UiKit.dp(c, 10)));
            int p = UiKit.dp(c, 10);
            row.setPadding(p, p, p, p);
            LinearLayout col = UiKit.col(c);
            col.addView(UiKit.text(c, "Yuva " + (i + 1), 15, UiKit.TEXT, true));
            String d = info.exists
                    ? UiKit.money(info.money) + " · Gün " + info.day + " · Görev " + Math.min(info.quest + 1, Quests.ALL.length) + "/" + Quests.ALL.length + "\n" + df.format(new Date(info.modified))
                    : "Boş";
            col.addView(UiKit.text(c, d, 11, UiKit.TEXT_DIM, false));
            LinearLayout.LayoutParams cl = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.weight = 1;
            row.addView(col, cl);
            if (forNew) {
                TextView b = UiKit.button(c, info.exists ? "Üzerine Yaz" : "Başla", info.exists ? 0xff7a3a30 : UiKit.ACCENT, 13);
                b.setOnClickListener(v -> {
                    if (info.exists && !"Emin misin?".contentEquals(b.getText())) { b.setText("Emin misin?"); return; }
                    cb.newGame(slot);
                });
                row.addView(b);
            } else if (info.exists) {
                TextView l = UiKit.button(c, "Yükle", 0xff2f8a4f, 13);
                l.setOnClickListener(v -> cb.loadSlot(slot));
                row.addView(l);
                TextView del = UiKit.button(c, "Sil", 0xff7a3a30, 13);
                del.setOnClickListener(v -> {
                    if (!"Emin?".contentEquals(del.getText())) { del.setText("Emin?"); return; }
                    cb.deleteSlot(slot);
                    showSlots(false);
                });
                row.addView(del, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 6, 0, 0, 0));
            }
            sub.addView(row, UiKit.lpm(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
        }
        subScroll.setVisibility(VISIBLE);
    }

    private void showSettings() {
        Context c = getContext();
        sub.removeAllViews();
        sub.addView(UiKit.text(c, "Ayarlar", 18, UiKit.TEXT, true));
        SettingsPanel.build(c, sub, cb.settings(), cb::applySettings);
        subScroll.setVisibility(VISIBLE);
    }
}
