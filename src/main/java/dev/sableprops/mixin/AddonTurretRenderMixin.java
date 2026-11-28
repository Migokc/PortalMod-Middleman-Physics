package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.datafixers.util.Pair;
import dev.sableprops.PropPose;
import dev.sableprops.TurretAim;
import dev.sableprops.TurretPortalSight;
import dev.sableprops.client.PropRendering;
import dev.sableprops.client.TurretBeams;
import java.util.List;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.HitType;
import net.portalmod.common.sorted.turret.TurretEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = {"net.portalmod.common.sorted.turret.glacier.IncendiaryTurretRenderer",
    "ua.axolotl.portalmodadditions.sorted.turret.defectiveturret.DefectiveTurretRenderer"}, remap = false)
abstract class AddonTurretRenderMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/turret/TurretEntity;traceAsFarAsPossible(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;)Lcom/mojang/datafixers/util/Pair;"),
        require = 0)
    private Pair<HitType, Vector3d> sableprops$incendiaryBeam(TurretEntity turret, Vector3d from, Vector3d to,
        TurretEntity rendered, float yaw, float partial, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        return sableprops$physicalBeam(turret, from, to, partial, matrix, buffers);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
        target = "Lua/axolotl/portalmodadditions/sorted/turret/defectiveturret/DefectiveTurret;traceAsFarAsPossible(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;)Lcom/mojang/datafixers/util/Pair;"),
        require = 0)
    private Pair<HitType, Vector3d> sableprops$defectiveBeam(@Coerce TurretEntity turret, Vector3d from, Vector3d to,
        @Coerce TurretEntity rendered, float yaw, float partial, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        return sableprops$physicalBeam(turret, from, to, partial, matrix, buffers);
    }

    @Unique
    private static Pair<HitType, Vector3d> sableprops$physicalBeam(TurretEntity turret, Vector3d from, Vector3d to,
        float partial, MatrixStack matrix, IRenderTypeBuffer buffers) {
        PropPose pose = PropRendering.pose(turret, partial);
        if (pose == null) {
            return turret.traceAsFarAsPossible(from, to);
        }
        Vector3d origin = PropRendering.feet(turret, pose, partial);
        Vector3d lens = origin.func_178787_e(
            TurretAim.lensOffset(turret.func_213302_cg() * .5, turret.func_70047_e(), pose.rotation));
        Vector3d forward = TurretAim.forward(pose.rotation);
        TurretPortalSight.Aim aim = turret.hasTarget() && turret.shouldLaserMove()
            ? TurretPortalSight.aim(turret, lens, forward, TurretAim.target(turret.targetEntity)) : null;
        Vector3d target = aim == null ? lens.func_178787_e(forward.func_186678_a(turret.viewDistance)) : aim.apparent;
        List<TurretPortalSight.Segment> segments = TurretPortalSight.trace(turret, lens, target);
        if (turret.getState().isStanding() && turret.getHurtTime() == 0) {
            TurretBeams.draw(segments, 0, origin, matrix, buffers);
        }
        return Pair.of(segments.get(0).hit, from);
    }
}
