package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.client.SculptureShadows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.util.math.vector.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderer.class, remap = false)
abstract class SculptureShadowPassMixin {
    @Inject(method = "func_184376_a", at = @At("HEAD"))
    private void sableprops$changedShadowGeometry(net.minecraft.world.IBlockReader reader, net.minecraft.util.math.BlockPos pos,
        net.minecraft.block.BlockState before, net.minecraft.block.BlockState after, int flags, CallbackInfo info) {
        if (before != after && reader instanceof net.minecraft.world.World)
            SculptureShadows.invalidate((net.minecraft.world.World)reader,pos);
    }
    @Inject(method = "func_228426_a_", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/renderer/Atlases;func_228785_j_()Lnet/minecraft/client/renderer/RenderType;"))
    private void sableprops$shadowsBeforeTransparency(MatrixStack stack, float partial, long time, boolean outline,
        ActiveRenderInfo camera, GameRenderer renderer, LightTexture light, Matrix4f projection, CallbackInfo info) {
        SculptureShadows.renderScene(Minecraft.func_71410_x().field_71441_e, partial, camera.func_216785_c(), stack);
    }
}
