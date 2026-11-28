package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import dev.sableprops.PropGravity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.portalmod.common.sorted.cube.glacier.GravityChangingCube", remap = false)
abstract class GlacierPropGravityMixin implements PropGravity.Directed {
    @Shadow public abstract Direction getGravityDirection();

    @Override
    public Direction sableprops$gravityDirection() {
        return getGravityDirection();
    }

    @Redirect(method = "func_70071_h_", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/cube/glacier/GravityChangingCube;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"), require = 0)
    private void sableprops$useBodyGravity(@Coerce Entity cube, Vector3d motion) {
        if (!PhysicsProps.active(cube)) {
            cube.func_213317_d(motion);
        }
    }
}
