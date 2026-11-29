package dev.sableprops.mixin;

import dev.sableprops.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"net.moregels.common.coat.CoatBehaviours","ua.axolotl.portalmodadditions.core.event.EntityGelPhysicsHandler"},remap=false)
abstract class NativeCoatBounceMixin {
    @Inject(method="bounce",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$nativeMoreGelsBounce(LivingEntity entity,@Coerce Object motion,CallbackInfo info) {
        if(PhysicsProps.active(entity)&&MoreGelsCoat.physics(entity,((PropAccess)entity).sableprops$coating().gel)==GelType.REPULSION
            || VanillaPropGels.owns(entity,GelType.REPULSION)) info.cancel();
    }
    @Inject(method="handleBlueGelPhysics",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$nativeAdditionsBounce(Entity entity,CallbackInfo info) {
        if(PhysicsProps.active(entity)||VanillaPropGels.owns(entity,GelType.REPULSION)) info.cancel();
    }
}
