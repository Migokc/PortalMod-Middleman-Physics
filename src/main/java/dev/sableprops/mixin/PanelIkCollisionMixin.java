package dev.sableprops.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelIkColliders", remap = false)
abstract class PanelIkCollisionMixin {
    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static boolean sableprops$replaceEndpointCollider(boolean deployed) {
        return false;
    }
}
