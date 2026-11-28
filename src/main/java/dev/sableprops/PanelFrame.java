package dev.sableprops;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;

final class PanelFrame {
    private static final Quaternion IDENTITY = new Quaternion(0, 0, 0, 1);
    final Vector3d center;
    final Quaternion rotation;
    final AxisAlignedBB localBox;
    final Vector3d attachmentOrigin;
    final Quaternion attachmentRotation;
    private SculptureHull hull;

    SculptureHull hull() {
        if (hull == null) {
            hull = new SculptureHull(this);
        }
        return hull;
    }

    PanelFrame(Vector3d center, Quaternion rotation, AxisAlignedBB localBox) {
        this(center, rotation, localBox, center, rotation);
    }

    PanelFrame(Vector3d center, Quaternion rotation, AxisAlignedBB localBox,
        Vector3d attachmentOrigin, Quaternion attachmentRotation) {
        this.center = center;
        this.rotation = rotation;
        this.localBox = localBox;
        this.attachmentOrigin = attachmentOrigin;
        this.attachmentRotation = attachmentRotation;
    }

    PanelFrame interpolate(PanelFrame next, float fraction) {
        AxisAlignedBB box = localBox;
        if (!box.equals(next.localBox)) {
            AxisAlignedBB target = next.localBox;
            box = new AxisAlignedBB(lerp(box.field_72340_a, target.field_72340_a, fraction), lerp(box.field_72338_b, target.field_72338_b, fraction),
                lerp(box.field_72339_c, target.field_72339_c, fraction), lerp(box.field_72336_d, target.field_72336_d, fraction),
                lerp(box.field_72337_e, target.field_72337_e, fraction), lerp(box.field_72334_f, target.field_72334_f, fraction));
        }
        return new PanelFrame(center.func_178787_e(next.center.func_178788_d(center).func_186678_a(fraction)),
            Rotations.interpolate(rotation, next.rotation, fraction), box);
    }

    private static double lerp(double from, double to, double fraction) {
        return from + (to - from) * fraction;
    }

    AxisAlignedBB bounds() {
        return PropGeometry.worldBounds(localBox, center, rotation);
    }

    boolean overlaps(AxisAlignedBB box) {
        return PropGeometry.overlaps(localBox, center, rotation, box);
    }

    Vector3d motionOf(Vector3d worldPoint, PanelFrame next) {
        if (!localBox.equals(next.localBox)) {
            Vector3d local = localPoint(worldPoint);
            Vector3d shifted = new Vector3d(
                resize(local.field_72450_a, localBox.field_72340_a, localBox.func_216364_b(), next.localBox.field_72340_a, next.localBox.func_216364_b()),
                resize(local.field_72448_b, localBox.field_72338_b, localBox.func_216360_c(), next.localBox.field_72338_b, next.localBox.func_216360_c()),
                resize(local.field_72449_c, localBox.field_72339_c, localBox.func_216362_d(), next.localBox.field_72339_c, next.localBox.func_216362_d()));
            return next.center.func_178787_e(PropGeometry.rotate(next.rotation, shifted)).func_178788_d(worldPoint);
        }
        return next.center.func_178787_e(Rotations.rotateBetween(rotation, next.rotation, worldPoint.func_178788_d(center)))
            .func_178788_d(worldPoint);
    }

    private static double resize(double point, double oldMin, double oldSize, double newMin, double newSize) {
        return newMin + (point - oldMin) * (oldSize < 1e-9 ? 1 : newSize / oldSize);
    }

    Vector3d expansionPush(AxisAlignedBB entity, PanelFrame next) {
        Vector3d push = Vector3d.field_186680_a;
        double least = Double.POSITIVE_INFINITY;
        for (Direction side : Direction.values()) {
            Vector3d axis = Vector3d.func_237491_b_(side.func_176730_m());
            if (faceGap(entity, PropGeometry.rotate(rotation, axis)) < -.001) {
                continue;
            }
            Vector3d outward = PropGeometry.rotate(next.rotation, axis);
            double penetration = -next.faceGap(entity, outward);
            if (penetration > 0 && penetration < least) {
                least = penetration;
                push = outward.func_186678_a(penetration + .0002);
            }
        }
        return push;
    }

    Vector3d closestPoint(Vector3d point) {
        Vector3d local = localPoint(point);
        Vector3d contact = new Vector3d(
            Math.max(localBox.field_72340_a, Math.min(localBox.field_72336_d, local.field_72450_a)),
            Math.max(localBox.field_72338_b, Math.min(localBox.field_72337_e, local.field_72448_b)),
            Math.max(localBox.field_72339_c, Math.min(localBox.field_72334_f, local.field_72449_c)));
        return center.func_178787_e(PropGeometry.rotate(rotation, contact));
    }

