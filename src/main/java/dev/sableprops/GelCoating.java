package dev.sableprops;

import net.minecraft.nbt.CompoundNBT;

public final class GelCoating {
    public static final GelCoating EMPTY = new GelCoating(GelType.NONE, 0, 0);

    public final GelType gel;
    public final int rgb;
    public final long seed;

    public GelCoating(GelType gel, int rgb, long seed) {
        this.gel = gel;
        this.rgb = rgb & 0xffffff;
        this.seed = seed;
    }

    public CompoundNBT encode() {
        CompoundNBT data = new CompoundNBT();
        data.func_74768_a("Type", gel.ordinal());
        data.func_74768_a("Color", rgb);
        data.func_74772_a("Seed", seed);
        return data;
    }

    public static GelCoating decode(CompoundNBT data) {
        GelType gel = GelType.decode(data.func_74762_e("Type"));
        return gel == GelType.NONE ? EMPTY : new GelCoating(gel, data.func_74762_e("Color"), data.func_74763_f("Seed"));
    }
}
