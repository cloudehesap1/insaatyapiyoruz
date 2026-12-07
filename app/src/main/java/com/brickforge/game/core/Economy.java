package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Ekonomi (EconomySystem): mağaza kataloğu, satış fiyatları, müşteri siparişleri ve sözleşmeler. */
public final class Economy {

    public static final class ShopItem {
        public final int id; public final String cat, name, desc; public final int price;
        ShopItem(int id, String cat, String name, int price, String desc) { this.id = id; this.cat = cat; this.name = name; this.price = price; this.desc = desc; }
    }

    public static final String[] CATS = {"Aletler", "Kalıplar", "Kurutma", "Fırınlar", "Makineler", "Tarifler", "Araçlar", "Arazi"};

    public static final ShopItem[] SHOP = {
            new ShopItem(1, "Aletler", "Gelişmiş Kürek", 300, "Toprak, kil ve kumu 2 kat hızlı kazar"),
            new ShopItem(2, "Aletler", "Gelişmiş Kazma", 450, "Taşı ve tuğlayı 2 kat hızlı kırar"),
            new ShopItem(3, "Aletler", "Ağır Balyoz", 650, "Yapıları çok hızlı yıkar"),
            new ShopItem(4, "Aletler", "Büyük El Arabası", 600, "Taşıma kapasitesi +80 (normal araba +40)"),
            new ShopItem(5, "Aletler", "Ek Kova", 60, "Bir seferde daha fazla su taşı (kova +1)"),
            new ShopItem(10, "Kalıplar", "İkili Kalıp", 150, "Tek seferde 2 tuğla"),
            new ShopItem(11, "Kalıplar", "Dörtlü Kalıp", 400, "Tek seferde 4 tuğla"),
            new ShopItem(12, "Kalıplar", "Büyük Tuğla Kalıbı", 1200, "Tek seferde 8 tuğla (2 hücre)"),
            new ShopItem(13, "Kalıplar", "Taş/Beton Blok Kalıbı", 800, "Taze betondan beton blok döker"),
            new ShopItem(14, "Kalıplar", "Dekoratif Blok Kalıbı", 1500, "Taze betondan dekoratif taş döker"),
            new ShopItem(20, "Kurutma", "Kurutma Rafı", 250, "8 tuğla, 1.5x hızlı kuruma"),
            new ShopItem(21, "Kurutma", "Büyük Kurutma Rafı", 700, "18 tuğla, 1.6x hızlı kuruma"),
            new ShopItem(22, "Kurutma", "Kapalı Kurutma Alanı", 1500, "12 tuğla, 2x hız, yağmurdan korur"),
            new ShopItem(30, "Fırınlar", "Tuğla Fırını", 900, "12 tuğla kapasite (atölyede de yapılabilir)"),
            new ShopItem(31, "Fırınlar", "Gelişmiş Fırın", 2500, "24 tuğla, daha iyi ısı tutar"),
            new ShopItem(32, "Fırınlar", "Otomatik Fırın", 6000, "24 tuğla, odunu kendisi besler, ısıyı dengeler"),
            new ShopItem(33, "Fırınlar", "Endüstriyel Fırın", 15000, "48 tuğla, hızlı ve otomatik"),
            new ShopItem(40, "Makineler", "Otomatik Karıştırıcı", 1800, "Bütün tekneler çamuru kendiliğinden karıştırır"),
            new ShopItem(41, "Makineler", "Beton Mikseri", 3000, "Kum+taş+su'dan taze beton üretir (beton tarifi dahil)"),
            new ShopItem(42, "Makineler", "Otomatik Tuğla Makinesi", 9000, "Çamurdan sürekli yaş tuğla basar"),
            new ShopItem(43, "Makineler", "Ek Karıştırma Teknesi", 120, "İkinci bir çamur teknesi"),
            new ShopItem(44, "Makineler", "Ek Atölye Tezgahı", 200, "İkinci bir tezgah"),
            new ShopItem(50, "Tarifler", "Harç Tarifi", 200, "Kum + kil + su → harç"),
            new ShopItem(51, "Tarifler", "Kiremit Çatı Tarifi", 400, "Pişmiş tuğla + harç → çatı"),
            new ShopItem(52, "Tarifler", "Cam Tarifi", 600, "Fırında kumdan cam, cam → pencere"),
            new ShopItem(53, "Tarifler", "Dekoratif Taş Tarifi", 1200, "Taş blok + harç → dekoratif taş"),
            new ShopItem(54, "Tarifler", "Renkli Tuğla Tarifi", 1500, "Pişmiş tuğla + kil + harç → renkli tuğla"),
            new ShopItem(60, "Araçlar", "Forklift", 8000, "Hızlı taşıma, 140 yük kapasitesi"),
            new ShopItem(61, "Araçlar", "Mini Ekskavatör", 12000, "3x3 alanı tek hamlede kazar"),
            new ShopItem(62, "Araçlar", "Yük Kamyonu", 20000, "En hızlı araç, 320 yük kapasitesi"),
            new ShopItem(70, "Arazi", "Kuzey Tepeleri", World.ZONE_PRICE[1], "Taş ocakları ve tepeler"),
            new ShopItem(71, "Arazi", "Güney Ovası", World.ZONE_PRICE[2], "Geniş düz inşaat alanı"),
            new ShopItem(72, "Arazi", "Batı Nehir Kıyısı", World.ZONE_PRICE[3], "Bol kil ve kum, nehir"),
    };

