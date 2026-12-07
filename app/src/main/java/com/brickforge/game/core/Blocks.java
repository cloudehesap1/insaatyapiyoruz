package com.brickforge.game.core;

/** Blok türleri ve özellikleri. Her normal blok 1x1x1 grid hücresi kaplar. */
public final class Blocks {
    private Blocks() {}

    public static final int AIR = 0, GRASS = 1, DIRT = 2, CLAY = 3, SAND = 4, STONE = 5, LOG = 6, LEAVES = 7,
            WATER = 8, BEDROCK = 9, FLOWER_R = 10, FLOWER_Y = 11, TALLGRASS = 12, GRAVEL = 13;
    public static final int KERPIC = 20, KURU_TUGLA = 21, PISMIS_TUGLA = 22, TAS_BLOK = 23, BETON = 24, AHSAP = 25,
            CAM = 26, DEKOR_TAS = 27, RENKLI_TUGLA = 28, CATI = 29, MERDIVEN = 30, KAPI = 31, PENCERE = 32, CIT = 33,
            SUTUN = 34, BETON_BLOK = 35, DOSEME = 36, DEPO = 37;
    public static final int COUNT = 40;

    // Şekiller
    public static final int S_NONE = -1, S_CUBE = 0, S_CROSS = 1, S_STAIRS = 2, S_ROOF = 3, S_DOOR = 4, S_PANE = 5,
            S_FENCE = 6, S_COLUMN = 7, S_SLAB = 8, S_LIQUID = 9;

    // Malzeme sınıfları (ses/parçacık için)
    public static final int M_EARTH = 0, M_SAND = 1, M_STONE = 2, M_WOOD = 3, M_BRICK = 4, M_CONCRETE = 5,
            M_GLASS = 6, M_PLANT = 7, M_LEAF = 8, M_CLAY = 9;

    // Doku döşemeleri (TextureAtlas ile aynı sıra)
    public static final int T_GRASS_TOP = 0, T_GRASS_SIDE = 1, T_DIRT = 2, T_CLAY = 3, T_SAND = 4, T_STONE = 5,
            T_LOG_SIDE = 6, T_LOG_TOP = 7, T_LEAVES = 8, T_WATER = 9, T_BEDROCK = 10, T_FLOWER_R = 11,
            T_FLOWER_Y = 12, T_TALLGRASS = 13, T_GRAVEL = 14, T_WHITE = 15, T_KERPIC = 16, T_KURU_TUGLA = 17,
            T_PISMIS = 18, T_TAS_BLOK = 19, T_BETON = 20, T_AHSAP = 21, T_CAM = 22, T_DEKOR = 23, T_RENKLI = 24,
            T_CATI = 25, T_KAPI = 26, T_PENCERE = 27, T_CIT = 28, T_SUTUN = 29, T_BETON_BLOK = 30, T_DEPO = 31,
            T_DEPO_TOP = 32, T_CRACK = 33, T_STONE_TOP = 34, T_COUNT = 35;

    public static final String[] NAME = new String[COUNT];
    public static final int[] SHAPE = new int[COUNT];
    public static final int[] TILE_TOP = new int[COUNT], TILE_SIDE = new int[COUNT], TILE_BOTTOM = new int[COUNT];
    public static final boolean[] SOLID = new boolean[COUNT];      // çarpışma
    public static final boolean[] OPAQUE = new boolean[COUNT];     // komşu yüzleri gizler
    public static final boolean[] REPLACEABLE = new boolean[COUNT];// üzerine blok konabilir (çimen, çiçek)
    public static final boolean[] ROTATABLE = new boolean[COUNT];
    public static final float[] HARDNESS = new float[COUNT];       // elle kırma süresi (sn)
    public static final int[] MATERIAL = new int[COUNT];
    public static final int[] DROP = new int[COUNT];               // düşen eşya
    public static final float[] MAX_SUPPORT = new float[COUNT];    // yapısal dayanım
    public static final float[] V_LOSS = new float[COUNT];         // dikey aktarımda kayıp (ağırlık)
    public static final float[] H_LOSS = new float[COUNT];         // yatay aktarımda kayıp (konsol)
    public static final float[] WEIGHT = new float[COUNT];         // kg
    public static final int[] COLOR = new int[COUNT];              // ARGB ortalama renk (harita/parçacık)

    private static void def(int id, String name, int shape, int top, int side, int bottom, boolean solid, boolean opaque,
                            float hard, int mat, int drop, float sup, float vl, float hl, float w, int color) {
        NAME[id] = name; SHAPE[id] = shape; TILE_TOP[id] = top; TILE_SIDE[id] = side; TILE_BOTTOM[id] = bottom;
        SOLID[id] = solid; OPAQUE[id] = opaque; HARDNESS[id] = hard; MATERIAL[id] = mat; DROP[id] = drop;
        MAX_SUPPORT[id] = sup; V_LOSS[id] = vl; H_LOSS[id] = hl; WEIGHT[id] = w; COLOR[id] = color;
    }

