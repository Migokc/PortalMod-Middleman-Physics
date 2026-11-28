package dev.sableprops.mixin;

import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = EntityRenderer.class, remap = false)
abstract class PropCullingMixin {
    @Redirect(method = "func_225626_a_", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_184177_bl()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB sableprops$cullPhysicalBody(Entity entity) {
        return PropRendering.bounds(entity, 1, entity.func_184177_bl());
    }
}
