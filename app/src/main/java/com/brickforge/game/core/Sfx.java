package com.brickforge.game.core;

/** Ses kimlikleri. Sesler SoundSynth ile cihazda üretilir (hazır ses dosyası yok). */
public final class Sfx {
    private Sfx() {}
    public static final int DIG = 0, SHOVEL = 1, MUD = 2, MOLD_LIFT = 3, BRICK_PLACE = 4, BRICK_BREAK = 5, STONE_BREAK = 6,
            WOOD_BREAK = 7, CONCRETE_BREAK = 8, GLASS_BREAK = 9, STEP = 10, POUR = 11, SPLASH = 12, PICKUP = 13, CLICK = 14,
            COIN = 15, QUEST = 16, HIT_STONE = 17, HAMMER = 18, THUD = 19, CARRY = 20, BIRD = 21, FIRE_LIGHT = 22, ERROR = 23,
            HIT_WOOD = 24, HIT_EARTH = 25, COMPACT = 26;
    public static final int ONESHOT_COUNT = 27;
    // döngüsel ortam sesleri
    public static final int L_WIND = 0, L_FIRE = 1, L_MACHINE = 2, L_ENGINE = 3, L_WATER = 4, L_RAIN = 5;
    public static final int LOOP_COUNT = 6;

    public static int breakSound(int block) {
        switch (Blocks.MATERIAL[block]) {
            case Blocks.M_WOOD: return WOOD_BREAK;
            case Blocks.M_STONE: return STONE_BREAK;
            case Blocks.M_CONCRETE: return CONCRETE_BREAK;
            case Blocks.M_GLASS: return GLASS_BREAK;
            case Blocks.M_BRICK: return BRICK_BREAK;
            case Blocks.M_PLANT: case Blocks.M_LEAF: return PICKUP;
            default: return DIG;
        }
    }

    public static int hitSound(int block) {
        switch (Blocks.MATERIAL[block]) {
            case Blocks.M_WOOD: return HIT_WOOD;
            case Blocks.M_STONE: case Blocks.M_CONCRETE: case Blocks.M_BRICK: return HIT_STONE;
            default: return HIT_EARTH;
        }
    }
}
