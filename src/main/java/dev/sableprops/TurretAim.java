package dev.sableprops;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.TurretEntity;

public final class TurretAim {
    static final double VIEW_COSINE = 0.6;
    private static final Vector3d FORWARD = new Vector3d(0, 0, -1);

    private TurretAim() {}

    public static PropPose pose(TurretEntity turret) {
        return PhysicsProps.active(turret) ? ((PropAccess) turret).sableprops$renderPose(1) : null;
    }

    public static Vector3d forward(Quaternion rotation) {
        return PropGeometry.rotate(rotation, FORWARD).func_72432_b();
    }

    public static Vector3d relativePoint(double halfHeight, Quaternion rotation, Vector3d local) {
        return PropGeometry.rotate(rotation, local.func_72441_c(0, -halfHeight, 0)).func_72441_c(0, halfHeight, 0);
    }

    public static Vector3d lensOffset(double halfHeight, double eyeHeight, Quaternion rotation) {
        return relativePoint(halfHeight, rotation, new Vector3d(0, eyeHeight, -2.5 / 16.0));
    }

    public static Vector3d lens(TurretEntity turret, PropPose pose) {
        return pose.feet.func_178787_e(lensOffset(turret.func_213302_cg() * 0.5, turret.func_70047_e(), pose.rotation));
    }

    public static Vector3d target(Entity entity) {
        return target(entity, entity.func_213303_ch());
    }

    public static Vector3d target(Entity entity, Vector3d feet) {
        return feet.func_72441_c(0, entity.func_213302_cg() * 0.5, 0);
    }

    public static boolean inView(Vector3d from, Vector3d forward, Vector3d target, double range) {
        Vector3d ray = target.func_178788_d(from);
        double distance = ray.func_189985_c();
        return range > 0 && distance <= range * range && ray.func_72430_b(forward) > Math.sqrt(distance) * VIEW_COSINE;
    }

}
