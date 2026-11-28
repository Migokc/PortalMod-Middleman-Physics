package dev.sableprops.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.entity.PanelLinkedBlockEntity", remap = false)
abstract class PanelLinkedCollisionMixin {
    @Inject(method = "func_241845_aY", at = @At("HEAD"), cancellable = true)
    private void sableprops$useLinkedBlockShape(CallbackInfoReturnable<Boolean> info) {
        info.setReturnValue(false);
    }
}
