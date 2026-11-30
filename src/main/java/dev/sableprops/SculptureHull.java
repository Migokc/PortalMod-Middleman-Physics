package dev.sableprops;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

/** Immutable double-precision local-to-world collision geometry shared by every query. */
final class SculptureHull {
    private static final Vector3d[] WORLD = {new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 1)};
    final Vector3d center;
    final Vector3d[] axes;
    final double[] half;
    final AxisAlignedBB bounds;

    SculptureHull(PanelFrame frame) {
        double x = frame.rotation.func_195889_a(), y = frame.rotation.func_195891_b();
        double z = frame.rotation.func_195893_c(), w = frame.rotation.func_195894_d();
        double s = 2 / (x * x + y * y + z * z + w * w);
        Vector3d[] basis = {
            new Vector3d(1 - s * (y * y + z * z), s * (x * y + z * w), s * (x * z - y * w)),
            new Vector3d(s * (x * y - z * w), 1 - s * (x * x + z * z), s * (y * z + x * w)),
            new Vector3d(s * (x * z + y * w), s * (y * z - x * w), 1 - s * (x * x + y * y))};
        Vector3d local = frame.localBox.func_189972_c();
        center = frame.center.func_178787_e(basis[0].func_186678_a(local.field_72450_a))
            .func_178787_e(basis[1].func_186678_a(local.field_72448_b))
            .func_178787_e(basis[2].func_186678_a(local.field_72449_c));
        half = new double[]{frame.localBox.func_216364_b() * .5, frame.localBox.func_216360_c() * .5,
            frame.localBox.func_216362_d() * .5};
        axes = new Vector3d[15];
        System.arraycopy(WORLD, 0, axes, 0, 3);
        System.arraycopy(basis, 0, axes, 3, 3);
        for (int i = 0; i < 9; i++) {
            Vector3d cross = WORLD[i / 3].func_72431_c(basis[i % 3]);
            double squared = cross.func_189985_c();
            axes[i + 6] = squared < 1e-12 ? null : cross.func_186678_a(1 / Math.sqrt(squared));
        }
        double rx = radius(WORLD[0]), ry = radius(WORLD[1]), rz = radius(WORLD[2]);
        bounds = new AxisAlignedBB(center.field_72450_a - rx, center.field_72448_b - ry, center.field_72449_c - rz,
            center.field_72450_a + rx, center.field_72448_b + ry, center.field_72449_c + rz);
    }

    private double radius(Vector3d normal) {
        return half[0] * Math.abs(axes[3].func_72430_b(normal)) + half[1] * Math.abs(axes[4].func_72430_b(normal))
            + half[2] * Math.abs(axes[5].func_72430_b(normal));
    }

    private double bodyRadius(AxisAlignedBB body, Vector3d axis) {
        return .5 * (body.func_216364_b() * Math.abs(axis.field_72450_a)
            + body.func_216360_c() * Math.abs(axis.field_72448_b) + body.func_216362_d() * Math.abs(axis.field_72449_c));
    }

    boolean overlaps(AxisAlignedBB body, double tolerance) {
        Vector3d offset = body.func_189972_c().func_178788_d(center);
        for (Vector3d axis : axes) {
            if (axis != null && radius(axis) + bodyRadius(body, axis) - Math.abs(offset.func_72430_b(axis)) <= tolerance) {
                return false;
            }
        }
        return true;
    }

    Hit sweep(AxisAlignedBB body, Vector3d motion) {
        Vector3d offset = body.func_189972_c().func_178788_d(center), normal = null;
        double enter = Double.NEGATIVE_INFINITY, exit = Double.POSITIVE_INFINITY;
        for (Vector3d axis : axes) {
            if (axis == null) {
                continue;
            }
            double extent = radius(axis) + bodyRadius(body, axis);
            double position = offset.func_72430_b(axis), speed = motion.func_72430_b(axis);
            if (Math.abs(speed) < 1e-12) {
                if (Math.abs(position) >= extent - 1e-10) {
                    return null;
                }
                continue;
            }
            double a = (-extent - position) / speed, b = (extent - position) / speed;
            double first = Math.min(a, b);
            if (first > enter) {
                enter = first;
                normal = speed > 0 ? axis.func_216371_e() : axis;
            }
            exit = Math.min(exit, Math.max(a, b));
            if (enter > exit) {
                return null;
            }
        }
        if (normal == null || enter >= 1 || exit <= Math.max(0, enter) + 1e-10
            || enter * Math.abs(motion.func_72430_b(normal)) < -SculptureCollision.SKIN) {
            return null;
        }
        return new Hit(Math.max(0, enter), normal);
    }

    double support(AxisAlignedBB body, double min, double max, double minimumUp) {
        if (max < min) {
            return Double.NEGATIVE_INFINITY;
        }
        Vector3d down = new Vector3d(0, min - max - 2e-5, 0);
        Hit hit = sweep(body.func_72317_d(0, max + 1e-5 - body.field_72338_b, 0), down);
        return hit == null || hit.normal.field_72448_b <= minimumUp ? Double.NEGATIVE_INFINITY
            : max + 1e-5 + down.field_72448_b * hit.time;
    }

    /** Closest horizontal movement that keeps a lowered crouch probe on this hull. */
    Vector3d clipHorizontal(AxisAlignedBB probe, Vector3d requested) {
        if (!overlaps(probe, 1e-8)) {
            return null;
        }
        Vector3d offset = probe.func_189972_c().func_178788_d(center);
        List<EdgePlane> planes = new ArrayList<>();
        for (Vector3d axis : axes) {
            if (axis == null) continue;
            double length = Math.hypot(axis.field_72450_a, axis.field_72449_c);
            if (length < 1e-9) continue;
            double extent = radius(axis) + bodyRadius(probe, axis) - SculptureCollision.SKIN;
            double position = offset.func_72430_b(axis);
            addPlane(planes, axis.field_72450_a / length, axis.field_72449_c / length, (extent - position) / length);
            addPlane(planes, -axis.field_72450_a / length, -axis.field_72449_c / length, (extent + position) / length);
        }
        double x = requested.field_72450_a, z = requested.field_72449_c;
        if (inside(planes, x, z)) return requested;
        Vector3d closest = null;
        double distance = Double.POSITIVE_INFINITY;
        // In two dimensions the nearest point is either on an edge or a vertex.
        for (int i = 0; i < planes.size(); i++) {
            EdgePlane a = planes.get(i);
            double outside = a.x * x + a.z * z - a.limit;
            double px = x - a.x * outside, pz = z - a.z * outside;
            double squared = (px - x) * (px - x) + (pz - z) * (pz - z);
            if (squared < distance && inside(planes, px, pz)) {
                closest = new Vector3d(px, requested.field_72448_b, pz);
                distance = squared;
            }
            for (int j = i + 1; j < planes.size(); j++) {
                EdgePlane b = planes.get(j);
                double determinant = a.x * b.z - a.z * b.x;
                if (Math.abs(determinant) < 1e-10) continue;
                px = (a.limit * b.z - a.z * b.limit) / determinant;
                pz = (a.x * b.limit - a.limit * b.x) / determinant;
                squared = (px - x) * (px - x) + (pz - z) * (pz - z);
                if (squared < distance && inside(planes, px, pz)) {
                    closest = new Vector3d(px, requested.field_72448_b, pz);
                    distance = squared;
                }
            }
        }
        return closest;
    }

    private static void addPlane(List<EdgePlane> planes, double x, double z, double limit) {
        for (EdgePlane plane : planes) {
            if (Math.abs(x - plane.x) < 1e-9 && Math.abs(z - plane.z) < 1e-9) {
                plane.limit = Math.min(plane.limit, limit);
                return;
            }
        }
        planes.add(new EdgePlane(x, z, limit));
    }

    private static boolean inside(List<EdgePlane> planes, double x, double z) {
        for (EdgePlane plane : planes) {
            if (plane.x * x + plane.z * z > plane.limit + 1e-10) return false;
        }
        return true;
    }

    private static final class EdgePlane {
        final double x, z;
        double limit;
        EdgePlane(double x, double z, double limit) { this.x = x; this.z = z; this.limit = limit; }
    }

    List<AxisAlignedBB> queryBoxes(AxisAlignedBB query) {
        if (!overlaps(query, 1e-7)) {
            return Collections.emptyList();
        }
        // These witnesses answer this query only. Movement never consumes them;
        // its continuous manifold above is the source of contact and support.
        return Collections.singletonList(new AxisAlignedBB(Math.max(query.field_72340_a, bounds.field_72340_a),
            Math.max(query.field_72338_b, bounds.field_72338_b), Math.max(query.field_72339_c, bounds.field_72339_c),
            Math.min(query.field_72336_d, bounds.field_72336_d), Math.min(query.field_72337_e, bounds.field_72337_e),
            Math.min(query.field_72334_f, bounds.field_72334_f)));
    }

    static final class Hit {
        final double time;
        final Vector3d normal;

        Hit(double time, Vector3d normal) {
            this.time = time;
            this.normal = normal;
        }
    }
}
