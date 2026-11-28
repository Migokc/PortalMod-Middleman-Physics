package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PropPose;
import dev.sableprops.client.PropRendering;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.util.math.BlockPos;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.entities.TestElementEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TestElementEntityRenderer.class, remap = false)
abstract class TestElementLightMixin {
    @Redirect(method = "render(Lnet/portalmod/common/entities/TestElementEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V",
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/entities/TestElementEntity;func_233580_cy_()Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos sableprops$sampleAboveFloor(TestElementEntity prop, TestElementEntity entity, float yaw,
        float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int packedLight) {
        PropPose pose = PropRendering.pose(prop, partialTick);
        return pose == null ? prop.func_233580_cy_() : new BlockPos(PropRendering.lightProbe(prop, pose, partialTick));
    }
}
