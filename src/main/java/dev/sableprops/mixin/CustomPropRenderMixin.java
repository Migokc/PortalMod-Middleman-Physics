package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropPose;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Quaternion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = {"net.mcreator.portalmodmod.client.renderer.CameraPropRenderer",
    "net.mcreator.portalmodmod.client.renderer.ChairRenderer"}, remap = false)
abstract class CustomPropRenderMixin {
    @Redirect(method = {"render(Lnet/mcreator/portalmodmod/entity/CameraPropEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V",
        "render(Lnet/mcreator/portalmodmod/entity/ChairEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V"},
        at = @At(value = "INVOKE", ordinal = 2, target = "Lcom/mojang/blaze3d/matrix/MatrixStack;func_227863_a_(Lnet/minecraft/util/math/vector/Quaternion;)V"))
    private void sableprops$rotateCustomModel(MatrixStack stack, Quaternion upright, @Coerce Entity prop, float yaw,
        float partialTick, MatrixStack original, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(prop, partialTick);
        if (pose == null) {
            stack.func_227863_a_(upright);
        } else {
            PropRendering.rotate(prop, stack, pose.rotation, partialTick);
        }
    }
}
