package dev.sableprops.gametest.mixin;

import net.minecraft.client.MouseHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Never capture or move the desktop pointer from this automated client. */
@Mixin(value = MouseHelper.class, remap = false)
abstract class BackgroundMouseMixin {
    @Inject(method = {"func_198034_i", "func_198032_j"}, at = @At("HEAD"), cancellable = true)
    private void noGrab(CallbackInfo info) { info.cancel(); }
}
