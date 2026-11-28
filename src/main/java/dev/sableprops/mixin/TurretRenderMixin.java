package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.datafixers.util.Pair;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropPose;
import dev.sableprops.Rotations;
import dev.sableprops.TurretAim;
import dev.sableprops.TurretPortalSight;
import dev.sableprops.client.PropRendering;
import dev.sableprops.client.TurretBeams;
import java.util.List;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.HitType;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.common.sorted.turret.TurretRenderer;
import net.portalmod.common.sorted.turret.TurretState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TurretRenderer.class, remap = false)
abstract class TurretRenderMixin {
    @Unique private static final String SABLEPROPS_RENDER = "render(Lnet/portalmod/common/sorted/turret/TurretEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V";

    @Redirect(method = SABLEPROPS_RENDER,
        slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/turret/TurretEntity;isFizzling()Z")),
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/turret/TurretState;isStanding()Z"))
    private boolean sableprops$skipAnimatedTip(TurretState state, TurretEntity turret, float yaw, float partialTick,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        return PhysicsProps.active(turret) || state.isStanding();
    }

    @Inject(method = SABLEPROPS_RENDER, at = @At("HEAD"))
    private void sableprops$aimModelInPhysicalFrame(TurretEntity turret, float yaw, float partialTick,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light, CallbackInfo info) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        if (pose != null) {
            Vector3d from = PropRendering.feet(turret, pose, partialTick).func_178787_e(
                TurretAim.lensOffset(turret.func_213302_cg() * 0.5, turret.func_70047_e(), pose.rotation));
            Vector3d forward = TurretAim.forward(pose.rotation);
            TurretPortalSight.Aim target = sableprops$laserAim(turret, from, forward, partialTick);
            Vector3d aim = target == null ? forward : target.apparent.func_178788_d(from);
            // The model expects its input in the legacy yaw frame. The beam writes the world direction after rendering it.
            turret.turretToTarget = Rotations.rotateBetween(pose.rotation, Rotations.upright(turret.field_70177_z), aim);
        }
    }

    @ModifyVariable(method = SABLEPROPS_RENDER, at = @At("STORE"), index = 19)
    private Vector3d sableprops$aimLaserThroughPortals(Vector3d original, TurretEntity turret, float yaw, float partialTick,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        if (pose == null) {
            return original;
        }
        Vector3d from = PropRendering.feet(turret, pose, partialTick).func_178787_e(
            TurretAim.lensOffset(turret.func_213302_cg() * .5, turret.func_70047_e(), pose.rotation));
        Vector3d forward = TurretAim.forward(pose.rotation);
        TurretPortalSight.Aim target = sableprops$laserAim(turret, from, forward, partialTick);
        return target == null ? from.func_178787_e(forward) : target.apparent;
    }

    @Redirect(method = SABLEPROPS_RENDER, at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;traceAsFarAsPossible(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;)Lcom/mojang/datafixers/util/Pair;"))
    private Pair<HitType, Vector3d> sableprops$renderPortalSegments(TurretEntity turret, Vector3d from, Vector3d to,
        TurretEntity rendered, float yaw, float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        if (pose == null) {
            return turret.traceAsFarAsPossible(from, to);
        }
        List<TurretPortalSight.Segment> segments = TurretPortalSight.trace(turret, from, to);
        if (segments.size() > 1 && turret.getState().isStanding() && turret.getHurtTime() == 0) {
            TurretBeams.draw(segments, 1, PropRendering.feet(turret, pose, partialTick), matrix, buffers);
        }
        TurretPortalSight.Segment first = segments.get(0);
        return Pair.of(first.hit, first.to);
    }

    @Unique
    private static TurretPortalSight.Aim sableprops$laserAim(TurretEntity turret, Vector3d from, Vector3d forward, float partialTick) {
        return turret.hasTarget() && turret.shouldLaserMove()
            ? TurretPortalSight.aim(turret, from, forward, TurretAim.target(turret.targetEntity,
                turret.targetEntity.func_242282_l(partialTick))) : null;
    }

    @ModifyVariable(method = SABLEPROPS_RENDER, at = @At("STORE"), index = 16)
    private Vector3d sableprops$rotateLaserLens(Vector3d lens, TurretEntity turret, float yaw, float partialTick,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        return pose == null ? lens : TurretAim.lensOffset(turret.func_213302_cg() * 0.5, turret.func_70047_e(), pose.rotation);
    }

    @Redirect(method = SABLEPROPS_RENDER, at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;func_242282_l(F)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$traceFromRenderedFeet(TurretEntity turret, float partialTick) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        return pose == null ? turret.func_242282_l(partialTick) : PropRendering.feet(turret, pose, partialTick);
    }

    @Redirect(method = SABLEPROPS_RENDER, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/util/math/vector/Vector3d;func_186678_a(D)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$rotateIdleBeam(Vector3d direction, double scale, TurretEntity turret, float yaw,
        float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        return (pose == null ? direction : TurretAim.forward(pose.rotation)).func_186678_a(scale);
    }

    @Redirect(method = SABLEPROPS_RENDER, at = @At(value = "INVOKE", ordinal = 2,
        target = "Lnet/minecraft/util/math/vector/Vector3d;func_186678_a(D)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$traceWithinWeaponRange(Vector3d direction, double scale, TurretEntity turret,
        float yaw, float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        return PropRendering.pose(turret, partialTick) == null ? direction.func_186678_a(scale)
            : direction.func_72432_b().func_186678_a(Math.max(0, turret.viewDistance));
    }

    @Redirect(method = SABLEPROPS_RENDER, at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;shouldLaserEase()Z"))
    private boolean sableprops$keepBeamOnPhysicalAim(TurretEntity turret) {
        return !PhysicsProps.active(turret) && turret.shouldLaserEase();
    }
}
