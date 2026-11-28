package dev.sableprops.mixin;

import dev.sableprops.client.PropGelTextures;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, remap = false)
abstract class GelRenderFrameMixin {
    @Inject(method = "func_195458_a", at = @At("HEAD"))
    private void sableprops$advanceTextureFrame(float partialTick, long time, boolean renderWorld, CallbackInfo info) {
        PropGelTextures.nextFrame();
        dev.sableprops.client.RenderViewCulling.reset();
    }
}
