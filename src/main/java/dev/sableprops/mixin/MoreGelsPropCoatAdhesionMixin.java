package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import dev.sableprops.MoreGelsAdhesion;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.moregels.common.coat.CoatBehaviours",remap=false)
abstract class MoreGelsPropCoatAdhesionMixin {
    @Inject(method="stick",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$physicalCoat(LivingEntity entity,@Coerce Object motion,CallbackInfo info) {
        if(PhysicsProps.active(entity)) {MoreGelsAdhesion.releaseNative(entity);info.cancel();}
    }
}
