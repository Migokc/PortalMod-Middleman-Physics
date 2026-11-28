package dev.sableprops.mixin;

import dev.sableprops.PropPose;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = EntityRenderer.class, remap = false)
abstract class PropLightMixin {
    @Redirect(method = "func_229100_c_", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_241842_k(F)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$lightFromBody(Entity entity, float partialTick) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        return pose == null ? entity.func_241842_k(partialTick) : PropRendering.lightProbe(entity, pose, partialTick);
    }
}
