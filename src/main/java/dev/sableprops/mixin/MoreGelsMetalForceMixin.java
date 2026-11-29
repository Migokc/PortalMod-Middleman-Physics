package dev.sableprops.mixin;

import dev.sableprops.PropSimulation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "net.moregels.common.MetalForceHandler", remap = false)
abstract class MoreGelsMetalForceMixin {
    @Shadow
    private static Vector3d wobbleOf(LivingEntity entity, Vector3d pull) {
        throw new AssertionError();
    }

    // The wobble is meant to keep non-simulated entities from locking rigidly
    // to a gel face; simulated props have their own contacts and should rest.
    @Redirect(method = "onLivingUpdate", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/moregels/common/MetalForceHandler;wobbleOf(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/util/math/vector/Vector3d;)Lnet/minecraft/util/math/vector/Vector3d;"))
    private static Vector3d sableprops$noWobble(LivingEntity entity, Vector3d pull) {
        return entity instanceof TestElementEntity ? Vector3d.field_186680_a : wobbleOf(entity, pull);
    }

    // Gel-block attraction pulls the entity's center toward each face point,
    // so a body overshoots and jitters against the surface. For simulated
    // props, recompute the pull per face and fade it out as the near face
    // meets the gel.
    @Redirect(method = "onLivingUpdate", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/moregels/common/MetalForceHandler;pullOn(Lnet/minecraft/world/World;Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/AxisAlignedBB;Lnet/portalmod/common/sorted/portal/PortalEntity;)Lnet/minecraft/util/math/vector/Vector3d;"))
    private static Vector3d sableprops$faceAwarePull(World world, Vector3d center, AxisAlignedBB box,
        PortalEntity beyond, @Coerce Object context) {
        LivingEntity entity = dev.sableprops.MoreGelsMetal.contextEntity(context);
        if (!(entity instanceof TestElementEntity) || !dev.sableprops.PhysicsProps.active(entity)) {
            return dev.sableprops.MoreGelsMetal.nativePull(entity, world, center, box, beyond);
        }
        Vector3d pull = PropSimulation.faceAwareMetalPull(entity, box);
        return pull == null ? dev.sableprops.MoreGelsMetal.nativePull(entity, world, center, box, beyond).func_186678_a(dev.sableprops.MoreGelsMetal.PULL_SCALE)
            : pull;
    }

    @Redirect(method = "onLivingUpdate", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/moregels/common/MetalForceHandler;pullOn(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/util/math/AxisAlignedBB;)Lnet/minecraft/util/math/vector/Vector3d;"))
    private static Vector3d sableprops$previousFaceAwarePull(LivingEntity entity, AxisAlignedBB box) {
        boolean active = entity instanceof TestElementEntity && dev.sableprops.PhysicsProps.active(entity);
        Vector3d pull = active ? PropSimulation.faceAwareMetalPull(entity, box) : null;
        if (pull != null) return pull;
        Vector3d nativePull = dev.sableprops.MoreGelsMetal.nativePull(entity, entity.field_70170_p,
            entity.func_213303_ch().func_72441_c(0, entity.func_213302_cg() * .5, 0), box, null);
        return active ? nativePull.func_186678_a(dev.sableprops.MoreGelsMetal.PULL_SCALE) : nativePull;
    }

    // Attraction gel steers metal entities through delta movement, which the
    // simulation overwrites every tick. Give the pull to the body directly so
    // it acts like the magnet it is meant to be.
    @Redirect(method = "onLivingUpdate", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private static void sableprops$pushBodyFromBlock(LivingEntity entity, Vector3d velocity) {
        if (!(entity instanceof TestElementEntity)
            || !PropSimulation.applyBodyVelocity((TestElementEntity) entity, velocity)) {
            entity.func_213317_d(velocity);
        }
    }

    @Redirect(method = "pullAround", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private static void sableprops$pushBodyFromCoat(LivingEntity entity, Vector3d velocity,
        LivingEntity source, boolean attract) {
        if (!(entity instanceof TestElementEntity)
            || !PropSimulation.applyCoatPull((TestElementEntity) entity, velocity, source)) {
            entity.func_213317_d(velocity);
        }
    }
}
