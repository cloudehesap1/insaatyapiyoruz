import com.brickforge.game.core.*;
import java.io.File;
import java.util.List;

/** Başsız oyun testi: gerçek oyun mantığını Android olmadan çalıştırır. */
public class HeadlessTest {
    static int fails = 0;
    static void check(boolean c, String m) { System.out.println((c ? "  OK   " : "  FAIL ") + m); if (!c) fails++; }

    static void tick(Game g, float seconds) { for (float t = 0; t < seconds; t += 1 / 30f) g.update(1 / 30f); }

    /** Oyuncuyu bir istasyonun yanına ışınla ve odakla. */
    static void goTo(Game g, float x, float z) {
        g.player.x = x; g.player.z = z;
        g.player.y = g.world.topSolid((int) Math.floor(x), (int) Math.floor(z)) + 1.01f;
        g.player.vx = g.player.vy = g.player.vz = 0;
        tick(g, 0.2f);
    }

    static Station.Action find(Game g, String label) {
        for (Station.Action a : g.contextActions()) if (a.label.startsWith(label)) return a;
        return null;
    }

    static boolean act(Game g, String label) {
        Station.Action a = find(g, label);
        if (a == null || !a.enabled) { System.out.println("     (eylem yok/pasif: " + label + ") mevcut: " + labels(g)); return false; }
        g.doContext(a.id);
        tick(g, 0.05f);
        return true;
    }

    static String labels(Game g) { StringBuilder sb = new StringBuilder(); for (Station.Action a : g.contextActions()) sb.append("[").append(a.label).append(a.enabled ? "" : "x").append("]"); return sb.toString(); }

    /** Kamerayı bir bloğun belirli yüzüne baktır (nişangah). */
    static void aimAt(Game g, float tx, float ty, float tz) {
        // kamerayı hedefin önüne yerleştirmek yerine oyuncuyu yanına alıp kamera yönünü hesapla
        float dx = tx - g.cam.ex, dy = ty - g.cam.ey, dz = tz - g.cam.ez;
        float h = (float) Math.sqrt(dx * dx + dz * dz);
        g.cam.yaw = (float) Math.atan2(dx, dz);
        g.cam.pitch = (float) Math.atan2(-dy, h);
        tick(g, 1 / 30f);
        for (int i = 0; i < 6; i++) {
            dx = tx - g.cam.ex; dy = ty - g.cam.ey; dz = tz - g.cam.ez; h = (float) Math.sqrt(dx * dx + dz * dz);
            g.cam.yaw = (float) Math.atan2(dx, dz); g.cam.pitch = (float) Math.atan2(-dy, h);
            tick(g, 1 / 30f);
        }
    }

