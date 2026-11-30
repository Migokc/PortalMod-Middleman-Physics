package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.glacier.util.IcePickConfig",remap=false)
abstract class GlacierBuoyancyPhysicsMixin {
    @Inject(method="isBuoyant",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$nativeHullOwnsFloating(Entity entity,CallbackInfoReturnable<Boolean> info) {
        if(PhysicsProps.active(entity)) info.setReturnValue(false);
    }
}