    static {
        for (int i = 0; i < COUNT; i++) { SHAPE[i] = S_NONE; NAME[i] = "?"; DROP[i] = 0; }
        NAME[AIR] = "Hava";
        def(GRASS, "Çimenli Toprak", S_CUBE, T_GRASS_TOP, T_GRASS_SIDE, T_DIRT, true, true, 0.6f, M_EARTH, Items.TOPRAK, 3, 1, 3, 1500, 0xff5f9a3c);
        def(DIRT, "Toprak", S_CUBE, T_DIRT, T_DIRT, T_DIRT, true, true, 0.5f, M_EARTH, Items.TOPRAK, 3, 1, 3, 1500, 0xff7a5638);
        def(CLAY, "Kil", S_CUBE, T_CLAY, T_CLAY, T_CLAY, true, true, 0.7f, M_CLAY, Items.KIL, 3, 1, 3, 1700, 0xff9aa0a8);
        def(SAND, "Kum", S_CUBE, T_SAND, T_SAND, T_SAND, true, true, 0.4f, M_SAND, Items.KUM, 1.5f, 1, 3, 1600, 0xffd9c58c);
        def(STONE, "Taş", S_CUBE, T_STONE_TOP, T_STONE, T_STONE, true, true, 2.5f, M_STONE, Items.TAS, 8, 0.25f, 2.2f, 2600, 0xff8c8c8c);
        def(LOG, "Ağaç Gövdesi", S_CUBE, T_LOG_TOP, T_LOG_SIDE, T_LOG_TOP, true, true, 1.8f, M_WOOD, Items.ODUN, 8, 0.3f, 1.2f, 600, 0xff6b4a2b);
        def(LEAVES, "Yaprak", S_CUBE, T_LEAVES, T_LEAVES, T_LEAVES, true, false, 0.2f, M_LEAF, 0, 3, 0.5f, 1, 80, 0xff3f7d2c);
        def(WATER, "Su", S_LIQUID, T_WATER, T_WATER, T_WATER, false, false, 999, M_SAND, 0, 0, 0, 0, 1000, 0xff3a78b8);
        def(BEDROCK, "Ana Kaya", S_CUBE, T_BEDROCK, T_BEDROCK, T_BEDROCK, true, true, 9999, M_STONE, 0, 99, 0, 0, 3000, 0xff3a3a3a);
        def(FLOWER_R, "Gelincik", S_CROSS, T_FLOWER_R, T_FLOWER_R, T_FLOWER_R, false, false, 0.05f, M_PLANT, 0, 0, 0, 0, 1, 0xffd23a2a);
        def(FLOWER_Y, "Papatya", S_CROSS, T_FLOWER_Y, T_FLOWER_Y, T_FLOWER_Y, false, false, 0.05f, M_PLANT, 0, 0, 0, 0, 1, 0xffe8d04a);
        def(TALLGRASS, "Uzun Çimen", S_CROSS, T_TALLGRASS, T_TALLGRASS, T_TALLGRASS, false, false, 0.05f, M_PLANT, 0, 0, 0, 0, 1, 0xff6aa646);
        def(GRAVEL, "Çakıl Yol", S_CUBE, T_GRAVEL, T_DIRT, T_DIRT, true, true, 0.6f, M_SAND, Items.TAS, 3, 1, 3, 1800, 0xff9a8f80);

        def(KERPIC, "Kerpiç", S_CUBE, T_KERPIC, T_KERPIC, T_KERPIC, true, true, 1.2f, M_BRICK, Items.KERPIC, 6, 0.45f, 2.0f, 1500, 0xffb89a6c);
        def(KURU_TUGLA, "Kurutulmuş Tuğla", S_CUBE, T_KURU_TUGLA, T_KURU_TUGLA, T_KURU_TUGLA, true, true, 1.3f, M_BRICK, Items.KURU_TUGLA, 7, 0.35f, 1.8f, 1600, 0xffc8b49a);
        def(PISMIS_TUGLA, "Pişmiş Tuğla", S_CUBE, T_PISMIS, T_PISMIS, T_PISMIS, true, true, 1.8f, M_BRICK, Items.PISMIS_TUGLA, 11, 0.2f, 1.5f, 1800, 0xffa8482e);
        def(TAS_BLOK, "Taş Blok", S_CUBE, T_TAS_BLOK, T_TAS_BLOK, T_TAS_BLOK, true, true, 2.4f, M_STONE, Items.TAS_BLOK, 10, 0.2f, 2.0f, 2400, 0xff9b978f);
        def(BETON, "Beton", S_CUBE, T_BETON, T_BETON, T_BETON, true, true, 3.5f, M_CONCRETE, Items.BETON, 15, 0.1f, 1.0f, 2300, 0xffa9a9a4);
        def(AHSAP, "Ahşap", S_CUBE, T_AHSAP, T_AHSAP, T_AHSAP, true, true, 1.2f, M_WOOD, Items.AHSAP, 8, 0.25f, 1.0f, 500, 0xffb4864e);
        def(CAM, "Cam", S_CUBE, T_CAM, T_CAM, T_CAM, true, false, 0.4f, M_GLASS, Items.CAM, 2.5f, 0.5f, 2.5f, 250, 0xffbfe3ee);
        def(DEKOR_TAS, "Dekoratif Taş", S_CUBE, T_DEKOR, T_DEKOR, T_DEKOR, true, true, 2.4f, M_STONE, Items.DEKOR_TAS, 10, 0.2f, 2.0f, 2300, 0xffd8d0bd);
        def(RENKLI_TUGLA, "Renkli Tuğla", S_CUBE, T_RENKLI, T_RENKLI, T_RENKLI, true, true, 1.8f, M_BRICK, Items.RENKLI_TUGLA, 11, 0.2f, 1.5f, 1800, 0xffe0b84a);
        def(CATI, "Kiremit Çatı", S_ROOF, T_CATI, T_CATI, T_AHSAP, true, false, 1.0f, M_BRICK, Items.CATI, 5, 0.3f, 1.4f, 700, 0xffb5502f);
        def(MERDIVEN, "Merdiven", S_STAIRS, T_AHSAP, T_AHSAP, T_AHSAP, true, false, 1.2f, M_WOOD, Items.MERDIVEN, 6, 0.3f, 1.2f, 350, 0xffb4864e);
        def(KAPI, "Kapı", S_DOOR, T_KAPI, T_KAPI, T_KAPI, true, false, 1.0f, M_WOOD, Items.KAPI, 3, 0.5f, 2, 120, 0xff8a5a32);
        def(PENCERE, "Pencere", S_PANE, T_PENCERE, T_PENCERE, T_PENCERE, true, false, 0.5f, M_GLASS, Items.PENCERE, 3, 0.5f, 2, 90, 0xffcfe6ef);
        def(CIT, "Çit", S_FENCE, T_CIT, T_CIT, T_CIT, true, false, 0.8f, M_WOOD, Items.CIT, 4, 0.5f, 1.5f, 80, 0xff9a7246);
        def(SUTUN, "Sütun", S_COLUMN, T_SUTUN, T_SUTUN, T_SUTUN, true, false, 2.5f, M_STONE, Items.SUTUN, 14, 0.08f, 3.0f, 1600, 0xffe3ddcf);
        def(BETON_BLOK, "Beton Blok", S_CUBE, T_BETON_BLOK, T_BETON_BLOK, T_BETON_BLOK, true, true, 3.0f, M_CONCRETE, Items.BETON_BLOK, 13, 0.12f, 1.3f, 2000, 0xff8f9396);
        def(DOSEME, "Döşeme", S_SLAB, T_AHSAP, T_AHSAP, T_AHSAP, true, false, 1.0f, M_WOOD, Items.DOSEME, 7, 0.2f, 0.8f, 250, 0xffb4864e);
        def(DEPO, "Depo Sandığı", S_CUBE, T_DEPO_TOP, T_DEPO, T_DEPO, true, true, 1.0f, M_WOOD, Items.DEPO, 5, 0.4f, 1.5f, 300, 0xff9c7444);

        REPLACEABLE[FLOWER_R] = REPLACEABLE[FLOWER_Y] = REPLACEABLE[TALLGRASS] = REPLACEABLE[WATER] = true;
        ROTATABLE[CATI] = ROTATABLE[MERDIVEN] = ROTATABLE[KAPI] = ROTATABLE[PENCERE] = true;
    }

    public static boolean isBuilding(int id) { return id >= KERPIC && id < COUNT && SHAPE[id] != S_NONE; }
    public static boolean isPlant(int id) { return SHAPE[id] == S_CROSS; }
    public static boolean isTargetable(int id) { return id != AIR && id != WATER; }
    /** Ses ve parçacık için malzeme adı. */
    public static boolean isEarthy(int id) { int m = MATERIAL[id]; return m == M_EARTH || m == M_SAND || m == M_CLAY; }
}
