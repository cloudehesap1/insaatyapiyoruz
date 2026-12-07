package com.brickforge.game.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.brickforge.game.core.Crafting;
import com.brickforge.game.core.Economy;
import com.brickforge.game.core.Game;
import com.brickforge.game.core.Items;
import com.brickforge.game.core.Kiln;
import com.brickforge.game.core.MoldStation;
import com.brickforge.game.core.Quests;
import com.brickforge.game.core.Station;
import com.brickforge.game.core.Vehicle;
import com.brickforge.game.core.World;
import com.brickforge.game.core.WorldGen;

/** Oyun içi menüler: Envanter, Üretim, İnşaat, Mağaza, Satış, Görevler, Geliştirmeler, Harita, Oyun. */
@SuppressLint("ViewConstructor")
final class Menus extends FrameLayout {
    static final int TAB_INVENTORY = 0, TAB_CRAFT = 1, TAB_BUILD = 2, TAB_SHOP = 3, TAB_SELL = 4, TAB_QUESTS = 5,
            TAB_UPGRADES = 6, TAB_MAP = 7, TAB_GAME = 8;
    static final String[] TAB_NAMES = {"Envanter", "Üretim", "İnşaat", "Mağaza", "Satış", "Görevler", "Geliştirmeler", "Harita", "Oyun"};

    interface Callbacks {
        void onMenuClosed();
        void saveNow();
        void toMainMenu();
        Settings settings();
        void applySettings();
    }

    private final Game game;
    private final Callbacks cb;
    private final LinearLayout tabs;
    private final LinearLayout content;
    private final ScrollView scroll;
    private final TextView[] tabViews = new TextView[TAB_NAMES.length];
    private int tab;
    private String shopCat = Economy.CATS[0];

