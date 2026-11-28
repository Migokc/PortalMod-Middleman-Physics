package dev.sableprops;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

final class PortalFit {
    private static final double HALF_WIDTH = 0.49;
    private static final double HALF_HEIGHT = 0.99;
    private static final List<Quaternion> ORIENTATIONS = cardinalOrientations();

    private PortalFit() {}

    static double span(AxisAlignedBB box, Vector3d axis) {
        return Math.abs(axis.field_72450_a) * box.func_216364_b()
            + Math.abs(axis.field_72448_b) * box.func_216360_c()
            + Math.abs(axis.field_72449_c) * box.func_216362_d();
    }

    static boolean fits(AxisAlignedBB box, Vector3d up, Vector3d normal) {
        return span(box, up.func_72431_c(normal)) <= 2 * HALF_WIDTH && span(box, up) <= 2 * HALF_HEIGHT;
    }

    static Vector3d approach(Vector3d body, Vector3d target, AxisAlignedBB hull, Vector3d origin,
        Vector3d up, Vector3d normal, boolean aligning) {
        if (!aligning) {
            return target;
        }
        double depth = body.func_178788_d(origin).func_72430_b(normal);
        double targetDepth = target.func_178788_d(origin).func_72430_b(normal);
        if (targetDepth >= 0) {
            return target;
        }
        Vector3d travel = target.func_178788_d(body);
        double fraction = depth > 0 ? depth / (depth - targetDepth) : 0;
        Vector3d contact = body.func_178787_e(travel.func_186678_a(fraction));
        Vector3d planePoint = contact.func_178788_d(normal.func_186678_a(contact.func_178788_d(origin).func_72430_b(normal)));
        Vector3d opening = fitLateral(planePoint, body, hull, origin, up, normal);
        boolean fits = fits(hull, up, normal);
        if (fits && opening.func_72436_e(planePoint) < 1e-8) {
            return target;
        }
        Vector3d lateral = opening.func_178788_d(body.func_178788_d(normal.func_186678_a(depth)));
        double guideDepth = !fits || lateral.func_189985_c() > .04 * .04
            ? span(hull, normal) * .5 + .05 : Math.min(-.12, targetDepth);
        return opening.func_178787_e(normal.func_186678_a(guideDepth));
    }

    static Vector3d leave(Vector3d body, Vector3d target, AxisAlignedBB hull, Vector3d origin,
        Vector3d up, Vector3d normal, boolean aligning) {
        if (!aligning) {
            return target;
        }
        double depth = body.func_178788_d(origin).func_72430_b(normal);
        double targetDepth = target.func_178788_d(origin).func_72430_b(normal);
        double clearance = span(hull, normal) * .5 + .05;
        if (depth >= clearance) {
            return target;
        }
        double fraction = targetDepth > clearance ? (clearance - depth) / (targetDepth - depth) : 1;
        Vector3d contact = body.func_178787_e(target.func_178788_d(body).func_186678_a(fraction));
        Vector3d opening = fitLateral(contact, body, hull, origin, up, normal);
        if (opening.func_72436_e(contact) < 1e-8) {
            return target;
        }
        return opening.func_178787_e(normal.func_186678_a(Math.max(0, Math.min(.05, targetDepth - clearance))));
    }

    private static Vector3d fitLateral(Vector3d point, Vector3d body, AxisAlignedBB hull, Vector3d origin,
        Vector3d up, Vector3d normal) {
        Vector3d right = up.func_72431_c(normal);
        Vector3d relative = point.func_178787_e(hull.func_189972_c().func_178788_d(body)).func_178788_d(origin);
        double side = relative.func_72430_b(right);
        double height = relative.func_72430_b(up);
        return point.func_178787_e(right.func_186678_a(fitCoordinate(side, HALF_WIDTH, span(hull, right)) - side))
            .func_178787_e(up.func_186678_a(fitCoordinate(height, HALF_HEIGHT, span(hull, up)) - height));
    }

    private static double fitCoordinate(double position, double halfSize, double span) {
        double limit = Math.max(0, halfSize - span * 0.5);
        return Math.max(-limit, Math.min(limit, position));
    }

    static Quaternion nearestFit(AxisAlignedBB box, Quaternion desired, Vector3d up, Vector3d normal) {
        if (fits(PropGeometry.worldBounds(box, Vector3d.field_186680_a, desired), up, normal)) {
            return desired;
        }
        Quaternion best = desired;
        float closest = -1;
        for (Quaternion option : ORIENTATIONS) {
            float similarity = Math.abs(option.func_195889_a() * desired.func_195889_a()
                + option.func_195891_b() * desired.func_195891_b()
                + option.func_195893_c() * desired.func_195893_c()
                + option.func_195894_d() * desired.func_195894_d());
            if (similarity > closest && fits(PropGeometry.worldBounds(box, Vector3d.field_186680_a, option), up, normal)) {
                best = option;
                closest = similarity;
            }
        }
        return best;
    }

    private static List<Quaternion> cardinalOrientations() {
        Quaternion[] bases = {new Quaternion(0, 0, 0, 1), Vector3f.field_229179_b_.func_229187_a_(180),
            Vector3f.field_229179_b_.func_229187_a_(90), Vector3f.field_229179_b_.func_229187_a_(-90),
            Vector3f.field_229183_f_.func_229187_a_(90), Vector3f.field_229183_f_.func_229187_a_(-90)};
        List<Quaternion> rotations = new ArrayList<>(24);
        for (Quaternion base : bases) {
            for (int yaw = 0; yaw < 360; yaw += 90) {
                Quaternion rotation = new Quaternion(base);
                rotation.func_195890_a(Vector3f.field_229181_d_.func_229187_a_(yaw));
                rotations.add(rotation);
            }
        }
        return rotations;
    }
}