    Vector3d crouchingRiderMotion(AxisAlignedBB rider, Vector3d foot, PanelFrame next) {
        // Rotate the overhang with the same local footprint as the player's feet.
        Vector3d motion = motionOf(foot, next);
        if (Double.isFinite(next.sculptureRiderTop(rider.func_191194_a(motion)))) {
            return motion;
        }
        // The player stays axis-aligned, so the overlap can shrink as a corner turns.
        Vector3d edge = next.closestPoint(foot.func_178787_e(motion));
        Vector3d middle = next.bounds().func_189972_c();
        Vector3d inward = middle.func_178788_d(edge).func_216372_d(1, 0, 1).func_72432_b().func_186678_a(.01);
        Vector3d supported = edge.func_178787_e(inward).func_178788_d(foot);
        return Double.isFinite(next.sculptureRiderTop(rider.func_191194_a(supported))) ? supported : motion;
    }

    Vector3d localPoint(Vector3d point) {
        return Rotations.rotateBetween(rotation, IDENTITY, point.func_178788_d(center));
    }

    PanelFrame patch(AxisAlignedBB box) {
        Vector3d middle = box.func_189972_c();
        return new PanelFrame(center.func_178787_e(PropGeometry.rotate(rotation, middle)), rotation,
            box.func_191194_a(middle.func_216371_e()));
    }

    boolean supports(AxisAlignedBB entity) {
        Vector3d up = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
        if (Math.abs(up.field_72448_b) < 0.55) {
            return false;
        }
        double feet = entity.field_72338_b;
        return overlaps(new AxisAlignedBB(entity.field_72340_a, feet - 0.16, entity.field_72339_c,
            entity.field_72336_d, feet + 0.085, entity.field_72334_f));
    }

    double supportHeight(AxisAlignedBB entity) {
        return supportHeight(entity, .55);
    }

    double supportHeight(AxisAlignedBB entity, double minimumNormalY) {
        if (Math.abs(PropGeometry.rotate(rotation, new Vector3d(0, 1, 0)).field_72448_b) < minimumNormalY) {
            return Double.NEGATIVE_INFINITY;
        }
        return supportHeight(collisionBoxes(), entity);
    }

    static double supportHeight(List<AxisAlignedBB> boxes, AxisAlignedBB entity) {
        double top = Double.NEGATIVE_INFINITY;
        for (AxisAlignedBB box : boxes) {
            if (overlapsFootprint(box, entity)) {
                top = Math.max(top, box.field_72337_e);
            }
        }
        return top;
    }

    static boolean hasSupportAt(List<AxisAlignedBB> boxes, AxisAlignedBB entity, double reach) {
        for (AxisAlignedBB box : boxes) {
            if (Math.abs(box.field_72337_e - entity.field_72338_b) <= reach && overlapsFootprint(box, entity)) {
                return true;
            }
        }
        return false;
    }

    private static boolean overlapsFootprint(AxisAlignedBB box, AxisAlignedBB entity) {
        return box.field_72336_d > entity.field_72340_a && box.field_72340_a < entity.field_72336_d
            && box.field_72334_f > entity.field_72339_c && box.field_72339_c < entity.field_72334_f;
    }

    static double sweptSupportHeight(List<AxisAlignedBB> boxes, AxisAlignedBB feet, Vector3d horizontal, double maxHeight) {
        Vector3d first = firstHorizontalLeg(horizontal);
        AxisAlignedBB firstSweep = feet.func_216361_a(first);
        AxisAlignedBB secondSweep = feet.func_191194_a(first).func_216361_a(horizontal.func_178788_d(first));
        double top = Double.NEGATIVE_INFINITY;
        for (AxisAlignedBB box : boxes) {
            if (box.field_72337_e > top && box.field_72337_e <= maxHeight
                && (overlapsFootprint(box, firstSweep) || overlapsFootprint(box, secondSweep))) {
                top = box.field_72337_e;
            }
        }
        return top;
    }

    static Vector3d firstHorizontalLeg(Vector3d horizontal) {
        // Vanilla resolves the larger horizontal component first, with X first on a tie.
        return Math.abs(horizontal.field_72450_a) < Math.abs(horizontal.field_72449_c)
            ? horizontal.func_216372_d(0, 0, 1) : horizontal.func_216372_d(1, 0, 0);
    }

