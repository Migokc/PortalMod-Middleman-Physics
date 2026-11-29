package dev.sableprops;

import java.util.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

/** Coating impacts use the currently active collision representation. */
public final class PropCoatings {
    private PropCoatings() {}

    public static Optional<Vector3d> clip(Entity entity, Vector3d from, Vector3d to) {
        PropPose pose = PhysicsProps.active(entity) ? ((PropAccess) entity).sableprops$renderPose(1) : null;
        if (pose != null) return PropGeometry.clip(PropGeometry.localBox(entity), PropGeometry.pivot(entity, pose), pose.rotation, from, to);
        AxisAlignedBB box = entity.func_174813_aQ();
        return box.func_72318_a(from) ? Optional.of(from) : box.func_216365_b(from, to);
    }

    public static boolean overlaps(Entity entity, AxisAlignedBB cell) {
        PropPose pose = PhysicsProps.active(entity) ? ((PropAccess) entity).sableprops$renderPose(1) : null;
        return pose == null ? entity.func_174813_aQ().func_72326_a(cell)
            : PropGeometry.overlaps(PropGeometry.localBox(entity), PropGeometry.pivot(entity, pose), pose.rotation, cell);
    }
}