    Menus(Context c, Game game, Callbacks cb) {
        super(c);
        this.game = game;
        this.cb = cb;
        setBackgroundColor(0x99000000);
        setClickable(true);
        LinearLayout card = UiKit.row(c);
        card.setGravity(Gravity.TOP);
        card.setBackground(UiKit.round(UiKit.PANEL_2, UiKit.dp(c, 18)));
        int pad = UiKit.dp(c, 10);
        card.setPadding(pad, pad, pad, pad);

        ScrollView tabScroll = new ScrollView(c);
        tabs = UiKit.col(c);
        tabScroll.addView(tabs);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int t = i;
            TextView tv = UiKit.button(c, TAB_NAMES[i], 0x00000000, 14);
            tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            tv.setOnClickListener(v -> show(t));
            tabs.addView(tv, UiKit.lpm(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 2, 0, 2));
            tabViews[i] = tv;
        }
        card.addView(tabScroll, UiKit.lp(UiKit.dp(c, 140), ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout right = new FrameLayout(c);
        scroll = new ScrollView(c);
        content = UiKit.col(c);
        content.setPadding(UiKit.dp(c, 12), 0, UiKit.dp(c, 8), UiKit.dp(c, 12));
        scroll.addView(content);
        right.addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView close = UiKit.button(c, "✕", 0xff444a55, 16);
        close.setOnClickListener(v -> close());
        LayoutParams cl = new LayoutParams(UiKit.dp(c, 44), UiKit.dp(c, 44), Gravity.TOP | Gravity.END);
        right.addView(close, cl);
        LinearLayout.LayoutParams rl = UiKit.lp(0, ViewGroup.LayoutParams.MATCH_PARENT);
        rl.weight = 1;
        card.addView(right, rl);

        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int m = UiKit.dp(c, 18);
        lp.setMargins(m * 2, m / 2, m * 2, m / 2);
        addView(card, lp);
        setVisibility(GONE);
    }

    boolean isOpen() { return getVisibility() == VISIBLE; }

    void open(int t) {
        setVisibility(VISIBLE);
        show(t);
    }

    void close() {
        setVisibility(GONE);
        cb.onMenuClosed();
    }

    void show(int t) {
        tab = t;
        for (int i = 0; i < tabViews.length; i++)
            tabViews[i].setBackground(i == t ? UiKit.round(UiKit.ACCENT_D, UiKit.dp(getContext(), 10)) : UiKit.round(0x00000000, 0));
        content.removeAllViews();
        Context c = getContext();
        TextView h = UiKit.text(c, TAB_NAMES[t], 20, UiKit.TEXT, true);
        h.setPadding(0, UiKit.dp(c, 6), 0, UiKit.dp(c, 8));
        content.addView(h);
        synchronized (game) {
            switch (t) {
                case TAB_INVENTORY: inventory(c, false); break;
                case TAB_CRAFT: craft(c); break;
                case TAB_BUILD: inventory(c, true); break;
                case TAB_SHOP: shop(c); break;
                case TAB_SELL: sell(c); break;
                case TAB_QUESTS: quests(c); break;
                case TAB_UPGRADES: upgrades(c); break;
                case TAB_MAP: map(c); break;
                case TAB_GAME: gameTab(c); break;
            }
        }
        scroll.scrollTo(0, 0);
    }

    private void refreshKeepScroll() {
        int y = scroll.getScrollY();
        show(tab);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    // ------------------------------------------------------------------ yardımcılar
    private TextView note(Context c, String s) {
        TextView t = UiKit.text(c, s, 12, UiKit.TEXT_DIM, false);
        t.setPadding(0, UiKit.dp(c, 2), 0, UiKit.dp(c, 6));
        content.addView(t);
        return t;
    }

    private TextView section(Context c, String s) {
        TextView t = UiKit.text(c, s, 15, UiKit.ACCENT, true);
        t.setPadding(0, UiKit.dp(c, 10), 0, UiKit.dp(c, 4));
        content.addView(t);
        return t;
    }

    private LinearLayout card(Context c) {
        LinearLayout r = UiKit.row(c);
        r.setBackground(UiKit.round(0x33ffffff, UiKit.dp(c, 10)));
        int p = UiKit.dp(c, 8);
        r.setPadding(p, p, p, p);
        content.addView(r, UiKit.lpm(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 3, 0, 3));
        return r;
    }

    private ImageView icon(Context c, int item) {
        ImageView iv = new ImageView(c);
        iv.setImageBitmap(Icons.get(item));
        return iv;
    }

    private LinearLayout textCol(Context c, String title, String sub, LinearLayout parent) {
        LinearLayout col = UiKit.col(c);
        col.addView(UiKit.text(c, title, 14, UiKit.TEXT, true));
        if (sub != null && !sub.isEmpty()) col.addView(UiKit.text(c, sub, 11, UiKit.TEXT_DIM, false));
        LinearLayout.LayoutParams lp = UiKit.lpm(c, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 8, 0);
        lp.weight = 1;
        parent.addView(col, lp);
        return col;
    }

    private TextView smallButton(Context c, LinearLayout parent, String label, int color, boolean enabled, Runnable r) {
        TextView b = UiKit.button(c, label, color, 12);
        UiKit.setEnabledLook(b, enabled);
        b.setOnClickListener(v -> { synchronized (game) { r.run(); } refreshKeepScroll(); });
        parent.addView(b, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 4, 0, 0, 0));
        return b;
    }

    // ------------------------------------------------------------------ envanter / inşaat
    private void inventory(Context c, boolean buildOnly) {
        int sel = game.inv.selected;
        note(c, "Yük: " + game.inv.capacityUsed() + "/" + game.capacity() + "   ·   Bir eşyaya dokun → seçili hızlı erişim gözüne (" + (sel + 1) + ") yerleşir.");
        if (buildOnly) note(c, "İnşaat: Blok seçip nişangahla bir yüzeye bak, Koy'a bas ya da doğrudan yüzeye dokun. Bloklar 1x1x1 grid hücrelerine kusursuz oturur. "
                + "Basılı tutunca blok kırılır. Desteksiz yapılar çöker: konsollar malzemeye göre sınırlıdır (beton > pişmiş tuğla > kerpiç).");
        String[] groups = buildOnly ? new String[]{"Yapı Blokları"} : new String[]{"Aletler", "Hammadde ve Ara Ürün", "Yapı Blokları", "Kurulum Kitleri"};
        for (String gname : groups) {
            boolean any = false;
            for (int it = 1; it < Items.COUNT; it++) {
                if (game.inv.total(it) <= 0) continue;
                int k = Items.KIND[it];
                boolean in;
                switch (gname) {
                    case "Aletler": in = k == Items.K_TOOL; break;
                    case "Hammadde ve Ara Ürün": in = k == Items.K_RESOURCE || k == Items.K_WET; break;
                    case "Yapı Blokları": in = k == Items.K_BLOCK || (buildOnly && Items.BLOCK[it] > 0); break;
                    default: in = k == Items.K_KIT;
                }
                if (!in) continue;
                if (!any) { section(c, gname); any = true; }
                final int item = it;
                LinearLayout r = card(c);
                r.addView(icon(c, it), UiKit.lp(UiKit.dp(c, 40), UiKit.dp(c, 40)));
                StringBuilder sub = new StringBuilder();
                if (Items.QUALITY[it]) {
                    for (int t = 3; t >= 0; t--) if (game.inv.count(it, t) > 0) sub.append(Items.TIER_NAME[t]).append(": ").append(game.inv.count(it, t)).append("   ");
                } else if (k != Items.K_TOOL) sub.append("Adet: ").append(game.inv.total(it));
                if (Items.KIND[it] == Items.K_KIT) sub.append("  ·  Seç ve düz zemine Koy");
                if (Items.isMold(it)) sub.append(Items.moldSize(it)).append(" gözlü — seç ve zemine Koy");
                textCol(c, Items.NAME[it], sub.toString(), r);
                r.setOnClickListener(v -> {
                    synchronized (game) {
                        for (int i = 0; i < 9; i++) if (game.inv.hotbar[i] == item) game.inv.hotbar[i] = 0;
                        game.inv.hotbar[game.inv.selected] = item;
                        game.msg(Items.NAME[item] + " → " + (game.inv.selected + 1) + ". göz");
                    }
                    refreshKeepScroll();
                });
            }
        }
        if (game.inv.capacityUsed() == 0 && buildOnly) note(c, "Henüz yapı bloğun yok. Tuğla üret ya da Atölye Tezgahında ahşap/taş blok yap.");
    }

    // ------------------------------------------------------------------ üretim
    private void craft(Context c) {
        boolean near = false;
        for (Station s : game.stations)
            if (s.type == Station.BENCH && Math.hypot(s.cx() - game.player.x, s.cz() - game.player.z) < 6) near = true;
        note(c, near ? "Atölye Tezgahının başındasın. Üretim sürerken tezgahın yakınında kal."
                : "Üretim için bir Atölye Tezgahının yanına git (başlangıçta tekne ile göletin yakınında).");
        note(c, "Tuğla zinciri: Kürekle toprak/kil kaz → Kova ile su al → Teknede karıştır → Kalıba doldur, sıkıştır, düzle, temizle, kaldır → Güneşte kurut → Fırında pişir.");
        for (int r = 0; r < Crafting.ALL.length; r++) {
            final int ri = r;
            Crafting.Recipe rc = Crafting.ALL[r];
            boolean unlocked = Crafting.unlocked(rc, game.upgrades);
            boolean can = unlocked && Crafting.canCraft(rc, game.inv);
            LinearLayout row = card(c);
            row.addView(icon(c, rc.out), UiKit.lp(UiKit.dp(c, 40), UiKit.dp(c, 40)));
            textCol(c, rc.outCount + "× " + rc.name + (unlocked ? "" : "  🔒"), (unlocked ? "" : "Tarif mağazadan açılır · ") + Crafting.inputs(rc) + " · " + rc.time + " sn", row);
            for (final int count : new int[]{1, 5}) {
                TextView b = UiKit.button(c, count == 1 ? "Üret" : "×5", UiKit.ACCENT_D, 12);
                UiKit.setEnabledLook(b, can && near);
                b.setOnClickListener(v -> {
                    boolean ok;
                    synchronized (game) { ok = game.startCraft(ri, count); }
                    if (ok) close(); else refreshKeepScroll();
                });
                row.addView(b, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 4, 0, 0, 0));
            }
        }
    }

