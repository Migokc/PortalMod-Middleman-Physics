package dev.sableprops.mixin;

import dev.sableprops.MovingCoatings;
import net.minecraft.block.Block;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.moregels.common.coat.CoatSurfaces",remap=false)
abstract class MoreGelsSizeSurfaceMixin {
    @Inject(method="touching",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$transformedGelEffects(LivingEntity entity,Block gel,CallbackInfoReturnable<Boolean> info) {
        if(MovingCoatings.touching(entity,gel)) info.setReturnValue(true);
    }
}
