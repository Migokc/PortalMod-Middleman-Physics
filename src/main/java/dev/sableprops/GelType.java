package dev.sableprops;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.portalmod.common.sorted.gel.PropulsionGelBlock;
import net.portalmod.common.sorted.gel.RepulsionGelBlock;

public enum GelType {
    NONE,
    PROPULSION,
    REPULSION,
    FRICTIONLESS;

    private static final ResourceLocation ADDITIONS_FRICTIONLESS = new ResourceLocation("portalmodadditions", "frictionless_gel");

    /** The canonical colour our own coating uses for this gel, as the tube paints it. */
    public int rgb() {
        // Canonical tube colours, kept here so coatings also work without the tube add-on.
        return this == PROPULSION ? 0xff7a1a : this == REPULSION ? 0x2a8cff : 0xffffff;
    }

    public static GelType surface(Block block) {
        if (block instanceof PropulsionGelBlock) {
            return PROPULSION;
        }
        if (block != null && ADDITIONS_FRICTIONLESS.equals(block.getRegistryName())) {
            return FRICTIONLESS;
        }
        return block instanceof RepulsionGelBlock ? REPULSION : NONE;
    }

    static GelType decode(int id) {
        return id == 1 ? PROPULSION : id == 2 ? REPULSION : id == 3 ? FRICTIONLESS : NONE;
    }
}
