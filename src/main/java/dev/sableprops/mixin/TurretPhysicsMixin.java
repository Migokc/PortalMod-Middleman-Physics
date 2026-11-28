package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import dev.sableprops.PropPose;
import dev.sableprops.PropSimulation;
import dev.sableprops.TurretAim;
import dev.sableprops.TurretPortalSight;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Pose;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.HitType;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.common.sorted.turret.TurretState;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.util.ModUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TurretEntity.class, remap = false)
abstract class TurretPhysicsMixin {
    @Inject(method = "setState", at = @At("HEAD"), cancellable = true)
    private void sableprops$physicalTip(TurretState requested, CallbackInfo info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        if (PhysicsProps.active(turret)) {
            if (turret.getState() == TurretState.FALLING && requested != TurretState.DEAD) {
                info.cancel();
                return;
            }
            if (requested == TurretState.FALLING) {
                if (turret.field_70170_p.field_72995_K) {
                    info.cancel();
                } else if (!PropSimulation.turretBurstActive(turret)) {
                    PropSimulation.requestTurretTip(turret);
                    info.cancel();
                }
            } else if (turret.getState() == TurretState.DEAD && requested == TurretState.LOST_TARGET && turret.isPickedUp()) {
                info.cancel();
            }
        }
    }

    @Redirect(method = "func_70071_h_", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretState;isStanding()Z"))
    private boolean sableprops$doNotTipFromSliding(TurretState state) {
        return state.isStanding() && !PhysicsProps.active((TurretEntity) (Object) this);
    }

    @Inject(method = {"animate", "updateTargetEntity", "shoot"}, at = @At("HEAD"), cancellable = true)
    private void sableprops$usePhysicalFallBurst(CallbackInfo info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        if (turret.getState() == TurretState.FALLING && PhysicsProps.active(turret)) {
            info.cancel();
        }
    }

    @Inject(method = "updateTargetEntity", at = @At("HEAD"), cancellable = true)
    private void sableprops$acquireThroughPortals(CallbackInfo info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose != null && turret.getState().isStanding()) {
            LivingEntity target = TurretPortalSight.acquire(turret, TurretAim.lens(turret, pose), TurretAim.forward(pose.rotation));
            if (target != null) {
                turret.targetAcquired(target);
            } else if (turret.targetEntity != null) {
                turret.targetLost();
            }
            info.cancel();
        }
    }

    @Inject(method = "turretView", at = @At("HEAD"), cancellable = true)
    private void sableprops$traceFromPhysicalLens(Entity target, CallbackInfoReturnable<HitType> info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose != null) {
            if (target == null || target.field_70170_p != turret.field_70170_p) {
                info.setReturnValue(HitType.SOLID);
                return;
            }
            Vector3d from = TurretAim.lens(turret, pose);
            TurretPortalSight.Aim aim = TurretPortalSight.aim(turret, from, TurretAim.forward(pose.rotation), TurretAim.target(target));
            info.setReturnValue(aim == null ? HitType.SOLID : aim.hit);
        }
    }

    @Inject(method = "shouldShoot", at = @At("HEAD"), cancellable = true)
    private void sableprops$keepShotsInsidePhysicalView(CallbackInfoReturnable<Boolean> info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose != null) {
            LivingEntity target = turret.targetEntity;
            if (target == null) {
                info.setReturnValue(false);
                return;
            }
            HitType hit = turret.turretView(target);
            info.setReturnValue(hit != HitType.SOLID && hit != HitType.TRANSPARENT);
        }
    }

    @Inject(method = "shoot", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;func_174824_e(F)Lnet/minecraft/util/math/vector/Vector3d;"),
        cancellable = true)
    private void sableprops$shootThroughPortals(CallbackInfo info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose == null || turret.targetEntity == null) {
            return;
        }
        LivingEntity target = turret.targetEntity;
        TurretPortalSight.Aim aim = TurretPortalSight.aim(turret, TurretAim.lens(turret, pose),
            TurretAim.forward(pose.rotation), TurretAim.target(target));
        if (aim == null || aim.segments.size() < 2) {
            return;
        }
        info.cancel();
        for (TurretPortalSight.Segment segment : aim.segments) {
            Entity blocker = TurretPortalSight.blockingProp(turret, segment);
            if (blocker != null) {
                blocker.func_184185_a(SoundInit.CUBE_HIT.get(), .75f, ModUtil.randomSlightSoundPitch());
                return;
            }
        }
        if (!turret.field_70170_p.field_72995_K && turret.field_70170_p.field_73012_v.nextFloat() < .6f && !target.func_184585_cz()) {
            target.field_70172_ad = 0;
            if (target.func_70097_a(TurretEntity.damageSource(turret), TurretEntity.BULLET_DAMAGE)) {
                TurretPortalSight.Segment exit = aim.segments.get(aim.segments.size() - 1);
                Vector3d direction = exit.from.func_178788_d(exit.to).func_72432_b();
                target.func_233627_a_(TurretEntity.BULLET_KNOCKBACK, direction.field_72450_a, direction.field_72449_c);
            }
        }
    }

    @Redirect(method = "shoot", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;func_174824_e(F)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$shootFromPhysicalLens(TurretEntity turret, float partialTick) {
        PropPose pose = TurretAim.pose(turret);
        return pose == null ? turret.func_174824_e(partialTick) : TurretAim.lens(turret, pose);
    }

    @Redirect(method = "shoot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/math/vector/Vector3d;func_178786_a(DDD)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$shootTowardTargetCenter(Vector3d eyes, double x, double y, double z) {
        TurretEntity turret = (TurretEntity) (Object) this;
        return PhysicsProps.active(turret) ? TurretAim.target(turret.targetEntity) : eyes.func_178786_a(x, y, z);
    }

    @Inject(method = "func_213305_a", at = @At("HEAD"), cancellable = true)
    private void sableprops$keepStandingDimensions(Pose pose, CallbackInfoReturnable<EntitySize> info) {
        if (PhysicsProps.supports((TurretEntity) (Object) this)) {
            info.setReturnValue(TurretEntity.DIMENSIONS);
        }
    }
}
