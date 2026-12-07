package com.brickforge.game.core;

/** Atölye tezgahında üretilen tarifler. Bazıları mağazadan tarif satın alınınca açılır. */
public final class Crafting {
    private Crafting() {}

    public static final int U_NONE = 0, U_MORTAR = 1, U_ROOF = 2, U_GLASS = 3, U_DECOR = 4, U_COLOR = 5, U_CONCRETE = 6;

    public static final class Recipe {
        public final String name; public final int[] in; public final int out, outCount; public final float time; public final int unlock;
        Recipe(String name, int out, int outCount, float time, int unlock, int... in) {
            this.name = name; this.out = out; this.outCount = outCount; this.time = time; this.unlock = unlock; this.in = in;
        }
    }

    public static final Recipe[] ALL = {
            new Recipe("Ahşap Blok", Items.AHSAP, 2, 1.2f, U_NONE, Items.ODUN, 1),
            new Recipe("Taş Blok", Items.TAS_BLOK, 1, 2.0f, U_NONE, Items.TAS, 2),
            new Recipe("Depo Sandığı", Items.DEPO, 1, 3.0f, U_NONE, Items.AHSAP, 6),
            new Recipe("Çit", Items.CIT, 3, 1.5f, U_NONE, Items.AHSAP, 2),
            new Recipe("Merdiven", Items.MERDIVEN, 2, 2.0f, U_NONE, Items.AHSAP, 3),
            new Recipe("Kapı", Items.KAPI, 1, 2.5f, U_NONE, Items.AHSAP, 4),
            new Recipe("Döşeme", Items.DOSEME, 4, 1.5f, U_NONE, Items.AHSAP, 2),
            new Recipe("Tuğla Fırını (kurulum)", Items.KIT_FIRIN, 1, 5.0f, U_NONE, Items.KURU_TUGLA, 16, Items.TAS, 8),
            new Recipe("Kurutma Rafı (kurulum)", Items.KIT_RAF, 1, 3.0f, U_NONE, Items.AHSAP, 6),
            new Recipe("Karıştırma Teknesi (kurulum)", Items.KIT_TEKNE, 1, 3.0f, U_NONE, Items.AHSAP, 5),
            new Recipe("Atölye Tezgahı (kurulum)", Items.KIT_TEZGAH, 1, 3.0f, U_NONE, Items.AHSAP, 8),
            new Recipe("Sütun", Items.SUTUN, 2, 3.0f, U_NONE, Items.TAS_BLOK, 3),
            new Recipe("Harç", Items.HARC, 3, 2.0f, U_MORTAR, Items.KUM, 2, Items.KIL, 1, Items.SU, 1),
            new Recipe("Kiremit Çatı", Items.CATI, 3, 2.5f, U_ROOF, Items.PISMIS_TUGLA, 2, Items.HARC, 1),
            new Recipe("Pencere", Items.PENCERE, 1, 2.5f, U_GLASS, Items.CAM, 1, Items.AHSAP, 2),
            new Recipe("Dekoratif Taş", Items.DEKOR_TAS, 2, 3.0f, U_DECOR, Items.TAS_BLOK, 2, Items.HARC, 1),
            new Recipe("Renkli Tuğla", Items.RENKLI_TUGLA, 2, 3.0f, U_COLOR, Items.PISMIS_TUGLA, 2, Items.KIL, 1, Items.HARC, 1),
    };

    public static boolean unlocked(Recipe r, Upgrades u) {
        switch (r.unlock) {
            case U_MORTAR: return u.recipeMortar;
            case U_ROOF: return u.recipeRoof;
            case U_GLASS: return u.recipeGlass;
            case U_DECOR: return u.recipeDecor;
            case U_COLOR: return u.recipeColor;
            case U_CONCRETE: return u.recipeConcrete;
            default: return true;
        }
    }

    public static boolean canCraft(Recipe r, Inventory inv) {
        for (int i = 0; i < r.in.length; i += 2) if (inv.total(r.in[i]) < r.in[i + 1]) return false;
        return true;
    }

    public static String inputs(Recipe r) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.in.length; i += 2) {
            if (sb.length() > 0) sb.append(" + ");
            sb.append(r.in[i + 1]).append(" ").append(Items.NAME[r.in[i]]);
        }
        return sb.toString();
    }
}
