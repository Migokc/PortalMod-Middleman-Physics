package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropAccess;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.moregels.client.GelCoatLayer", remap = false)
abstract class MoreGelsCoatLayerMixin {
    // Props draw More Gels coats through the prop-skin recolor instead, so the
    // generic gel-sheet layer must not double the coat.
    @Inject(method = "func_225628_a_", at = @At("HEAD"), cancellable = true, require = 0)
    private void sableprops$skipNativeCoat(MatrixStack matrix, IRenderTypeBuffer buffers, int light,
        Entity entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
        float netHeadYaw, float headPitch, CallbackInfo info) {
        if (entity instanceof PropAccess && dev.sableprops.PhysicsProps.supports(entity)) {
            info.cancel();
        }
    }
}
