package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropPose;
import dev.sableprops.Rotations;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.portalmod.common.sorted.cube.glacier.GravityChangingCubeRenderer", remap = false)
abstract class GlacierGravityFaceMixin {
    @Redirect(method = "render(Lnet/portalmod/common/sorted/cube/Cube;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V",
        at = @At(value = "INVOKE",
            target = "Lnet/glacier/client/GravityRenderCompat;worldToLocal(Lnet/minecraft/entity/Entity;FLnet/minecraft/util/math/vector/Vector3d;)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$gravityFace(Entity entity, float partial, Vector3d gravity, @Coerce Entity rendered,
        float yaw, float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(entity, partial);
        if (pose != null) {
            // Glacier's texture table applies yaw itself. Express the physical
            // gravity face in that yaw frame for both the base and glow layers.
            return Rotations.rotateBetween(pose.rotation, Rotations.upright(yaw), gravity);
        }
        return sableprops$vanillaLocal(entity, partial, gravity);
    }

    @Unique
    private static Vector3d sableprops$vanillaLocal(Entity entity, float partial, Vector3d gravity) {
        try {
            return (Vector3d) Class.forName("net.glacier.client.GravityRenderCompat")
                .getMethod("worldToLocal", Entity.class, float.class, Vector3d.class).invoke(null, entity, partial, gravity);
        } catch (ReflectiveOperationException unavailable) {
            return gravity;
        }
    }
}
