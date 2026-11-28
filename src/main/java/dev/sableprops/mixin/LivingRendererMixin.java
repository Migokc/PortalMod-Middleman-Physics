package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropPose;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.entity.LivingRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingRenderer.class, remap = false)
abstract class LivingRendererMixin {
    @Inject(method = "func_225621_a_", at = @At("HEAD"), cancellable = true)
    private void sableprops$rotateProp(LivingEntity entity, MatrixStack matrix, float age, float yaw,
        float partialTick, CallbackInfo info) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        if (pose != null) {
            PropRendering.rotate(entity, matrix, pose.rotation, partialTick);
            info.cancel();
        }
    }
}
