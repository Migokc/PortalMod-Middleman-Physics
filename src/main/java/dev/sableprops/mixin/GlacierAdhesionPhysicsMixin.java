package dev.sableprops.mixin;

import dev.sableprops.GlacierPhysics;
import dev.sableprops.PhysicsProps;
import net.portalmod.common.sorted.cube.Cube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.glacier.event.CubeAdhesionGelHandler",remap=false)
abstract class GlacierAdhesionPhysicsMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$nativeBodyOwnsAdhesion(Cube cube,CallbackInfo info) {
        if(PhysicsProps.active(cube)) {GlacierPhysics.releaseAdhesion(cube);info.cancel();}
    }
}
