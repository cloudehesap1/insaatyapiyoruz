package com.brickforge.game.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.brickforge.game.core.Blocks;
import com.brickforge.game.core.Game;
import com.brickforge.game.core.Items;
import com.brickforge.game.core.Quests;
import com.brickforge.game.core.Station;
import com.brickforge.game.core.TimeWeather;

import java.util.ArrayList;
import java.util.List;

/** Oyun içi arayüz katmanı: üst bilgi çubuğu, joystick, hızlı erişim çubuğu, eylem düğmeleri, bağlam paneli. */
@SuppressLint("ViewConstructor")
final class Hud extends FrameLayout {
    interface Callbacks { void openMenu(int tab); }

    private final Game game;
    private final Callbacks cb;
    private final Handler handler = new Handler(Looper.getMainLooper());
    final JoystickView joystick;
    private TextView money, capacity, quest, clock, fpsView;
    private ProgressBar questBar;
    private final LinearLayout toasts;
    private final LinearLayout hotbar;
    private final FrameLayout[] slots = new FrameLayout[9];
    private final ImageView[] slotIcons = new ImageView[9];
    private final TextView[] slotCounts = new TextView[9];
    private final LinearLayout ctxPanel, ctxButtons;
    private final TextView ctxTitle, ctxStatus;
    private final ProgressBar ctxProgress;
    private final TextView btnBreak, btnPlace, btnJump, btnRotate, btnCrouch, btnCam;
    private final Crosshair crosshair;
    private String ctxSignature = "";
    private final int[] lastHot = new int[9];
    private final int[] lastCount = new int[9];
    private int lastSel = -1;
    private float fps;

