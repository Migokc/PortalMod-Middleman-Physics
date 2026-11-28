package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.client.RenderViewCulling;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.util.math.vector.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderer.class, remap = false)
abstract class RenderViewCullingMixin {
    @Inject(method = "func_228426_a_", at = @At("HEAD"))
    private void sableprops$beginView(MatrixStack stack, float partial, long time, boolean outline,
        ActiveRenderInfo camera, GameRenderer renderer, LightTexture light, Matrix4f projection, CallbackInfo info) {
        RenderViewCulling.push(stack.func_227866_c_().func_227870_a_(), projection, camera.func_216785_c());
        dev.sableprops.client.PortalViewProfiler.begin(RenderViewCulling.depth());
    }

    @Inject(method = "func_228426_a_", at = @At("RETURN"))
    private void sableprops$endView(MatrixStack stack, float partial, long time, boolean outline,
        ActiveRenderInfo camera, GameRenderer renderer, LightTexture light, Matrix4f projection, CallbackInfo info) {
        dev.sableprops.client.PortalViewProfiler.end(RenderViewCulling.depth());
        RenderViewCulling.pop();
    }
    @ModifyArg(method="func_228426_a_",index=0,at=@At(value="INVOKE",target="Lnet/minecraft/profiler/IProfiler;func_219895_b(Ljava/lang/String;)V"))
    private String sableprops$profileSection(String name) {return dev.sableprops.client.PortalViewProfiler.section(name);}
}