    // ------------------------------------------------------------------ mağaza
    private void shop(Context c) {
        note(c, "Satın alınan her şey gerçek bir işlev görür. Kitler envantere gelir; seçip düz zemine yerleştir. Araçlar park alanına gelir.");
        HorizontalScrollView hs = new HorizontalScrollView(c);
        LinearLayout cats = UiKit.row(c);
        hs.addView(cats);
        for (String cat : Economy.CATS) {
            TextView b = UiKit.button(c, cat, cat.equals(shopCat) ? UiKit.ACCENT : 0xff3a3f48, 12);
            b.setOnClickListener(v -> { shopCat = cat; refreshKeepScroll(); });
            cats.addView(b, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 6, 0));
        }
        content.addView(hs);
        for (Economy.ShopItem si : Economy.SHOP) {
            if (!si.cat.equals(shopCat)) continue;
            boolean owned = game.shopOwned(si.id);
            LinearLayout row = card(c);
            textCol(c, si.name, si.desc, row);
            TextView price = UiKit.text(c, UiKit.money(si.price), 13, game.money >= si.price ? UiKit.GOLD : UiKit.BAD, true);
            row.addView(price);
            smallButton(c, row, owned ? "Sende var" : "Satın Al", owned ? 0xff3a3f48 : 0xff2f8a4f, !owned && game.money >= si.price, () -> game.buy(si));
        }
    }

    // ------------------------------------------------------------------ satış
    private void sell(Context c) {
        boolean ok = game.canSellHere();
        if (!ok) {
            note(c, "Satış yalnızca köydeki Pazar Tezgahında yapılır (haritada yeşil işaret). Yüklü bir araçla gelirsen kargodan da satabilirsin.");
            return;
        }
        note(c, "Kalite fiyatı etkiler: Kötü ×0.5, Normal ×1, İyi ×1.3, Mükemmel ×1.7. Yakındaki araç kargosu da satılabilir.");
        boolean any = false;
        for (int it = 1; it < Items.COUNT; it++) {
            if (!Items.countsCapacity(it) || it == Items.SU) continue;
            for (int t = 3; t >= 0; t--) {
                if (!Items.QUALITY[it] && t != 1) continue;
                int have = Items.QUALITY[it] ? game.inv.count(it, t) : game.inv.total(it);
                int cargo = 0;
                for (Vehicle v : game.vehicles) if (Math.hypot(v.x - game.player.x, v.z - game.player.z) < 10) cargo += v.cargo[it * 4 + t];
                if (have + cargo <= 0) continue;
                any = true;
                final int item = it, tier = t, total = have + cargo;
                LinearLayout row = card(c);
                row.addView(icon(c, it), UiKit.lp(UiKit.dp(c, 36), UiKit.dp(c, 36)));
                textCol(c, Items.display(it, t), "Adet: " + have + (cargo > 0 ? " + araçta " + cargo : "") + "  ·  Birim: " + UiKit.money(Economy.sellPrice(it, t)), row);
                smallButton(c, row, "1", 0xff2f8a4f, true, () -> game.sell(item, tier, 1));
                smallButton(c, row, "10", 0xff2f8a4f, total >= 10, () -> game.sell(item, tier, 10));
                smallButton(c, row, "Hepsi", 0xff2f8a4f, true, () -> game.sell(item, tier, total));
            }
        }
        if (!any) note(c, "Satılacak malın yok.");
    }

    // ------------------------------------------------------------------ görevler ve siparişler
    private void quests(Context c) {
        Quests.Quest q = game.quests.active();
        if (q != null) {
            LinearLayout r = card(c);
            LinearLayout col = textCol(c, (game.quests.current + 1) + ". " + q.title, q.desc + "\nİlerleme: " + game.quests.progressText(game) + "   ·   Ödül: " + UiKit.money(q.reward), r);
            ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(1000);
            pb.setProgress((int) (game.quests.progress(game) * 1000));
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(UiKit.ACCENT));
            col.addView(pb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(c, 8)));
            if (q.bp != null) note(c, "Mavi hayalet bloklar inşa planını gösterir; turuncu olanlar çatı/döşeme. Plan hücrelerine yerleştirdiğin uygun bloklar sayılır.");
        } else note(c, "Bütün görevler tamamlandı. Usta inşaatçısın!");

        section(c, "Sipariş Teklifleri");
        if (game.economy.offers.isEmpty()) note(c, "Şu an yeni teklif yok. Müşteriler birkaç dakikada bir gelir.");
        for (int i = 0; i < game.economy.offers.size(); i++) {
            final int idx = i;
            Economy.Order o = game.economy.offers.get(i);
            LinearLayout row = card(c);
            row.addView(icon(c, o.item), UiKit.lp(UiKit.dp(c, 36), UiKit.dp(c, 36)));
            textCol(c, o.customer + ": " + o.describe(), "Bütçe: " + UiKit.money(o.reward) + (o.contract ? " · 3 gün" : " · ~1.5 gün") + " · Kalite bonusu var", row);
            smallButton(c, row, "Kabul", 0xff2f8a4f, true, () -> game.acceptOffer(idx));
            smallButton(c, row, "Reddet", 0xff7a3a30, true, () -> game.rejectOffer(idx));
        }
        section(c, "Aktif Siparişler");
        if (game.economy.active.isEmpty()) note(c, "Aktif sipariş yok.");
        float now = game.time.day + game.time.time;
        for (Economy.Order o : game.economy.active) {
            WorldGen.House h = game.worldGen.houses.get(o.house);
            LinearLayout row = card(c);
            row.addView(icon(c, o.item), UiKit.lp(UiKit.dp(c, 36), UiKit.dp(c, 36)));
            float left = o.deadline - now;
            String time = left > 0 ? String.format(java.util.Locale.US, "Kalan: %.0f saat", left * 24) : "SÜRE GEÇTİ (indirimli ödeme)";
            textCol(c, o.customer + ": " + o.describe(), "Hazır: " + Math.min(o.qty, game.available(o.item, o.minTier)) + "/" + o.qty + " · " + time + " · Ödül " + UiKit.money(o.reward)
                    + "\nTeslimat: köyde " + h.owner + " evinin kapısı (sarı işaret)", row);
        }
        section(c, "İstatistikler");
        Quests.Stats s = game.stats;
        note(c, "Kazılan: " + s.dug + " · Çamur: " + s.mudMade + " · Kalıplanan: " + s.bricksMolded + " · Kurutulan: " + s.bricksDried
                + " · Kaliteli: " + s.qualityBricks + " · Fırın: " + s.kilnBatches + " · Konan blok: " + s.placed + " · Kırılan: " + s.broken
                + " · Sipariş: " + s.ordersDone + " · Toplam kazanç: " + UiKit.money(s.earned));
    }

    // ------------------------------------------------------------------ geliştirmeler
    private void upgrades(Context c) {
        note(c, "Sahip olduğun geliştirmeler ve etkileri. Yenilerini Mağaza'dan alabilirsin.");
        String[][] rows = {
                {"Gelişmiş Kürek", game.upgrades.betterShovel ? "Var — toprak/kil/kum 2× hızlı" : "Yok"},
                {"Gelişmiş Kazma", game.upgrades.betterPick ? "Var — taş/tuğla 2× hızlı" : "Yok"},
                {"Ağır Balyoz", game.upgrades.heavyHammer ? "Var — yıkım çok hızlı" : "Yok"},
                {"El Arabası", (game.inv.total(Items.EL_ARABASI) > 0 ? (game.upgrades.bigBarrow ? "Büyük: +80 kapasite" : "Normal: +40 kapasite") : "Yok")},
                {"Kova sayısı", game.buckets + " (her Su Al'da bu kadar su)"},
                {"Depo sandıkları", game.crates + " adet (+" + game.crates * 50 + " kapasite)"},
                {"Otomatik Karıştırıcı", game.upgrades.autoMixer ? "Var — tekneler kendiliğinden karıştırır" : "Yok"},
                {"Makine sayısı", String.valueOf(game.upgrades.machines)},
        };
        for (String[] r : rows) { LinearLayout row = card(c); textCol(c, r[0], r[1], row); }
        section(c, "Kurulu İstasyonlar");
        for (Station s : game.stations) {
            String extra = "";
            if (s instanceof Kiln) extra = " · kapasite " + ((Kiln) s).capacity();
            if (s instanceof MoldStation) extra = " · " + ((MoldStation) s).size() + " gözlü";
            LinearLayout row = card(c);
            textCol(c, s.title(), "Konum: " + s.x + ", " + s.z + extra, row);
        }
        section(c, "Araçlar");
        if (game.vehicles.isEmpty()) note(c, "Henüz aracın yok.");
        for (Vehicle v : game.vehicles) { LinearLayout row = card(c); textCol(c, Vehicle.NAME[v.type], "Kargo: " + v.cargoCount() + "/" + Vehicle.CAPACITY[v.type], row); }
        section(c, "Tarifler");
        for (Crafting.Recipe r : Crafting.ALL) if (r.unlock != Crafting.U_NONE) {
            LinearLayout row = card(c);
            textCol(c, r.name, Crafting.unlocked(r, game.upgrades) ? "Açık" : "Kilitli (Mağaza > Tarifler)", row);
        }
    }

    // ------------------------------------------------------------------ harita
    private void map(Context c) {
        int[] cols = game.mapColors();
        int S = 4;
        Bitmap bmp = Bitmap.createBitmap(World.SX * S, World.SZ * S, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Bitmap small = Bitmap.createBitmap(cols, World.SX, World.SZ, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setFilterBitmap(false);
        cv.drawBitmap(small, null, new Rect(0, 0, World.SX * S, World.SZ * S), p);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(3);
        Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
        tx.setTextSize(15);
        tx.setColor(0xffffffff);
        tx.setShadowLayer(3, 0, 0, 0xff000000);
        for (int i = 0; i < World.ZONE_RECT.length; i++) {
            int[] r = World.ZONE_RECT[i];
            boolean own = game.world.zoneOwned[i];
            st.setColor(own ? 0xff5fd07a : 0xccffffff);
            st.setPathEffect(own ? null : new DashPathEffect(new float[]{10, 8}, 0));
            cv.drawRect(r[0] * S, r[1] * S, r[2] * S, r[3] * S, st);
            cv.drawText(World.ZONE_NAME[i] + (own ? "" : " (" + UiKit.money(World.ZONE_PRICE[i]) + ")"), r[0] * S + 6, r[1] * S + 18, tx);
        }
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (Station s : game.stations) { dot.setColor(0xffe07a3f); cv.drawRect(s.x * S, s.z * S, (s.x + s.sx) * S, (s.z + s.sz) * S, dot); }
        dot.setColor(0xff5fe07a);
        cv.drawCircle(game.worldGen.marketX * S + S / 2f, game.worldGen.marketZ * S + S / 2f, 8, dot);
        cv.drawText("Pazar", game.worldGen.marketX * S + 10, game.worldGen.marketZ * S - 6, tx);
        for (Economy.Order o : game.economy.active) {
            WorldGen.House h = game.worldGen.houses.get(o.house);
            dot.setColor(0xffffd24a);
            cv.drawCircle(h.doorX * S + S / 2f, h.doorZ * S + S / 2f, 8, dot);
            cv.drawText(h.owner, h.doorX * S - 20, h.doorZ * S + 22, tx);
        }
        Quests.Quest q = game.quests.active();
        if (q != null && q.bp != null) {
            dot.setColor(0x9940a8ff);
            for (int[] cell : q.bp.cells) cv.drawRect(cell[0] * S, cell[2] * S, cell[0] * S + S, cell[2] * S + S, dot);
        }
        for (Vehicle v : game.vehicles) { dot.setColor(0xfff0b52a); cv.drawCircle(v.x * S, v.z * S, 6, dot); }
        // oyuncu oku
        Path arrow = new Path();
        float px = game.player.x * S, pz = game.player.z * S;
        float a = game.player.yaw;
        float fx = (float) Math.sin(a), fz = (float) Math.cos(a);
        arrow.moveTo(px + fx * 14, pz + fz * 14);
        arrow.lineTo(px - fx * 8 + fz * 8, pz - fz * 8 - fx * 8);
        arrow.lineTo(px - fx * 8 - fz * 8, pz - fz * 8 + fx * 8);
        arrow.close();
        dot.setColor(0xffffffff);
        cv.drawPath(arrow, dot);
        st.setPathEffect(null);
        st.setColor(0xff000000);
        st.setStrokeWidth(2);
        cv.drawPath(arrow, st);
        ImageView iv = new ImageView(c);
        iv.setImageBitmap(bmp);
        iv.setAdjustViewBounds(true);
        content.addView(iv, UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        note(c, "Beyaz ok: sen · Turuncu: istasyonlar · Sarı: sipariş teslim evleri · Yeşil: Pazar · Mavi: inşaat planı · Kesikli: satın alınabilir arazi");
    }

    // ------------------------------------------------------------------ oyun / ayarlar
    private void gameTab(Context c) {
        LinearLayout r1 = UiKit.row(c);
        content.addView(r1);
        TextView save = UiKit.button(c, "Kaydet", 0xff2f8a4f, 14);
        save.setOnClickListener(v -> cb.saveNow());
        r1.addView(save, UiKit.lpm(c, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 8, 0));
        TextView mm = UiKit.button(c, "Kaydet ve Ana Menü", 0xff7a3a30, 14);
        mm.setOnClickListener(v -> cb.toMainMenu());
        r1.addView(mm);
        section(c, "Ayarlar");
        SettingsPanel.build(c, content, cb.settings(), cb::applySettings);
        section(c, "Kontroller");
        note(c, "Sol alt: joystick (sonuna kadar it = koş, geri çek = geri geri yürü) · Sağda sürükle: kamerayı döndür · İki parmak: yakınlaştır\n"
                + "Kısa dokun: dokunduğun yüzeye blok koy · Basılı tut: dokunduğun bloğu kır · Kır/Koy: nişangahtaki hedef\n"
                + "Bağlam düğmeleri: yaklaştığın istasyona göre değişir (⟳ olanları basılı tut)");
        note(c, "Oyun her dakika ve uygulamadan çıkarken otomatik kaydedilir.");
    }
}
