package dev.sableprops.mixin;

import net.mcreator.portalmodmod.block.PanelAnimationMode;
import net.mcreator.portalmodmod.block.PanelDeployDirection;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelExtendPusher", remap = false)
abstract class PanelExtendPusherMixin {
    @Inject(method = "carry", at = @At("HEAD"), cancellable = true)
    private static void sableprops$usePanelSweep(World world, BlockPos pos, BlockState state, PanelAnimationMode mode,
        PanelDeployDirection direction, double from, double to, CallbackInfo info) {
        info.cancel();
    }
}
