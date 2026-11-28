package dev.sableprops.mixin;

import dev.sableprops.PanelGelPortals;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"net.mcreator.portalmodmod.block.PanelBlock", "net.mcreator.portalmodmod.block.TallPanelBlock"}, remap = false)
abstract class PanelGelPortalabilityMixin {
    @Inject(method = "isPlatePortalable", at = @At("HEAD"), cancellable = true)
    private void sableprops$conversionSurface(World world, BlockPos pos, Direction face, int index, CallbackInfoReturnable<Boolean> info) {
        if (PanelGelPortals.Panels.converts(world, pos, face, index)) {
            info.setReturnValue(true);
        }
    }
}
