package dev.sableprops.mixin;

import dev.sableprops.client.GraphicsPolicy;
import net.minecraft.client.AbstractOption;
import net.minecraft.client.GameSettings;
import net.minecraft.client.settings.IteratableOption;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IteratableOption.class, remap = false)
abstract class GraphicsOptionMixin {
    @Inject(method = "func_216722_a", at = @At("HEAD"), cancellable = true)
    private void sableprops$safeGraphics(GameSettings settings, int amount, CallbackInfo info) {
        if ((Object) this == AbstractOption.field_216712_s) {
            GraphicsPolicy.cycle(settings, amount);
            info.cancel();
        }
    }

    @Inject(method = "func_238157_c_", at = @At("HEAD"), cancellable = true)
    private void sableprops$showUnavailableGraphics(GameSettings settings, CallbackInfoReturnable<ITextComponent> info) {
        if ((Object) this == AbstractOption.field_216712_s) info.setReturnValue(GraphicsPolicy.message(settings));
    }
}
