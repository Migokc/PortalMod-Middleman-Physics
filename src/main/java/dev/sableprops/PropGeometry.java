package dev.sableprops;

import java.util.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

public final class PropGeometry {
    private static final ResourceLocation RADIO = new ResourceLocation("portalmodbetterstuff", "radio");
    private static final ResourceLocation CAMERA = new ResourceLocation("portalmod_mod", "camera_prop");
    private static final Vector3d[] AXES = {new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 1)};

    private PropGeometry() {}

    public static AxisAlignedBB localBox(Entity entity) {
        AxisAlignedBB glacier=GlacierPhysics.localBox(entity);
        if(glacier!=null) return glacier;
        ResourceLocation type = entity.func_200600_R().getRegistryName();
        double pivot = entity.func_213302_cg() * 0.5;
        if (RADIO.equals(type)) {
            return modelBox(entity, new AxisAlignedBB(-4, 0, -3, 5, 12, 1));
        }
        if (CAMERA.equals(type)) {
            // Enclose the detached camera's model, including its mount and lens.
            return modelBox(entity, new AxisAlignedBB(-6, 0, -5, 6, 11, 8));
        }
        double half = entity.func_213311_cf() * 0.5;
        return new AxisAlignedBB(-half, -pivot, -half, half, pivot, half);
    }

    private static AxisAlignedBB modelBox(Entity entity, AxisAlignedBB pixels) {
        EntitySize nominal = entity.func_200600_R().func_220334_j();
        double width = entity.func_213311_cf() / nominal.field_220315_a / 16.0;
        double height = entity.func_213302_cg() / nominal.field_220316_b / 16.0;
        double pivot = entity.func_213302_cg() * 0.5;
        return new AxisAlignedBB(pixels.field_72340_a * width, pixels.field_72338_b * height - pivot,
            pixels.field_72339_c * width, pixels.field_72336_d * width, pixels.field_72337_e * height - pivot,
            pixels.field_72334_f * width);
    }

    public static Vector3d rotate(Quaternion rotation, Vector3d vector) {
        Vector3f result = new Vector3f(vector);
        result.func_214905_a(rotation);
        return new Vector3d(result.func_195899_a(), result.func_195900_b(), result.func_195902_c());
    }

    public static AxisAlignedBB worldBounds(AxisAlignedBB local, Vector3d pivot, Quaternion rotation) {
        Vector3d center = pivot.func_178787_e(rotate(rotation, local.func_189972_c()));
        Vector3d[] axes = halfExtents(local, axes(rotation));
        double x = radius(axes, AXES[0]), y = radius(axes, AXES[1]), z = radius(axes, AXES[2]);
        return new AxisAlignedBB(center.func_72441_c(-x, -y, -z), center.func_72441_c(x, y, z));
    }

    public static boolean overlaps(AxisAlignedBB box, Vector3d pivot, Quaternion rotation, AxisAlignedBB target) {
        Vector3d center = pivot.func_178787_e(rotate(rotation, box.func_189972_c()));
        Vector3d separation = center.func_178788_d(target.func_189972_c());
        Vector3d[] directions = axes(rotation);
        Vector3d[] prop = halfExtents(box, directions);
        Vector3d[] world = halfExtents(target, AXES);
        // Test both sets of face normals and the cross products of their edges.
        for (int i = 0; i < 3; i++) {
            if (separated(prop, world, separation, AXES[i]) || separated(prop, world, separation, directions[i])) {
                return false;
            }
            for (Vector3d axis : AXES) {
                Vector3d cross = directions[i].func_72431_c(axis);
                if (cross.func_189985_c() > 1e-12 && separated(prop, world, separation, cross)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static Vector3d[] axes(Quaternion rotation) {
        return new Vector3d[] {rotate(rotation, AXES[0]), rotate(rotation, AXES[1]), rotate(rotation, AXES[2])};
    }

    private static Vector3d[] halfExtents(AxisAlignedBB box, Vector3d[] axes) {
        return new Vector3d[] {axes[0].func_186678_a(box.func_216364_b() * .5), axes[1].func_186678_a(box.func_216360_c() * .5),
            axes[2].func_186678_a(box.func_216362_d() * .5)};
    }

    private static boolean separated(Vector3d[] first, Vector3d[] second, Vector3d separation, Vector3d axis) {
        return Math.abs(separation.func_72430_b(axis)) >= radius(first, axis) + radius(second, axis);
    }

    private static double radius(Vector3d[] axes, Vector3d normal) {
        return Math.abs(axes[0].func_72430_b(normal)) + Math.abs(axes[1].func_72430_b(normal)) + Math.abs(axes[2].func_72430_b(normal));
    }

    public static Optional<Vector3d> clip(AxisAlignedBB local, Vector3d pivot, Quaternion rotation,
        Vector3d start, Vector3d end) {
        Quaternion inverse = new Quaternion(-rotation.func_195889_a(), -rotation.func_195891_b(),
            -rotation.func_195893_c(), rotation.func_195894_d());
        Vector3d localStart = rotate(inverse, start.func_178788_d(pivot));
        if (local.func_72318_a(localStart)) {
            return Optional.of(start);
        }
        return local.func_216365_b(localStart, rotate(inverse, end.func_178788_d(pivot)))
            .map(point -> pivot.func_178787_e(rotate(rotation, point)));
    }

    public static Vector3d pivot(Entity entity, PropPose pose) {
        return pose.feet.func_72441_c(0, entity.func_213302_cg() * 0.5, 0);
    }

    public static AxisAlignedBB rayBox(Entity entity, PropPose pose) {
        return new RayBox(localBox(entity), pivot(entity, pose), pose.rotation);
    }

    private static final class RayBox extends AxisAlignedBB {
        private final AxisAlignedBB local;
        private final Vector3d pivot;
        private final Quaternion rotation;

        private RayBox(AxisAlignedBB local, Vector3d pivot, Quaternion rotation) {
            super(pivot, pivot);
            this.local = local;
            this.pivot = pivot;
            this.rotation = rotation;
        }

        @Override
        public Optional<Vector3d> func_216365_b(Vector3d from, Vector3d to) {
            return clip(local, pivot, rotation, from, to);
        }
    }
}
