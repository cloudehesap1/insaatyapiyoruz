package com.brickforge.game.core;

/** Eşya tanımları: aletler, hammaddeler, bloklar, kurulum kitleri. */
public final class Items {
    private Items() {}

    public static final int NONE = 0;
    // Aletler
    public static final int KUREK = 1, KAZMA = 2, BALYOZ = 3, EL_ARABASI = 4, KARISTIRMA_KUREGI = 5, KOVA = 6,
            KALIP_1 = 7, KALIP_2 = 8, KALIP_4 = 9, KALIP_BUYUK = 10, KALIP_TAS = 11, KALIP_DEKOR = 12;
    // Hammaddeler / ara ürünler
    public static final int TOPRAK = 20, KIL = 21, KUM = 22, TAS = 23, ODUN = 24, SU = 25, CAMUR_TOPRAK = 26,
            CAMUR_KIL = 27, YAS_KERPIC = 28, YAS_TUGLA = 29, HARC = 30, BETON_HARCI = 31;
    // Blok eşyaları
    public static final int KERPIC = 40, KURU_TUGLA = 41, PISMIS_TUGLA = 42, TAS_BLOK = 43, BETON = 44, AHSAP = 45,
            CAM = 46, DEKOR_TAS = 47, RENKLI_TUGLA = 48, CATI = 49, MERDIVEN = 50, KAPI = 51, PENCERE = 52, CIT = 53,
            SUTUN = 54, BETON_BLOK = 55, DOSEME = 56, DEPO = 57;
    // Kurulum kitleri (yere yerleştirilen istasyonlar)
    public static final int KIT_FIRIN = 60, KIT_GELISMIS_FIRIN = 61, KIT_OTOMATIK_FIRIN = 62, KIT_ENDUSTRIYEL_FIRIN = 63,
            KIT_RAF = 64, KIT_BUYUK_RAF = 65, KIT_KAPALI_RAF = 66, KIT_TEKNE = 67, KIT_MIKSER = 68,
            KIT_TUGLA_MAKINESI = 69, KIT_TEZGAH = 70;
    public static final int COUNT = 72;

    public static final int K_TOOL = 0, K_RESOURCE = 1, K_BLOCK = 2, K_KIT = 3, K_WET = 4;

    public static final String[] NAME = new String[COUNT];
    public static final int[] KIND = new int[COUNT];
    public static final int[] BLOCK = new int[COUNT];       // yerleştirilebilir blok
    public static final int[] PRICE = new int[COUNT];       // normal kalite satış fiyatı (₺)
    public static final int[] COLOR = new int[COUNT];       // simge rengi
    public static final boolean[] QUALITY = new boolean[COUNT];
    public static final int[] STATION = new int[COUNT];     // kit -> istasyon türü

    public static final String[] TIER_NAME = {"Kötü", "Normal", "İyi", "Mükemmel"};
    public static final float[] TIER_PRICE = {0.5f, 1.0f, 1.3f, 1.7f};
    public static final float[] TIER_STRENGTH = {0.7f, 0.9f, 1.0f, 1.15f};

    private static void d(int id, String n, int kind, int block, int price, int color, boolean q) {
        NAME[id] = n; KIND[id] = kind; BLOCK[id] = block; PRICE[id] = price; COLOR[id] = color; QUALITY[id] = q;
    }

