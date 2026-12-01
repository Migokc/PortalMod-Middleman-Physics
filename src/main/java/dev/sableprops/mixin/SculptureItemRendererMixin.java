package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.SculptureCube;
import dev.sableprops.client.SculptureCubeRenderer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.ItemStackTileEntityRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackTileEntityRenderer.class)
abstract class SculptureItemRendererMixin {
    @Inject(method = "func_239207_a_", at = @At("HEAD"), cancellable = true)
    private void sableprops$emissiveItemAxes(ItemStack stack, ItemCameraTransforms.TransformType transform,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light, int overlay, CallbackInfo info) {
        if (SculptureCube.held(stack)) {
            SculptureCubeRenderer.renderItem(matrix, buffers, light, overlay);
            info.cancel();
        }
    }
}
