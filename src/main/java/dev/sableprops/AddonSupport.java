package dev.sableprops;

import net.minecraftforge.fml.ModList;

public final class AddonSupport {
    private AddonSupport() {}

    public static boolean apertureProps() {
        return loaded("apertureprops");
    }

    public static boolean portalModMod() {
        return loaded("portalmod_mod");
    }

    static boolean loaded(String id) {
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded(id);
    }
}
