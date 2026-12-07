package com.brickforge.game.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Satın alınan kalıcı geliştirmeler. Her biri oyunda gerçek bir etkiye sahiptir. */
public final class Upgrades {
    public boolean betterShovel, betterPick, heavyHammer, bigBarrow, autoMixer;
    public boolean recipeMortar, recipeRoof, recipeGlass, recipeDecor, recipeColor, recipeConcrete;
    public int machines;

    public void write(DataOutputStream o) throws IOException {
        boolean[] f = {betterShovel, betterPick, heavyHammer, bigBarrow, autoMixer, recipeMortar, recipeRoof, recipeGlass, recipeDecor, recipeColor, recipeConcrete};
        o.writeInt(f.length);
        for (boolean b : f) o.writeBoolean(b);
        o.writeInt(machines);
    }

    public void read(DataInputStream in) throws IOException {
        int n = in.readInt();
        boolean[] f = new boolean[Math.max(n, 11)];
        for (int i = 0; i < n; i++) f[i] = in.readBoolean();
        betterShovel = f[0]; betterPick = f[1]; heavyHammer = f[2]; bigBarrow = f[3]; autoMixer = f[4];
        recipeMortar = f[5]; recipeRoof = f[6]; recipeGlass = f[7]; recipeDecor = f[8]; recipeColor = f[9]; recipeConcrete = f[10];
        machines = in.readInt();
    }
}
