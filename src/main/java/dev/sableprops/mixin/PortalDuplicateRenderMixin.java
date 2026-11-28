package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropPortals;
import dev.sableprops.PropPose;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.portal.DuplicateEntityRenderer;
import net.portalmod.common.sorted.portal.PortalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DuplicateEntityRenderer.class, remap = false)
abstract class PortalDuplicateRenderMixin {
    @Redirect(method = "renderDuplicateEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_174813_aQ()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private static AxisAlignedBB sableprops$findPortalsAtProp(Entity entity, Entity rendered, double x, double y,
        double z, float partialTick, MatrixStack stack, ClippingHelper clipping) {
        return PropRendering.bounds(entity, partialTick, entity.func_174813_aQ());
    }

    @Redirect(method = "renderDuplicateEntity", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalEntity;isEntityAlignedToPortal(Lnet/minecraft/entity/Entity;)Z"))
    private static boolean sableprops$alignPropWithPortal(PortalEntity portal, Entity entity, Entity rendered,
        double x, double y, double z, float partialTick, MatrixStack stack, ClippingHelper clipping) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        if (pose == null) {
            return portal.isEntityAlignedToPortal(entity);
        }
        Vector3d pivot = PropRendering.feet(entity, pose, partialTick).func_72441_c(0, entity.func_213302_cg() * 0.5, 0);
        return PropPortals.aligned(portal, pivot);
    }
}
