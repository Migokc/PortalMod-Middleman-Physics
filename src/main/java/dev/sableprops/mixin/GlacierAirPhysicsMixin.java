package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.portalmod.common.sorted.cube.glacier.AirCube",remap=false)
abstract class GlacierAirPhysicsMixin {
    @Inject(method="func_213352_e",at=@At("HEAD"),cancellable=true,require=0)
    private void sableprops$nativeBodyOwnsDrag(Vector3d input,CallbackInfo info) {
        if(PhysicsProps.active((Entity)(Object)this)) info.cancel();
    }
}