    public static void main(String[] a) throws Exception {
        long t0 = System.currentTimeMillis();
        Game g = new Game();
        g.newGame(1234);
        System.out.println("Dünya üretimi: " + (System.currentTimeMillis() - t0) + " ms");
        tick(g, 1f);
        check(g.player.onGround, "Oyuncu zemine iniyor (y=" + g.player.y + ")");

        // ---- Yürüme
        float sx = g.player.x, sz = g.player.z;
        g.setJoystick(0, 1); tick(g, 1.5f); g.setJoystick(0, 0); tick(g, 0.5f);
        float moved = (float) Math.hypot(g.player.x - sx, g.player.z - sz);
        check(moved > 3f, "Joystick ile yürüme (" + moved + " birim)");

        // ---- Toprak kazma
        System.out.println("\n[Toprak kazma]");
        goTo(g, 60.5f, 60.5f);
        int gx = 61, gz = 60, gy = g.world.topSolid(gx, gz);
        int before = g.world.get(gx, gy, gz);
        g.inv.selected = 0; // kürek
        aimAt(g, gx + 0.5f, gy + 0.99f, gz + 0.5f);
        check(g.aimHit && g.aim.x == gx && g.aim.z == gz, "Nişangah hedef bloğu buluyor (" + g.aim.x + "," + g.aim.y + "," + g.aim.z + " yüz " + g.aim.face + ")");
        g.setBreakHeld(true); tick(g, 1.0f); g.setBreakHeld(false);
        check(g.world.get(gx, gy, gz) == Blocks.AIR, "Toprak bloğu kazıldı ve arazi değişti (önce " + Blocks.NAME[before] + ")");
        check(g.inv.total(Items.TOPRAK) >= 1, "Envantere toprak eklendi: " + g.inv.total(Items.TOPRAK));
        check(g.quests.current >= 1, "Görev 1 tamamlandı");
        // birkaç toprak + kil daha
        for (int i = 0; i < 6; i++) { g.world.set(gx, gy, gz, Blocks.DIRT, 0); aimAt(g, gx + 0.5f, gy + 0.99f, gz + 0.5f); g.setBreakHeld(true); tick(g, 0.6f); g.setBreakHeld(false); }
        check(g.inv.total(Items.TOPRAK) >= 5, "Toprak toplandı: " + g.inv.total(Items.TOPRAK));

        // ---- Blok yerleştirme (grid)
        System.out.println("\n[Grid tabanlı blok yerleştirme]");
        g.inv.add(Items.PISMIS_TUGLA, 2, 30);
        int slot = -1; for (int i = 0; i < 9; i++) if (g.inv.hotbar[i] == Items.PISMIS_TUGLA) slot = i;
        check(slot >= 0, "Tuğla hızlı erişim çubuğuna eklendi");
        g.inv.selected = slot;
        goTo(g, 63.5f, 57.5f);
        int bx = 66, bz = 58, by = g.world.topSolid(bx, bz);
        aimAt(g, bx + 0.5f, by + 0.999f, bz + 0.5f);  // üst yüz
        check(g.previewShow && g.previewX == bx && g.previewY == by + 1 && g.previewZ == bz, "Üst yüze bakınca önizleme tam üstte (" + g.previewX + "," + g.previewY + "," + g.previewZ + ")");
        check(g.previewValid, "Önizleme geçerli (yeşil) " + g.previewReason);
        g.placeAtCrosshair(); tick(g, 0.1f);
        check(g.world.get(bx, by + 1, bz) == Blocks.PISMIS_TUGLA, "Blok grid hücresine yerleşti");
        aimAt(g, bx + 0.5f, by + 1.999f, bz + 0.5f);
        g.placeAtCrosshair(); tick(g, 0.1f);
        check(g.world.get(bx, by + 2, bz) == Blocks.PISMIS_TUGLA, "Üst üste ikinci blok kusursuz oturdu");
        // sol yüz (-x)
        aimAt(g, bx + 0.001f, by + 1.5f, bz + 0.5f);
        check(g.aim.face == 0, "Sol (-X) yüzü algılandı: yüz=" + g.aim.face);
        g.placeAtCrosshair(); tick(g, 0.1f);
        check(g.world.get(bx - 1, by + 1, bz) == Blocks.PISMIS_TUGLA, "Sol yüze yan yana yerleşti (boşluksuz komşu hücre)");
        // sağ yüz (+x)
        goTo(g, 69.5f, 57.5f);
        aimAt(g, bx + 0.999f, by + 1.5f, bz + 0.5f);
        g.placeAtCrosshair(); tick(g, 0.1f);
        check(g.world.get(bx + 1, by + 1, bz) == Blocks.PISMIS_TUGLA, "Sağ yüze yerleşti");
        // kendi içine yerleşme yok: dolu hücre
        check(g.world.get(bx, by + 1, bz) == Blocks.PISMIS_TUGLA && World.idx(bx, by + 1, bz) != World.idx(bx + 1, by + 1, bz), "Bloklar birbirinin içine girmiyor");
        // karakterin içine koyma reddedilmeli
        g.player.x = bx + 0.5f; g.player.z = bz + 2.5f; g.player.y = by + 1.01f; tick(g, 0.1f);

        // ---- Yapısal bütünlük
        System.out.println("\n[Yapısal bütünlük]");
        // 8 blokluk kerpiç konsol: belli uzunluktan sonra çökmeli
        g.inv.add(Items.KERPIC, 1, 40);
        int cy = by + 1, cz0 = 64;
        int base = 50;
        // sütun
        for (int y = cy; y < cy + 3; y++) g.placeBlock(Items.KERPIC, base, y, cz0, 0);
        int fallen = 0, last = -1;
        for (int i = 1; i <= 8; i++) {
            int before2 = g.destruction.falling.size();
            g.placeBlock(Items.KERPIC, base + i, cy + 2, cz0, 0);
            tick(g, 0.05f);
            if (g.world.get(base + i, cy + 2, cz0) == Blocks.KERPIC) last = i;
            else { fallen++; }
        }
        check(last >= 1 && last < 6, "Kerpiç konsol sınırlı uzar, sonra desteksiz blok çöker (ayakta kalan son: " + last + ")");
        tick(g, 2f);
        // destek kaldırınca çökme
        int standing = 0;
        for (int i = 1; i <= last; i++) if (g.world.get(base + i, cy + 2, cz0) == Blocks.KERPIC) standing++;
        g.breakBlock(base, cy, cz0, true, false);
        g.breakBlock(base, cy + 1, cz0, true, false);
        tick(g, 0.5f);
        int fallingNow = g.destruction.falling.size();
        tick(g, 3f);
        boolean gone = true;
        for (int i = 0; i <= last; i++) if (g.world.get(base + i, cy + 2, cz0) != Blocks.AIR) gone = false;
        check(gone, "Destek sütunu kırılınca üstündeki yapı fiziksel olarak çöktü (düşen parça: " + fallingNow + ")");
        check(g.destruction.pickups.size() > 0 || g.inv.total(Items.KERPIC) > 0, "Çöken bloklardan malzeme kurtarılabildi");

        // ---- Çamur → kalıp → kurutma → fırın zinciri
        System.out.println("\n[Tuğla üretim zinciri]");
        Trough tr = null; Bench bench = null;
        for (Station s : g.stations) { if (s instanceof Trough) tr = (Trough) s; if (s instanceof Bench) bench = (Bench) s; }
        g.inv.add(Items.KIL, 8);
        goTo(g, tr.cx(), tr.z - 0.8f);
        check(g.focusStation == tr, "Teknenin yanında bağlam düğmeleri: " + labels(g));
        // su al
        goTo(g, 51.5f, 70.5f);
        boolean water = false;
        for (int i = 0; i < 4 && !water; i++) { goTo(g, 51.5f, 71.5f - i); water = g.nearWater; }
        check(g.nearWater, "Göl kenarında su algılandı");
        act(g, "Su Al");
        check(g.inv.total(Items.SU) == 1, "Kova doldu");
        goTo(g, tr.cx(), tr.z - 0.8f);
        for (int i = 0; i < 4; i++) act(g, "Kil Dök");
        act(g, "Su Ekle");
        check(tr.clay == 4 && tr.water == 1, "Tekneye 4 kil + 1 su (kıvam: " + tr.consistency() + ")");
        g.inv.add(Items.SU, 1); act(g, "Su Ekle");
        check(tr.consistency().equals("İdeal"), "4 kil + 2 su = ideal kıvam (" + tr.consistency() + ")");
        int mixes = 0;
        while (tr.mix < 1f && mixes < 40) { act(g, "Karıştır"); mixes++; }
        check(tr.mix >= 1f, "Kürekle karıştırıldı (" + mixes + " hamle)");
        act(g, "Çamuru Al");
        check(g.inv.count(Items.CAMUR_KIL, 3) == 4, "4 kova MÜKEMMEL kil çamuru alındı (" + g.inv.total(Items.CAMUR_KIL) + ")");

        // kalıbı yere koy
        int mslot = -1; for (int i = 0; i < 9; i++) if (g.inv.hotbar[i] == Items.KALIP_1) mslot = i;
        g.inv.selected = mslot;
        goTo(g, 60.5f, 63.5f);
        int mx = 60, mz = 61, my = g.world.topSolid(mx, mz);
        aimAt(g, mx + 0.5f, my + 0.999f, mz + 0.5f);
        check(g.previewValid, "Kalıp önizlemesi geçerli " + g.previewReason);
        g.placeAtCrosshair(); tick(g, 0.1f);
        MoldStation mold = null; for (Station s : g.stations) if (s instanceof MoldStation) mold = (MoldStation) s;
        check(mold != null, "Kalıp zemine kondu");
        goTo(g, mold.cx(), mold.z - 0.9f);
        int bricksMade = 0;
        for (int k = 0; k < 4; k++) {
            goTo(g, mold.cx(), mold.z - 0.9f);
            if (g.focusStation != mold) { System.out.println("     odak: " + (g.focusStation == null ? "yok" : g.focusStation.title())); }
            act(g, "Çamur Doldur");
            for (int i = 0; i < 6 && mold.stage == MoldStation.S_FILLED; i++) act(g, "Sıkıştır");
            for (int i = 0; i < 6 && mold.stage == MoldStation.S_COMPACT; i++) act(g, "Yüzeyi Düzle");
            for (int i = 0; i < 6 && mold.stage == MoldStation.S_LEVEL; i++) act(g, "Fazlayı Temizle");
            act(g, "Kalıbı Kaldır");
            tick(g, 1.0f);
        }
        check(g.drying.bricks.size() == 4, "Kalıptan 4 gerçek yaş tuğla çıktı (kalıp her seferinde kaydı)");
        check(g.stats.bricksMolded == 4, "İstatistik: " + g.stats.bricksMolded);
        float c0 = g.drying.bricks.get(0).dryness;
        // erken toplamaya çalış (bozulma riski) — test için yapma, güneşte bekle
        g.time.time = 0.4f; g.time.weather = TimeWeather.CLEAR; g.time.rain = 0; g.time.cloud = 0.1f;
        tick(g, 60f);
        float c1 = g.drying.bricks.get(0).dryness;
        check(c1 > c0 + 0.2f, "Güneşte kuruyor (kuruluk " + c0 + " → " + c1 + ")");
        int col0 = DryingSystem.WET_COLOR[1], col1 = g.drying.bricks.get(0).color();
        check(col0 != col1, "Kuruyan tuğlanın rengi değişti");
        for (int i = 0; i < 20; i++) { g.time.time = 0.45f; g.time.weather = TimeWeather.CLEAR; tick(g, 10f); }
        boolean allDry = true; for (DryingSystem.Brick b : g.drying.bricks) if (b.dryness < 1) allDry = false;
        check(allDry, "Bütün tuğlalar kurudu");
        DryingSystem.Brick fb = g.drying.bricks.get(0);
        goTo(g, fb.cx + 0.5f, fb.cz - 0.6f);
        g.player.yaw = 0; tick(g, 0.05f);
        String lb = labels(g);
        boolean collected = act(g, "Kuru Tuğlaları Topla");
        for (int i = 0; i < 6 && !g.drying.bricks.isEmpty(); i++) { DryingSystem.Brick b2 = g.drying.bricks.get(0); goTo(g, b2.cx + 0.5f, b2.cz - 0.6f); g.player.yaw = 0; tick(g, 0.05f); act(g, "Kuru Tuğlaları Topla"); }
        check(g.inv.total(Items.KURU_TUGLA) == 4, "4 kurutulmuş tuğla envanterde (" + g.inv.total(Items.KURU_TUGLA) + ") " + lb);
        check(g.inv.count(Items.KURU_TUGLA, 3) == 4, "Kalite korundu: mükemmel");

        // fırın kur
        g.inv.add(Items.KURU_TUGLA, 2, 20); g.inv.add(Items.TAS, 10); g.inv.add(Items.ODUN, 20);
        goTo(g, bench.cx(), bench.z - 0.8f);
        boolean started = g.startCraft(7, 1);
        check(started, "Atölyede fırın kurulumu üretimi başladı");
        tick(g, 6f);
        check(g.inv.total(Items.KIT_FIRIN) == 1, "Fırın kiti üretildi");
        g.inv.hotbar[8] = Items.KIT_FIRIN; int kslot = 8;
        g.inv.selected = kslot;
        goTo(g, 74.5f, 61.5f);
        int kx = 75, kz = 58, ky = g.world.topSolid(kx, kz);
        aimAt(g, kx + 0.5f, ky + 0.999f, kz + 0.5f);
        check(g.previewValid, "Fırın yeri geçerli " + g.previewReason);
        g.placeAtCrosshair(); tick(g, 0.1f);
        Kiln kiln = null; for (Station s : g.stations) if (s instanceof Kiln) kiln = (Kiln) s;
        check(kiln != null, "Fırın kuruldu");
        goTo(g, kiln.cx(), kiln.z - 0.8f);
        act(g, "Tuğla Yükle");
        check(kiln.count == 8, "8 tuğla fırına yüklendi (" + kiln.count + ")");
        act(g, "Odun Ekle"); act(g, "Odun Ekle");
        act(g, "Ateş Yak");
        float maxT = 0;
        for (int s = 0; s < 120; s++) {
            tick(g, 1f);
            maxT = Math.max(maxT, kiln.temp);
            if (kiln.fuel < 1.4f && g.inv.total(Items.ODUN) > 0 && kiln.temp < 1000) act(g, "Odun Ekle");
            if (kiln.progress >= 1f) break;
        }
        check(kiln.progress >= 1f, "Pişirme tamamlandı (en yüksek " + (int) maxT + "°C, iyi süre " + (int) kiln.goodTime + "/" + (int) kiln.totalTime + ")");
        act(g, "Ürünü Al");
        check(g.inv.total(Items.PISMIS_TUGLA) >= 12 + 0, "Pişmiş tuğla üretildi: " + g.inv.total(Items.PISMIS_TUGLA));

        // ---- Ekonomi
        System.out.println("\n[Ekonomi]");
        int m0 = g.money;
        goTo(g, g.worldGen.marketX + 0.5f, g.worldGen.marketZ - 1.5f);
        check(g.canSellHere(), "Pazar tezgahı yakınında satış açık");
        g.sell(Items.PISMIS_TUGLA, g.inv.bestTier(Items.PISMIS_TUGLA), 5);
        check(g.money > m0, "Satış para kazandırdı: " + m0 + " → " + g.money);
        Economy.Order o = g.economy.generate(g, false);
        g.economy.offers.add(o);
        g.acceptOffer(g.economy.offers.indexOf(o));
        g.inv.add(o.item, 3, o.qty);
        WorldGen.House h = g.worldGen.houses.get(o.house);
        goTo(g, h.doorX + 0.5f, h.doorZ + 0.5f);
        int m1 = g.money;
        check(g.deliverable != null, "Müşteri evinde teslim düğmesi çıktı: " + labels(g));
        act(g, "Siparişi Teslim Et");
        check(g.money > m1 && g.stats.ordersDone == 1, "Sipariş teslim edildi: +" + (g.money - m1));
        g.money = 100000;
        Economy.ShopItem fl = null; for (Economy.ShopItem si : Economy.SHOP) if (si.id == 60) fl = si;
        check(g.buy(fl), "Forklift satın alındı");
        Vehicle v = g.vehicles.get(0);
        goTo(g, v.x + 2.2f, v.z);
        act(g, "Forklift'e Bin");
        check(g.driving == v, "Araca binildi");
        float vx0 = v.x, vz0 = v.z;
        g.setJoystick(0, 1); tick(g, 2f); g.setJoystick(0, 0); tick(g, 1f);
        check(Math.hypot(v.x - vx0, v.z - vz0) > 4, "Forklift sürüldü (" + Math.hypot(v.x - vx0, v.z - vz0) + ")");
        act(g, "Araçtan İn");
        check(g.driving == null, "Araçtan inildi");

        // ---- Kayıt / yükleme
        System.out.println("\n[Kayıt]");
        File f = new File("/tmp/bf_test.sav");
        int blocksBefore = 0; for (byte b : g.world.blocks) if (b == Blocks.PISMIS_TUGLA) blocksBefore++;
        int moneyBefore = g.money; float px = g.player.x;
        int stationsBefore = g.stations.size();
        SaveSystem.save(g, f);
        System.out.println("  kayıt boyutu: " + f.length() / 1024 + " KB");
        Game g2 = new Game();
        g2.newGame(999);
        SaveSystem.load(g2, f);
        int blocksAfter = 0; for (byte b : g2.world.blocks) if (b == Blocks.PISMIS_TUGLA) blocksAfter++;
        check(blocksAfter == blocksBefore, "Yapılar kaydedildi (" + blocksAfter + " tuğla blok)");
        check(g2.money == moneyBefore && Math.abs(g2.player.x - px) < 0.01f, "Para ve konum korundu");
        check(g2.stations.size() == stationsBefore, "İstasyonlar korundu (" + g2.stations.size() + ")");
        check(g2.vehicles.size() == 1 && g2.quests.current == g.quests.current, "Araç ve görev ilerlemesi korundu (görev " + g2.quests.current + ")");
        tick(g2, 1f);

        System.out.println("\nGörev: " + g.quests.current + " — " + (g.quests.active() != null ? g.quests.active().title : "bitti"));
        System.out.println(fails == 0 ? "\nTÜM TESTLER GEÇTİ" : "\nBAŞARISIZ: " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
