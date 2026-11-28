package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraftforge.event.entity.living.LivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"net.moregels.common.gravity.GravityBody", "net.moregels.common.gravity.GravityPull"}, remap = false)
abstract class MoreGelsGravityMixin {
    @Inject(method = "tilt", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$keepEntityAnchor(Entity entity, CallbackInfoReturnable<Direction> info) {
        if (PhysicsProps.active(entity)) {
            info.setReturnValue(Direction.DOWN);
        }
    }

    @Inject(method = "onLivingUpdate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$avoidDoubleGravity(LivingEvent.LivingUpdateEvent event, CallbackInfo info) {
        if (PhysicsProps.active(event.getEntityLiving())) {
            info.cancel();
        }
    }
}
