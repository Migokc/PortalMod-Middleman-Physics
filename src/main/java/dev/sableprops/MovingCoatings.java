package dev.sableprops;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

public final class MovingCoatings {
    private MovingCoatings() {}

    public static boolean touching(LivingEntity entity, net.minecraft.block.Block gel) {
        return gel != null && !directions(entity,.125,state->state.func_177230_c()==gel).isEmpty();
    }

    public static boolean nearby(World world, AxisAlignedBB area, Predicate<BlockState> matches) {
        for (PanelMotion.Sweep group : PanelMotion.sweeps(world).values()) {
            if (!group.bounds.func_72326_a(area)) {
                continue;
            }
            for (PanelMotion.Sweep part : group.attachments) {
                if (part.gelBlock != null && part.after.overlaps(area) && matches.test(part.gelBlock.func_176223_P())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static BlockState underfoot(Entity entity, Direction down) {
        AxisAlignedBB body = bounds(entity);
        AxisAlignedBB reach = body.func_186662_g(.15);
        Vector3d up = Vector3d.func_237491_b_(down.func_176734_d().func_176730_m());
        BlockState nearest = null;
        double best = .15;
        World world = entity.field_70170_p;
        for (PanelMotion.Sweep group : PanelMotion.sweeps(world).values()) {
            if (!group.bounds.func_72326_a(reach) || PanelGelPortals.open(world, group.after, entity, body)) {
                continue;
            }
            for (PanelMotion.Sweep part : group.attachments) {
                if (part.gelBlock == null || part.outward == null || !part.after.overlaps(reach)) {
                    continue;
                }
                Vector3d normal = PropGeometry.rotate(part.after.rotation, part.outward);
                double gap = Math.abs(part.after.faceGap(body, normal));
                if (normal.func_72430_b(up) >= SculptureCollision.MIN_WALK_UP && gap < best) {
                    nearest = part.gelBlock.func_176223_P();
                    best = gap;
                }
            }
        }
        return nearest;
    }

    public static Map<Direction, Double> directions(LivingEntity entity, double distance, Predicate<BlockState> matches) {
        AxisAlignedBB body = bounds(entity);
        AxisAlignedBB reach = body.func_186662_g(distance);
        Map<Direction, Double> contacts = new EnumMap<>(Direction.class);
        World world = entity.field_70170_p;
        for (PanelMotion.Sweep group : PanelMotion.sweeps(world).values()) {
            if (!group.bounds.func_72326_a(reach) || PanelGelPortals.open(world, group.after, entity, body)) {
                continue;
            }
            for (PanelMotion.Sweep part : group.attachments) {
                if (part.gelBlock == null || part.outward == null || !part.after.overlaps(reach)
                    || !matches.test(part.gelBlock.func_176223_P())) {
                    continue;
                }
                Vector3d normal = PropGeometry.rotate(part.after.rotation, part.outward);
                double gap = part.after.faceGap(body, normal);
                if (gap < -.12 || gap > distance) {
                    continue;
                }
                Direction backing = Direction.func_210769_a(-normal.field_72450_a, -normal.field_72448_b, -normal.field_72449_c);
                double weight = part.after.center.func_72436_e(entity.func_213303_ch());
                contacts.merge(backing, weight, Math::min);
            }
        }
        return contacts;
    }

    private static AxisAlignedBB bounds(Entity entity) {
        PropPose pose = PhysicsProps.active(entity) ? ((PropAccess) entity).sableprops$renderPose(1) : null;
        return pose == null ? entity.func_174813_aQ() : PropGeometry.rayBox(entity, pose);
    }
}
