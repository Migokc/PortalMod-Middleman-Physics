package dev.sableprops.mixin;

import dev.sableprops.SculptureRider;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientPlayerEntity.class, remap = false)
abstract class SculptureRiderMixin implements SculptureRider {
    @Unique private float sableprops$sculptureYaw;

    @Override
    public void sableprops$addSculptureYaw(float yaw) {
        sableprops$sculptureYaw += yaw;
    }

    @Inject(method = "func_70071_h_", at = @At("HEAD"))
    private void sableprops$beginYawTick(CallbackInfo info) {
        sableprops$sculptureYaw = 0;
    }

    @Inject(method = "func_195046_g", at = @At("RETURN"), cancellable = true)
    private void sableprops$interpolateSculptureYaw(float partialTick, CallbackInfoReturnable<Float> result) {
        if (sableprops$sculptureYaw != 0 && partialTick < 1) {
            // The local player returns live yaw so mouse input stays immediate.
            // Interpolate only the portion applied by the platform this tick.
            result.setReturnValue(result.getReturnValueF() - sableprops$sculptureYaw * (1 - partialTick));
        }
    }
}
