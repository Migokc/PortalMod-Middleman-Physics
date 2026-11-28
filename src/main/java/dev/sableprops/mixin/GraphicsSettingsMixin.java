package dev.sableprops.mixin;

import dev.sableprops.client.GraphicsPolicy;
import net.minecraft.client.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameSettings.class, remap = false)
abstract class GraphicsSettingsMixin {
    @Inject(method = "func_74300_a", at = @At("RETURN"))
    private void sableprops$loadSafeGraphics(CallbackInfo info) { GraphicsPolicy.sanitize((GameSettings) (Object) this); }
    @Inject(method = "func_74303_b", at = @At("HEAD"))
    private void sableprops$saveSafeGraphics(CallbackInfo info) { GraphicsPolicy.sanitize((GameSettings) (Object) this); }
}
