package dev.sableprops.mixin;

import dev.sableprops.MovingCoatings;
import dev.sableprops.PropGravity;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.moregels.api.GelContext", remap = false)
abstract class MoreGelsContextMixin {
    @Shadow public abstract LivingEntity entity();

    @Inject(method = "standing", at = @At("HEAD"), cancellable = true)
    private void sableprops$standingOnMovingGel(CallbackInfoReturnable<BlockState> info) {
        BlockState state = MovingCoatings.underfoot(entity(), PropGravity.direction(entity()));
        if (state != null) {
            info.setReturnValue(state);
        }
    }
}
