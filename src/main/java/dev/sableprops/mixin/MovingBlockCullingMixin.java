package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.client.RenderViewCulling;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityRendererDispatcher.class, remap = false)
abstract class MovingBlockCullingMixin {
    @Inject(method = "func_228850_a_", at = @At("HEAD"), cancellable = true)
    private void sableprops$cullMovedBounds(TileEntity tile, float partial, MatrixStack stack,
        IRenderTypeBuffer buffers, CallbackInfo info) {
        if (RenderViewCulling.managed(tile) && !RenderViewCulling.visible(tile, partial)) {
            info.cancel();
        }
    }
}