    Hud(Context c, Game game, Callbacks cb) {
        super(c);
        this.game = game;
        this.cb = cb;
        setClipChildren(false);

        crosshair = new Crosshair(c);
        addView(crosshair, new LayoutParams(UiKit.dp(c, 40), UiKit.dp(c, 40), Gravity.CENTER));

        joystick = new JoystickView(c);
        joystick.setListener((x, y) -> { synchronized (game) { game.setJoystick(x, y); } });
        addView(joystick, new LayoutParams(UiKit.dp(c, 230), UiKit.dp(c, 230), Gravity.BOTTOM | Gravity.START));

        // üst çubuk
        LinearLayout top = UiKit.row(c);
        int pad = UiKit.dp(c, 6);
        top.setPadding(pad, pad, pad, pad);
        money = chip(c, top, "150 ₺", UiKit.GOLD);
        capacity = chip(c, top, "0/60", UiKit.TEXT);
        LinearLayout qbox = UiKit.col(c);
        qbox.setBackground(UiKit.round(UiKit.PANEL, UiKit.dp(c, 10)));
        qbox.setPadding(UiKit.dp(c, 10), UiKit.dp(c, 4), UiKit.dp(c, 10), UiKit.dp(c, 5));
        quest = UiKit.text(c, "", 12, UiKit.TEXT, true);
        quest.setSingleLine(true);
        quest.setEllipsize(TextUtils.TruncateAt.END);
        qbox.addView(quest);
        questBar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        questBar.setMax(1000);
        questBar.setProgressTintList(android.content.res.ColorStateList.valueOf(UiKit.ACCENT));
        qbox.addView(questBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(c, 5)));
        qbox.setOnClickListener(v -> cb.openMenu(Menus.TAB_QUESTS));
        top.addView(qbox, UiKit.lpm(c, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 4, 0, 4, 0));
        ((LinearLayout.LayoutParams) qbox.getLayoutParams()).weight = 1;
        clock = chip(c, top, "", UiKit.TEXT);
        TextView menu = UiKit.button(c, "☰ Menü", UiKit.ACCENT, 13);
        menu.setOnClickListener(v -> cb.openMenu(Menus.TAB_INVENTORY));
        top.addView(menu, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 4, 0, 0, 0));
        addView(top, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        fpsView = UiKit.text(c, "", 9, 0x88ffffff, false);
        LayoutParams fl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        fl.topMargin = UiKit.dp(c, 44); fl.leftMargin = UiKit.dp(c, 10);
        addView(fpsView, fl);

        toasts = UiKit.col(c);
        toasts.setGravity(Gravity.CENTER_HORIZONTAL);
        LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tl.topMargin = UiKit.dp(c, 56);
        addView(toasts, tl);

        // hızlı erişim çubuğu
        hotbar = UiKit.row(c);
        hotbar.setBackground(UiKit.round(UiKit.PANEL, UiKit.dp(c, 12)));
        hotbar.setPadding(UiKit.dp(c, 4), UiKit.dp(c, 4), UiKit.dp(c, 4), UiKit.dp(c, 4));
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            FrameLayout s = new FrameLayout(c);
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int ip = UiKit.dp(c, 5);
            iv.setPadding(ip, ip, ip, ip);
            s.addView(iv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            TextView cnt = UiKit.text(c, "", 10, UiKit.TEXT, true);
            LayoutParams cl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
            cl.rightMargin = UiKit.dp(c, 3);
            s.addView(cnt, cl);
            s.setOnClickListener(v -> { synchronized (game) { game.selectHotbar(idx); } refreshHotbarSelection(idx); });
            s.setOnLongClickListener(v -> { synchronized (game) { game.selectHotbar(idx); } cb.openMenu(Menus.TAB_INVENTORY); return true; });
            hotbar.addView(s, UiKit.lpm(c, UiKit.dp(c, 40), UiKit.dp(c, 40), 2, 0, 2, 0));
            slots[i] = s; slotIcons[i] = iv; slotCounts[i] = cnt;
            lastHot[i] = -1;
        }
        LayoutParams hl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = UiKit.dp(c, 8);
        addView(hotbar, hl);

        // eylem düğmeleri (sağ alt): alt sıra büyük, üst sıra küçük
        FrameLayout cluster = new FrameLayout(c);
        btnBreak = roundButton(c, "Kır", 0xffb8452f, 60);
        btnPlace = roundButton(c, "Koy", 0xff2f8a4f, 60);
        btnJump = roundButton(c, "Zıpla", 0xff3b6fa6, 54);
        btnRotate = roundButton(c, "Döndür", 0xff6a5acd, 46);
        btnCrouch = roundButton(c, "Eğil", 0xff555b66, 46);
        btnCam = roundButton(c, "İnşa\nKamera", 0xff555b66, 46);
        place(cluster, btnBreak, 0, 52, 60);
        place(cluster, btnPlace, 63, 52, 60);
        place(cluster, btnJump, 126, 56, 54);
        place(cluster, btnCam, 4, 0, 46);
        place(cluster, btnCrouch, 68, 2, 46);
        place(cluster, btnRotate, 130, 0, 46);
        LayoutParams kl = new LayoutParams(UiKit.dp(c, 182), UiKit.dp(c, 114), Gravity.BOTTOM | Gravity.END);
        kl.rightMargin = UiKit.dp(c, 6); kl.bottomMargin = UiKit.dp(c, 6);
        addView(cluster, kl);

        btnBreak.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { v.setPressed(true); synchronized (game) { game.setBreakHeld(true); } }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { v.setPressed(false); synchronized (game) { game.setBreakHeld(false); } }
            return true;
        });
        btnPlace.setOnClickListener(v -> { synchronized (game) { game.placeAtCrosshair(); } });
        btnJump.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { v.setPressed(true); synchronized (game) { game.jump(); } }
            else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) v.setPressed(false);
            return true;
        });
        btnRotate.setOnClickListener(v -> { synchronized (game) { game.rotatePlacement(); } });
        btnCrouch.setOnClickListener(v -> { synchronized (game) { game.player.crouch = !game.player.crouch; } });
        btnCam.setOnClickListener(v -> { synchronized (game) { game.toggleBuildCam(); } });

        // bağlam paneli (sağ orta)
        ctxPanel = UiKit.col(c);
        ctxPanel.setBackground(UiKit.round(UiKit.PANEL, UiKit.dp(c, 14)));
        int cp = UiKit.dp(c, 8);
        ctxPanel.setPadding(cp, cp, cp, cp);
        ctxTitle = UiKit.text(c, "", 14, UiKit.ACCENT, true);
        ctxStatus = UiKit.text(c, "", 11, UiKit.TEXT_DIM, false);
        ctxProgress = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        ctxProgress.setMax(1000);
        ctxProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(UiKit.GOOD));
        ctxButtons = UiKit.col(c);
        ctxPanel.addView(ctxTitle);
        ctxPanel.addView(ctxStatus);
        ctxPanel.addView(ctxProgress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(c, 6)));
        ctxPanel.addView(ctxButtons);
        LayoutParams pl = new LayoutParams(UiKit.dp(c, 250), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.TOP);
        pl.rightMargin = UiKit.dp(c, 8); pl.topMargin = UiKit.dp(c, 48);
        addView(ctxPanel, pl);
        ctxPanel.setVisibility(GONE);
    }

    private TextView chip(Context c, LinearLayout parent, String s, int color) {
        TextView t = UiKit.text(c, s, 13, color, true);
        t.setBackground(UiKit.round(UiKit.PANEL, UiKit.dp(c, 10)));
        t.setPadding(UiKit.dp(c, 10), UiKit.dp(c, 6), UiKit.dp(c, 10), UiKit.dp(c, 6));
        parent.addView(t, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 4, 0));
        return t;
    }

    private TextView roundButton(Context c, String label, int color, int sizeDp) {
        TextView b = UiKit.text(c, label, sizeDp >= 54 ? 14 : 10, UiKit.TEXT, true);
        b.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor((color & 0x00ffffff) | 0xcc000000);
        g.setStroke(UiKit.dp(c, 2), 0x55ffffff);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x66ffffff), g, null));
        b.setClickable(true);
        return b;
    }

    private void place(FrameLayout f, View v, int xDp, int yDp, int sizeDp) {
        Context c = getContext();
        LayoutParams l = new LayoutParams(UiKit.dp(c, sizeDp), UiKit.dp(c, sizeDp), Gravity.TOP | Gravity.START);
        l.leftMargin = UiKit.dp(c, xDp); l.topMargin = UiKit.dp(c, yDp);
        f.addView(v, l);
    }

    void setFps(float f) { fps = f; }

    private void refreshHotbarSelection(int sel) {
        for (int i = 0; i < 9; i++)
            slots[i].setBackground(i == sel ? UiKit.roundStroke(0x55e07a3f, UiKit.dp(getContext(), 8), UiKit.dp(getContext(), 2), UiKit.ACCENT)
                    : UiKit.round(0x33ffffff, UiKit.dp(getContext(), 8)));
        lastSel = sel;
    }

    // ------------------------------------------------------------------ periyodik güncelleme
    private final List<String> msgCopy = new ArrayList<>();
    private List<Station.Action> actions = new ArrayList<>();

    void refresh() {
        int m, used, cap, sel, day;
        String qtitle, qprog, clk;
        float qp, prog = -1;
        boolean placeable, rotatable, driving, aiming, crouch, buildCam;
        String title = null, status = null, reason;
        int[] hot = new int[9], cnt = new int[9];
        synchronized (game) {
            if (game.world == null) return;
            m = game.money; used = game.inv.capacityUsed(); cap = game.capacity();
            Quests.Quest q = game.quests.active();
            qtitle = q == null ? "Bütün görevler tamamlandı!" : q.title;
            qprog = game.quests.progressText(game);
            qp = game.quests.progress(game);
            day = game.time.day; clk = game.time.clock();
            msgCopy.clear(); msgCopy.addAll(game.messages);
            sel = game.inv.selected;
            for (int i = 0; i < 9; i++) { hot[i] = game.inv.hotbar[i]; cnt[i] = hot[i] > 0 ? game.inv.total(hot[i]) : 0; }
            placeable = game.selectedPlaceable();
            int it = game.selected();
            rotatable = it > 0 && Items.BLOCK[it] > 0 && Blocks.ROTATABLE[Items.BLOCK[it]];
            driving = game.driving != null;
            aiming = game.aimHit;
            crouch = game.player.crouch;
            buildCam = game.cam.buildMode;
            actions = game.contextActions();
            if (game.focusStation != null) {
                title = game.focusStation.title();
                status = game.focusStation.status(game);
                prog = game.focusStation.progress();
            } else if (driving) {
                title = com.brickforge.game.core.Vehicle.NAME[game.driving.type];
                status = "Yük: " + game.driving.cargoCount() + "/" + com.brickforge.game.core.Vehicle.CAPACITY[game.driving.type];
            } else if (!game.focusBricks.isEmpty()) {
                title = "Kuruyan tuğlalar";
                float avg = 0;
                for (com.brickforge.game.core.DryingSystem.Brick b : game.focusBricks) avg += b.dryness;
                avg /= game.focusBricks.size();
                status = "Kuruluk %" + (int) (avg * 100) + (game.focusBricks.get(0).covered ? " · Kapalı alanda" : (game.time.rain > 0.3f ? " · Yağmur!" : ""));
                prog = avg;
            } else if (!actions.isEmpty()) title = "Etkileşim";
            reason = game.previewShow && !game.previewValid ? game.previewReason : "";
            int menuReq = game.menuRequest;
            if (menuReq != Game.MENU_NONE) {
                game.menuRequest = Game.MENU_NONE;
                handler.post(() -> cb.openMenu(menuReq == Game.MENU_CRAFT ? Menus.TAB_CRAFT : (menuReq == Game.MENU_SELL ? Menus.TAB_SELL : Menus.TAB_INVENTORY)));
            }
            clk = "Gün " + day + " · " + clk + " · " + TimeWeather.WEATHER_NAME[game.time.weather];
        }
        money.setText(UiKit.money(m));
        capacity.setText("Yük " + used + "/" + cap);
        capacity.setTextColor(used >= cap ? UiKit.BAD : UiKit.TEXT);
        quest.setText("Görev: " + qtitle + "  (" + qprog + ")");
        questBar.setProgress((int) (qp * 1000));
        clock.setText(clk);
        fpsView.setText(fps > 0 ? (int) fps + " FPS" : "");

        // mesajlar
        while (toasts.getChildCount() > msgCopy.size()) toasts.removeViewAt(0);
        while (toasts.getChildCount() < msgCopy.size()) {
            TextView t = UiKit.text(getContext(), "", 13, UiKit.TEXT, true);
            t.setMaxWidth(UiKit.dp(getContext(), 340));
            t.setGravity(Gravity.CENTER);
            t.setBackground(UiKit.round(0xb0101318, UiKit.dp(getContext(), 8)));
            t.setPadding(UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 5), UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 5));
            toasts.addView(t, UiKit.lpm(getContext(), ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 2, 0, 2));
        }
        for (int i = 0; i < msgCopy.size(); i++) {
            TextView t = (TextView) toasts.getChildAt(i);
            String s = msgCopy.get(i);
            t.setText(s);
            t.setTextColor(s.startsWith("GÖREV") ? UiKit.GOLD : UiKit.TEXT);
        }

        // hızlı erişim
        for (int i = 0; i < 9; i++) {
            boolean changed = hot[i] != lastHot[i];
            if (changed) { slotIcons[i].setImageBitmap(Icons.get(hot[i])); lastHot[i] = hot[i]; }
            if (cnt[i] != lastCount[i] || changed) {
                boolean tool = hot[i] > 0 && Items.isTool(hot[i]);
                slotCounts[i].setText(hot[i] > 0 && !tool ? String.valueOf(cnt[i]) : "");
                slotIcons[i].setAlpha(hot[i] > 0 && !tool && cnt[i] == 0 ? 0.35f : 1f);
                lastCount[i] = cnt[i];
            }
        }
        if (sel != lastSel) refreshHotbarSelection(sel);

        // düğmeler
        btnPlace.setVisibility(placeable && !driving ? VISIBLE : GONE);
        btnRotate.setVisibility(rotatable && !driving ? VISIBLE : GONE);
        btnBreak.setVisibility(driving ? GONE : VISIBLE);
        btnJump.setVisibility(driving ? GONE : VISIBLE);
        btnCrouch.setVisibility(driving ? GONE : VISIBLE);
        btnCrouch.setAlpha(crouch ? 1f : 0.75f);
        btnCam.setAlpha(buildCam ? 1f : 0.75f);
        hotbar.setVisibility(driving ? GONE : VISIBLE);
        crosshair.set(aiming || placeable, placeable, reason);

        // bağlam paneli
        StringBuilder sig = new StringBuilder();
        for (Station.Action a : actions) sig.append(a.id).append(a.label).append(a.enabled).append('|');
        String s = sig.toString();
        if (!s.equals(ctxSignature)) { ctxSignature = s; rebuildActions(); }
        boolean show = title != null || !actions.isEmpty();
        ctxPanel.setVisibility(show ? VISIBLE : GONE);
        if (show) {
            ctxTitle.setText(title == null ? "" : title);
            ctxTitle.setVisibility(title == null ? GONE : VISIBLE);
            ctxStatus.setText(status == null ? "" : status);
            ctxStatus.setVisibility(status == null || status.isEmpty() ? GONE : VISIBLE);
            ctxProgress.setVisibility(prog >= 0 ? VISIBLE : GONE);
            if (prog >= 0) ctxProgress.setProgress((int) (prog * 1000));
        }
    }

    private void rebuildActions() {
        ctxButtons.removeAllViews();
        Context c = getContext();
        LinearLayout rowL = null;
        for (int i = 0; i < actions.size(); i++) {
            final Station.Action a = actions.get(i);
            if (i % 2 == 0) {
                rowL = UiKit.row(c);
                ctxButtons.addView(rowL, UiKit.lpm(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 5, 0, 0));
            }
            TextView b = UiKit.button(c, a.label + (a.hold ? " ⟳" : ""), a.hold ? 0xff2f6fa8 : UiKit.ACCENT_D, 12);
            int ph = UiKit.dp(c, 6), pv = UiKit.dp(c, 8);
            b.setPadding(ph, pv, ph, pv);
            b.setMaxLines(2);
            UiKit.setEnabledLook(b, a.enabled);
            if (a.hold) {
                b.setOnTouchListener(new HoldRepeater(a.id));
            } else {
                b.setOnClickListener(v -> { synchronized (game) { game.doContext(a.id); } handler.postDelayed(this::refresh, 30); });
            }
            LinearLayout.LayoutParams lp = UiKit.lpm(c, 0, ViewGroup.LayoutParams.WRAP_CONTENT, i % 2 == 1 ? 5 : 0, 0, 0, 0);
            lp.weight = 1;
            rowL.addView(b, lp);
        }
        if (actions.size() % 2 == 1 && rowL != null) {
            View spacer = new View(c);
            LinearLayout.LayoutParams lp = UiKit.lpm(c, 0, 1, 5, 0, 0, 0);
            lp.weight = 1;
            rowL.addView(spacer, lp);
        }
    }

    /** Basılı tutuldukça eylemi tekrarlar (karıştır, sıkıştır, kepçe...). */
    private final class HoldRepeater implements OnTouchListener, Runnable {
        private final int id;
        private boolean down;
        HoldRepeater(int id) { this.id = id; }
        @SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (!v.isEnabled()) return true;
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { down = true; v.setPressed(true); run(); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { down = false; v.setPressed(false); handler.removeCallbacks(this); }
            return true;
        }
        @Override public void run() {
            if (!down) return;
            synchronized (game) { game.doContext(id); }
            handler.postDelayed(this, 150);
        }
    }

    /** Ekran ortasındaki nişangah; geçersiz yerleşimde sebebini gösterir. */
    private static final class Crosshair extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean show, place;
        Crosshair(Context c) { super(c); p.setStrokeWidth(UiKit.dp(c, 2)); p.setStyle(Paint.Style.STROKE); }
        void set(boolean show, boolean place, String reason) {
            if (show != this.show || place != this.place) { this.show = show; this.place = place; invalidate(); }
        }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() * 0.18f;
            p.setColor(0x99000000);
            p.setStrokeWidth(UiKit.dp(getContext(), 3.5f));
            c.drawLine(cx - r * 1.6f, cy, cx - r * 0.5f, cy, p); c.drawLine(cx + r * 0.5f, cy, cx + r * 1.6f, cy, p);
            c.drawLine(cx, cy - r * 1.6f, cx, cy - r * 0.5f, p); c.drawLine(cx, cy + r * 0.5f, cx, cy + r * 1.6f, p);
            p.setColor(place ? 0xee7dffa0 : 0xeeffffff);
            p.setStrokeWidth(UiKit.dp(getContext(), 2f));
            c.drawLine(cx - r * 1.6f, cy, cx - r * 0.5f, cy, p); c.drawLine(cx + r * 0.5f, cy, cx + r * 1.6f, cy, p);
            c.drawLine(cx, cy - r * 1.6f, cx, cy - r * 0.5f, p); c.drawLine(cx, cy + r * 0.5f, cx, cy + r * 1.6f, p);
            if (show) c.drawCircle(cx, cy, r * 0.25f, p);
        }
    }
}
