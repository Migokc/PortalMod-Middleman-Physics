package dev.sableprops.mixin;

import dev.sableprops.PanelGelPortals;
import net.mcreator.portalmodmod.block.SlantedPlate;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.AbsorbableLeanings", remap = false)
abstract class LeaningGelPortalsMixin {
    @Inject(method = "isPortalable", at = @At("HEAD"), cancellable = true)
    private static void sableprops$conversionSurface(World world, SlantedPlate plate, CallbackInfoReturnable<Boolean> info) {
        if (PanelGelPortals.Panels.convertsBoard(world, plate)) {
            info.setReturnValue(true);
        }
    }
}
