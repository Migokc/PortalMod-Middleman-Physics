package dev.sableprops.mixin;

import net.mcreator.portalmodmod.block.TubeGel;
import net.minecraft.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.TubeGelSplats", remap = false)
interface TubeGelBlockAccess {
    @Invoker("blockFor")
    static Block sableprops$blockFor(TubeGel.Colour colour) {
        throw new AssertionError();
    }
}
