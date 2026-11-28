package dev.sableprops;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

/** Registry based so conversion-gel add-ons remain optional on both sides. */
public final class GelPortalability {
    private GelPortalability() {}

    public static int conversion(Block block) {
        return block == null ? 0 : conversion(block.getRegistryName());
    }

    static int conversion(ResourceLocation id) {
        if (id == null) {
            return 0;
        }
        String mod = id.func_110624_b(), path = id.func_110623_a();
        if (("portalmod_mod".equals(mod) || "portalmodadditions".equals(mod)) && "conversion_gel".equals(path)) {
            return 1;
        }
        return "portalmod_mod".equals(mod) && "reverse_conversion_gel".equals(path) ? -1 : 0;
    }
}