    Vector3d surfaceNormal(AxisAlignedBB entity, Vector3d normal) {
        double gap = faceGap(entity, normal);
        return gap > -.10 && gap < .12 && overlaps(entity.func_186662_g(.12)) ? normal : null;
    }

    double faceGap(AxisAlignedBB entity, Vector3d normal) {
        Vector3d localNormal = Rotations.rotateBetween(rotation, IDENTITY, normal);
        Vector3d separation = localPoint(entity.func_189972_c()).func_178788_d(localBox.func_189972_c());
        return separation.func_72430_b(localNormal) - radius(entity, normal) - radius(localBox, localNormal);
    }

    private static double radius(AxisAlignedBB box, Vector3d axis) {
        return .5 * (Math.abs(axis.field_72450_a) * box.func_216364_b() + Math.abs(axis.field_72448_b) * box.func_216360_c()
            + Math.abs(axis.field_72449_c) * box.func_216362_d());
    }

    boolean touchesVoxelTop(AxisAlignedBB entity) {
        return Double.isFinite(SculptureCollision.supportHeight(this, entity, .06, .02));
    }

    double sculptureRiderTop(AxisAlignedBB entity) {
        if (Math.abs(PropGeometry.rotate(rotation, new Vector3d(0, 1, 0)).field_72448_b) < .55) {
            return Double.NEGATIVE_INFINITY;
        }
        return SculptureCollision.supportHeight(this, entity, .16, .13);
    }

    PanelFrame attachment(double[] frame, AxisAlignedBB box) {
        Vector3d x = new Vector3d(frame[3], frame[4], frame[5]);
        Vector3d y = new Vector3d(frame[6], frame[7], frame[8]);
        Vector3d z = new Vector3d(frame[9], frame[10], frame[11]);
        Vector3d origin = new Vector3d(frame[0], frame[1], frame[2]);
        Vector3d midpoint = box.func_189972_c();
        Vector3d local = origin.func_178787_e(x.func_186678_a(midpoint.field_72450_a))
            .func_178787_e(y.func_186678_a(midpoint.field_72448_b)).func_178787_e(z.func_186678_a(midpoint.field_72449_c));
        Quaternion orientation = new Quaternion(attachmentRotation);
        orientation.func_195890_a(Rotations.fromAxes(x, y, z));
        return new PanelFrame(attachmentOrigin.func_178787_e(PropGeometry.rotate(attachmentRotation, local)), orientation,
            box.func_191194_a(midpoint.func_216371_e()));
    }

    static PanelFrame linkPose(BlockPos pos, double[] frame) {
        if (frame == null) {
            return null;
        }
        Vector3d origin = Vector3d.func_237491_b_(pos).func_72441_c(frame[0], frame[1], frame[2]);
        return new PanelFrame(origin, Rotations.fromAxes(new Vector3d(frame[3], frame[4], frame[5]),
            new Vector3d(frame[6], frame[7], frame[8]), new Vector3d(frame[9], frame[10], frame[11])),
            new AxisAlignedBB(0, 0, 0, 0, 0, 0));
    }

    List<AxisAlignedBB> collisionBoxes() {
        int across = divisions(PropGeometry.rotate(rotation, new Vector3d(1, 0, 0)), localBox.func_216364_b());
        int along = divisions(PropGeometry.rotate(rotation, new Vector3d(0, 0, 1)), localBox.func_216362_d());
        List<AxisAlignedBB> boxes = new ArrayList<>(across * along);
        double width = localBox.func_216364_b() / across;
        double length = localBox.func_216362_d() / along;
        for (int x = 0; x < across; x++) {
            for (int z = 0; z < along; z++) {
                double left = localBox.field_72340_a + width * x;
                double front = localBox.field_72339_c + length * z;
                AxisAlignedBB strip = new AxisAlignedBB(left, localBox.field_72338_b, front,
                    left + width, localBox.field_72337_e, front + length);
                boxes.add(PropGeometry.worldBounds(strip, center, rotation));
            }
        }
        return boxes;
    }

    Vector3d clipMovement(AxisAlignedBB body, Vector3d motion) {
        return SculptureCollision.clip(this, body, motion);
    }

    private static int divisions(Vector3d axis, double length) {
        double largest = Math.max(Math.abs(axis.field_72450_a), Math.max(Math.abs(axis.field_72448_b), Math.abs(axis.field_72449_c)));
        return largest > 0.999 ? 1 : Math.max(1, (int) Math.ceil(length * 8));
    }
}
