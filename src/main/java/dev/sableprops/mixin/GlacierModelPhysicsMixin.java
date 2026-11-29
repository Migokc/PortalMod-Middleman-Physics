package dev.sableprops.mixin;

import dev.sableprops.GlacierPhysics;
import dev.sableprops.PhysicsProps;
import net.portalmod.common.sorted.cube.Cube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.glacier.collision.ModelCubeCollisionProfiles",remap=false)
abstract class GlacierModelPhysicsMixin {
    @Inject(method="getProfile",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$singleCubeSolver(Cube cube,CallbackInfoReturnable<Object> info) {
        if(!GlacierPhysics.readingProfile()&&PhysicsProps.active(cube)) info.setReturnValue(null);
    }
}
