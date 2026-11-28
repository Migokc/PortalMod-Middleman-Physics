package dev.sableprops.mixin;

import dev.sableprops.PropPose;
import dev.sableprops.Rotations;
import dev.sableprops.TurretAim;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.TurretEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.turret.BombTurretEntity", remap = false)
abstract class BombTurretAimMixin {
    @Inject(method = {"lens", "muzzle"}, at = @At("RETURN"), cancellable = true)
    private void sableprops$moveOpticsWithBody(CallbackInfoReturnable<Vector3d> info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose != null) {
            double halfHeight = turret.func_213302_cg() * 0.5;
            Vector3d offset = info.getReturnValue().func_178788_d(turret.func_213303_ch()).func_72441_c(0, -halfHeight, 0);
            Quaternion upright = Rotations.upright(turret.field_70177_z);
            info.setReturnValue(pose.feet.func_72441_c(0, halfHeight, 0)
                .func_178787_e(Rotations.rotateBetween(upright, pose.rotation, offset)));
        }
    }

    @Inject(method = "lookDirection", at = @At("RETURN"), cancellable = true)
    private void sableprops$rotateControlledAim(CallbackInfoReturnable<Vector3d> info) {
        TurretEntity turret = (TurretEntity) (Object) this;
        PropPose pose = TurretAim.pose(turret);
        if (pose != null) {
            info.setReturnValue(Rotations.rotateBetween(Rotations.upright(turret.field_70177_z), pose.rotation, info.getReturnValue()));
        }
    }
}