    static {
        for (int i = 0; i < COUNT; i++) { NAME[i] = ""; STATION[i] = -1; }
        d(KUREK, "Kürek", K_TOOL, 0, 0, 0xff8b6a43, false);
        d(KAZMA, "Kazma", K_TOOL, 0, 0, 0xff7d8a96, false);
        d(BALYOZ, "Balyoz", K_TOOL, 0, 0, 0xff5c5f63, false);
        d(EL_ARABASI, "El Arabası", K_TOOL, 0, 0, 0xff3d8f4f, false);
        d(KARISTIRMA_KUREGI, "Karıştırma Küreği", K_TOOL, 0, 0, 0xffa0784c, false);
        d(KOVA, "Kova", K_TOOL, 0, 0, 0xff9aa6b2, false);
        d(KALIP_1, "Tekli Kalıp", K_TOOL, 0, 0, 0xffb08a58, false);
        d(KALIP_2, "İkili Kalıp", K_TOOL, 0, 0, 0xffb08a58, false);
        d(KALIP_4, "Dörtlü Kalıp", K_TOOL, 0, 0, 0xffb08a58, false);
        d(KALIP_BUYUK, "Büyük Tuğla Kalıbı", K_TOOL, 0, 0, 0xffa07848, false);
        d(KALIP_TAS, "Taş/Beton Blok Kalıbı", K_TOOL, 0, 0, 0xff8a8a8a, false);
        d(KALIP_DEKOR, "Dekoratif Blok Kalıbı", K_TOOL, 0, 0, 0xffcfc4a8, false);

        d(TOPRAK, "Toprak", K_RESOURCE, Blocks.DIRT, 1, 0xff7a5638, false);
        d(KIL, "Kil", K_RESOURCE, Blocks.CLAY, 2, 0xff9aa0a8, false);
        d(KUM, "Kum", K_RESOURCE, Blocks.SAND, 2, 0xffd9c58c, false);
        d(TAS, "Taş", K_RESOURCE, Blocks.STONE, 3, 0xff8c8c8c, false);
        d(ODUN, "Odun", K_RESOURCE, Blocks.LOG, 3, 0xff6b4a2b, false);
        d(SU, "Su Kovası", K_RESOURCE, 0, 0, 0xff3a78b8, false);
        d(CAMUR_TOPRAK, "Toprak Çamuru", K_RESOURCE, 0, 3, 0xff5a3f2a, true);
        d(CAMUR_KIL, "Kil Çamuru", K_RESOURCE, 0, 5, 0xff6d6a6a, true);
        d(YAS_KERPIC, "Yaş Kerpiç", K_WET, 0, 2, 0xff5e4330, true);
        d(YAS_TUGLA, "Yaş Kil Tuğla", K_WET, 0, 3, 0xff6b6460, true);
        d(HARC, "Harç", K_RESOURCE, 0, 8, 0xffbdb5a5, false);
        d(BETON_HARCI, "Taze Beton", K_RESOURCE, Blocks.BETON, 14, 0xff9e9e98, false);

        d(KERPIC, "Kerpiç", K_BLOCK, Blocks.KERPIC, 8, 0xffb89a6c, true);
        d(KURU_TUGLA, "Kurutulmuş Tuğla", K_BLOCK, Blocks.KURU_TUGLA, 10, 0xffc8b49a, true);
        d(PISMIS_TUGLA, "Pişmiş Tuğla", K_BLOCK, Blocks.PISMIS_TUGLA, 22, 0xffa8482e, true);
        d(TAS_BLOK, "Taş Blok", K_BLOCK, Blocks.TAS_BLOK, 12, 0xff9b978f, false);
        d(BETON, "Beton", K_BLOCK, Blocks.BETON, 18, 0xffa9a9a4, false);
        d(AHSAP, "Ahşap", K_BLOCK, Blocks.AHSAP, 6, 0xffb4864e, false);
        d(CAM, "Cam", K_BLOCK, Blocks.CAM, 25, 0xffbfe3ee, true);
        d(DEKOR_TAS, "Dekoratif Taş", K_BLOCK, Blocks.DEKOR_TAS, 40, 0xffd8d0bd, true);
        d(RENKLI_TUGLA, "Renkli Tuğla", K_BLOCK, Blocks.RENKLI_TUGLA, 35, 0xffe0b84a, true);
        d(CATI, "Kiremit Çatı", K_BLOCK, Blocks.CATI, 20, 0xffb5502f, false);
        d(MERDIVEN, "Merdiven", K_BLOCK, Blocks.MERDIVEN, 16, 0xffb4864e, false);
        d(KAPI, "Kapı", K_BLOCK, Blocks.KAPI, 30, 0xff8a5a32, false);
        d(PENCERE, "Pencere", K_BLOCK, Blocks.PENCERE, 38, 0xffcfe6ef, false);
        d(CIT, "Çit", K_BLOCK, Blocks.CIT, 5, 0xff9a7246, false);
        d(SUTUN, "Sütun", K_BLOCK, Blocks.SUTUN, 30, 0xffe3ddcf, false);
        d(BETON_BLOK, "Beton Blok", K_BLOCK, Blocks.BETON_BLOK, 30, 0xff8f9396, true);
        d(DOSEME, "Döşeme", K_BLOCK, Blocks.DOSEME, 5, 0xffb4864e, false);
        d(DEPO, "Depo Sandığı", K_BLOCK, Blocks.DEPO, 40, 0xff9c7444, false);

        d(KIT_FIRIN, "Tuğla Fırını (kurulum)", K_KIT, 0, 0, 0xff8a3a24, false);
        d(KIT_GELISMIS_FIRIN, "Gelişmiş Fırın (kurulum)", K_KIT, 0, 0, 0xff6a2a1c, false);
        d(KIT_OTOMATIK_FIRIN, "Otomatik Fırın (kurulum)", K_KIT, 0, 0, 0xff55555a, false);
        d(KIT_ENDUSTRIYEL_FIRIN, "Endüstriyel Fırın (kurulum)", K_KIT, 0, 0, 0xff3c4046, false);
        d(KIT_RAF, "Kurutma Rafı (kurulum)", K_KIT, 0, 0, 0xffa07a4a, false);
        d(KIT_BUYUK_RAF, "Büyük Kurutma Rafı (kurulum)", K_KIT, 0, 0, 0xff8f6a3d, false);
        d(KIT_KAPALI_RAF, "Kapalı Kurutma Alanı (kurulum)", K_KIT, 0, 0, 0xff7a5a33, false);
        d(KIT_TEKNE, "Karıştırma Teknesi (kurulum)", K_KIT, 0, 0, 0xff7d5a36, false);
        d(KIT_MIKSER, "Beton Mikseri (kurulum)", K_KIT, 0, 0, 0xffd9822b, false);
        d(KIT_TUGLA_MAKINESI, "Otomatik Tuğla Makinesi (kurulum)", K_KIT, 0, 0, 0xff2f6fa8, false);
        d(KIT_TEZGAH, "Atölye Tezgahı (kurulum)", K_KIT, 0, 0, 0xff8a6238, false);

        STATION[KIT_FIRIN] = Station.KILN; STATION[KIT_GELISMIS_FIRIN] = Station.KILN;
        STATION[KIT_OTOMATIK_FIRIN] = Station.KILN; STATION[KIT_ENDUSTRIYEL_FIRIN] = Station.KILN;
        STATION[KIT_RAF] = Station.RACK; STATION[KIT_BUYUK_RAF] = Station.RACK; STATION[KIT_KAPALI_RAF] = Station.RACK;
        STATION[KIT_TEKNE] = Station.TROUGH; STATION[KIT_MIKSER] = Station.MIXER;
        STATION[KIT_TUGLA_MAKINESI] = Station.PRESS; STATION[KIT_TEZGAH] = Station.BENCH;
    }

    public static boolean isTool(int id) { return id > 0 && id < COUNT && KIND[id] == K_TOOL; }
    public static boolean isMold(int id) { return id >= KALIP_1 && id <= KALIP_DEKOR; }
    public static boolean countsCapacity(int id) { return id > 0 && id < COUNT && (KIND[id] == K_RESOURCE || KIND[id] == K_BLOCK || KIND[id] == K_WET); }

    /** Kalıbın gözü (kaç tuğla çıkardığı). */
    public static int moldSize(int id) {
        switch (id) {
            case KALIP_1: return 1;
            case KALIP_2: return 2;
            case KALIP_4: return 4;
            case KALIP_BUYUK: return 8;
            case KALIP_TAS: return 2;
            case KALIP_DEKOR: return 2;
            default: return 0;
        }
    }

    public static String display(int id, int tier) {
        if (id <= 0 || id >= COUNT) return "";
        return QUALITY[id] ? NAME[id] + " (" + TIER_NAME[tier] + ")" : NAME[id];
    }
}
