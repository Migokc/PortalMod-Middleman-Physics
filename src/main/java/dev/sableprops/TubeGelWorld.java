package dev.sableprops;

import net.minecraft.world.World;

public interface TubeGelWorld {
    World sableprops$world();

    ThreadLocal<PanelGel.Hit> PANEL_IMPACT = new ThreadLocal<>();
}