    public static int sellPrice(int item, int tier) {
        if (!Items.QUALITY[item]) tier = 1;
        return Math.max(1, Math.round(Items.PRICE[item] * Items.TIER_PRICE[tier]));
    }

    // ---------------- Siparişler ----------------
    public static final class Order {
        public String customer; public int house, item, qty, minTier, reward; public float deadline; public boolean contract, accepted;
        public String describe() {
            String t = Items.QUALITY[item] && minTier > 0 ? " (en az " + Items.TIER_NAME[minTier] + ")" : "";
            return qty + " " + Items.NAME[item] + t;
        }
    }

    public final List<Order> offers = new ArrayList<>();
    public final List<Order> active = new ArrayList<>();
    public float offerTimer = 20f;
    private final Random rnd = new Random();

    public void update(float dt, Game g) {
        offerTimer -= dt;
        if (offerTimer <= 0) {
            offerTimer = 150f + rnd.nextFloat() * 90f;
            if (offers.size() < 3) {
                Order o = generate(g, g.stats.contractsUnlocked && rnd.nextFloat() < 0.3f);
                if (o != null) { offers.add(o); g.msg("Yeni sipariş teklifi: " + o.customer + " — " + o.describe()); }
            }
        }
        float now = g.time.day + g.time.time;
        for (int i = active.size() - 1; i >= 0; i--) {
            Order o = active.get(i);
            if (now > o.deadline + 1f) { active.remove(i); g.msg(o.customer + " siparişi iptal etti (süre doldu)"); }
        }
    }

    public Order generate(Game g, boolean contract) {
        if (g.worldGen.houses.isEmpty()) return null;
        List<Integer> pool = new ArrayList<>();
        pool.add(Items.KERPIC); pool.add(Items.KERPIC); pool.add(Items.KURU_TUGLA); pool.add(Items.TOPRAK); pool.add(Items.KUM); pool.add(Items.AHSAP);
        if (g.stats.kilnBatches > 0) { pool.add(Items.PISMIS_TUGLA); pool.add(Items.PISMIS_TUGLA); }
        if (g.upgrades.recipeConcrete) pool.add(Items.BETON_BLOK);
        if (g.upgrades.recipeRoof) pool.add(Items.CATI);
        if (g.upgrades.recipeGlass) pool.add(Items.CAM);
        pool.add(Items.TAS_BLOK);
        Order o = new Order();
        o.house = rnd.nextInt(g.worldGen.houses.size());
        o.customer = g.worldGen.houses.get(o.house).owner;
        o.item = pool.get(rnd.nextInt(pool.size()));
        int base = Items.PRICE[o.item];
        o.qty = Math.max(4, Math.round((contract ? 120 : 20 + rnd.nextInt(30)) / (float) Math.max(1, base) * 4)) ;
        o.qty = Math.min(o.qty, contract ? 200 : 60);
        o.minTier = Items.QUALITY[o.item] && rnd.nextFloat() < 0.4f ? 2 : 0;
        float mult = contract ? 2.2f : 1.4f + rnd.nextFloat() * 0.4f;
        o.reward = Math.round(base * o.qty * mult * (o.minTier >= 2 ? 1.3f : 1f));
        o.contract = contract;
        o.deadline = g.time.day + g.time.time + (contract ? 3f : 1.5f + rnd.nextFloat());
        if (contract) o.customer = "Belediye (Sözleşme)";
        return o;
    }

    public void write(DataOutputStream out) throws IOException {
        writeList(out, offers); writeList(out, active); out.writeFloat(offerTimer);
    }

    private void writeList(DataOutputStream out, List<Order> l) throws IOException {
        out.writeInt(l.size());
        for (Order o : l) {
            out.writeUTF(o.customer); out.writeInt(o.house); out.writeInt(o.item); out.writeInt(o.qty); out.writeInt(o.minTier);
            out.writeInt(o.reward); out.writeFloat(o.deadline); out.writeBoolean(o.contract);
        }
    }

    public void read(DataInputStream in) throws IOException {
        readList(in, offers); readList(in, active); offerTimer = in.readFloat();
        for (Order o : active) o.accepted = true;
    }

    private void readList(DataInputStream in, List<Order> l) throws IOException {
        l.clear();
        int n = in.readInt();
        for (int i = 0; i < n; i++) {
            Order o = new Order();
            o.customer = in.readUTF(); o.house = in.readInt(); o.item = in.readInt(); o.qty = in.readInt(); o.minTier = in.readInt();
            o.reward = in.readInt(); o.deadline = in.readFloat(); o.contract = in.readBoolean();
            l.add(o);
        }
    }
}
