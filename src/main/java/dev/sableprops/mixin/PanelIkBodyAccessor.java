package dev.sableprops.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelIkMotion$Body", remap = false)
public interface PanelIkBodyAccessor {
    @Accessor("weight")
    double sableprops$weight();
}
