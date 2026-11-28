package dev.sableprops;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.Direction;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;

public final class PistonPose {
    public static final int MIN_WIDTH = 1, DEFAULT_WIDTH = 10, MAX_WIDTH = 20;
    public static final double DEFAULT_STRETCH = 1, MAX_STRETCH = 16;
    private static final double PIXEL = 1.0 / 16;
    // These offsets measure from each saved Blockbench pivot to its mounting face or rod socket.
    private static final double FOOT_DEPTH = PIXEL;
    private static final double HEAD_DEPTH = 3 * PIXEL;
    private static final double HEAD_SOCKET = 2 * PIXEL;
    private static final AxisAlignedBB FOOT_BOX = new AxisAlignedBB(-5 * PIXEL, -PIXEL, -5 * PIXEL,
        5 * PIXEL, 2 * PIXEL, 5 * PIXEL);
    private static final AxisAlignedBB HEAD_BOX = new AxisAlignedBB(-3 * PIXEL, PIXEL, -3 * PIXEL,
        3 * PIXEL, HEAD_DEPTH, 3 * PIXEL);
    private static final VoxelShape FOOT_SHAPE = VoxelShapes.func_197881_a(FOOT_BOX);

    public final Vector3d footJoint;
    public final Vector3d headJoint;
    public final Vector3d axis;
    public final Vector3d rodStart;
    public final Quaternion footRotation;
    public final Quaternion headRotation;
    public final Quaternion rodRotation;
    public final Quaternion lowerRodRotation, upperRodRotation;
    public final Vector3d lowerRodStart, upperRodStart;
    public final String lowerRod, upperRod;
    public final int footWidth;
    public final boolean footIsHead, headIsHead;
    public final double outerLength, innerLength, innerOffset;
    public final double bridgeOffset, bridgeLength;

    PistonPose(Surface foot, Surface head) {
        this(foot, head, DEFAULT_WIDTH);
    }

    PistonPose(Surface foot, Surface head, int width) {
        this(foot, head, width, 0);
    }

    PistonPose(Surface foot, Surface head, int width, int ends) {
        this(foot,head,width,ends,DEFAULT_STRETCH);
    }

    PistonPose(Surface foot, Surface head, int width, int ends, double stretch) {
        footIsHead = ends == 1 || ends == 3;
        headIsHead = ends == 0 || ends == 3;
        footWidth = clampWidth(width);
        footJoint = foot.point.func_178787_e(foot.normal.func_186678_a(footIsHead ? HEAD_DEPTH : FOOT_DEPTH));
        footRotation = new Quaternion(foot.rotation);
        if (footIsHead) footRotation.func_195890_a(new Quaternion(1, 0, 0, 0));
        headJoint = head == null ? null : head.point.func_178787_e(head.normal.func_186678_a(headIsHead ? HEAD_DEPTH : FOOT_DEPTH));
        headRotation = head == null ? null : new Quaternion(head.rotation);
        if (headRotation != null && headIsHead) {
            headRotation.func_195890_a(new Quaternion(1, 0, 0, 0));
        }
        Vector3d rod = head == null ? Vector3d.field_186680_a : headJoint.func_178788_d(footJoint);
        double span = rod.func_72433_c();
        // A head pulled at or behind the mount's plane can't telescope through it. Holding
        // the rod collapsed at the mount normal also keeps a perfectly vertical animation
        // from snapping axis 180 degrees as the joints cross.
        boolean retracted = span < 1e-5 || rod.func_72430_b(foot.normal) < 0;
        axis = retracted ? foot.normal : rod.func_186678_a(1 / span);
        rodStart = footJoint.func_178788_d(axis.func_186678_a(footIsHead ? HEAD_SOCKET : 0));
        rodRotation = align(axis);
        double reach = retracted || head == null ? 0 : span + (footIsHead ? HEAD_SOCKET : 0) + (headIsHead ? HEAD_SOCKET : 0);
        // r1 gains the configured model pixels per block beyond the two-block span.
        double sleeve = Math.min(reach, 1 + Math.max(0, reach - 2) * clampStretch(stretch) * PIXEL);
        double overlap = Math.min(2 * PIXEL, sleeve * .5);
        if (!footIsHead && !headIsHead) {
            outerLength=innerLength=Math.min(sleeve,(reach+overlap)*.5);
        } else if (footIsHead == headIsHead) {
            outerLength = innerLength = Math.min(reach, (reach + overlap) * .5);
        } else if(footIsHead) {
            innerLength=sleeve; outerLength=Math.max(0,reach-sleeve+overlap);
        } else {
            outerLength=sleeve; innerLength=Math.max(0,reach-sleeve+overlap);
        }
        innerOffset=Math.max(0,reach-innerLength);
        bridgeOffset=Math.max(0,outerLength-overlap);
        bridgeLength=!footIsHead && !headIsHead ? Math.max(0,reach-outerLength-innerLength+2*overlap) : 0;
        lowerRod=footIsHead?"r2":"r1"; upperRod=headIsHead?"r2":"r1";
        lowerRodStart=rodStart.func_178787_e(axis.func_186678_a(footIsHead?outerLength:0));
        upperRodStart=rodStart.func_178787_e(axis.func_186678_a(headIsHead?innerOffset:reach));
        lowerRodRotation=footIsHead?align(axis.func_216371_e()):rodRotation;
        upperRodRotation=headIsHead?rodRotation:align(axis.func_216371_e());
    }

    public AxisAlignedBB footBounds() {
        return PropGeometry.worldBounds(footBox(), footJoint, footRotation);
    }

    java.util.List<PanelFrame> frames() {
        java.util.List<PanelFrame> result = new java.util.ArrayList<>();
        result.add(new PanelFrame(footJoint, footRotation, footBox()));
        if (headJoint != null) {
            result.add(new PanelFrame(headJoint, headRotation, headBox()));
            double scale = widthScale();
            double lower=(footIsHead?2:3)*PIXEL*scale, upper=(headIsHead?2:3)*PIXEL*scale;
            if (outerLength > 1e-6) result.add(new PanelFrame(lowerRodStart, lowerRodRotation,
                new AxisAlignedBB(-lower, 0, -lower, lower, outerLength, lower)));
            if (innerLength > 1e-6) result.add(new PanelFrame(upperRodStart, upperRodRotation,
                new AxisAlignedBB(-upper, 0, -upper, upper, innerLength, upper)));
            if(bridgeLength>1e-6) result.add(new PanelFrame(rodStart.func_178787_e(axis.func_186678_a(bridgeOffset)),rodRotation,
                new AxisAlignedBB(-2*PIXEL*scale,0,-2*PIXEL*scale,2*PIXEL*scale,bridgeLength,2*PIXEL*scale)));
        }
        return result;
    }

    static int clampWidth(int width) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width));
    }
    public static double clampStretch(double value) {
        return Double.isFinite(value)?Math.max(0,Math.min(MAX_STRETCH,value)):DEFAULT_STRETCH;
    }

    public double widthScale() {
        return footWidth / (double) DEFAULT_WIDTH;
    }

    public AxisAlignedBB footBox() {
        return scaleWidth(footIsHead ? HEAD_BOX : FOOT_BOX);
    }

    public AxisAlignedBB headBox() {
        return scaleWidth(headIsHead ? HEAD_BOX : FOOT_BOX);
    }

    private AxisAlignedBB scaleWidth(AxisAlignedBB box) {
        if (footWidth == DEFAULT_WIDTH) {
            return box;
        }
        double scale = widthScale();
        return new AxisAlignedBB(box.field_72340_a * scale, box.field_72338_b, box.field_72339_c * scale,
            box.field_72336_d * scale, box.field_72337_e, box.field_72334_f * scale);
    }

    BlockRayTraceResult footHit(Vector3d start, Vector3d end, BlockPos mount) {
        Quaternion inverse = new Quaternion(footRotation);
        inverse.func_195892_e();
        Vector3d from = PropGeometry.rotate(inverse, start.func_178788_d(footJoint));
        Vector3d to = PropGeometry.rotate(inverse, end.func_178788_d(footJoint));
        VoxelShape shape = footWidth == DEFAULT_WIDTH && !footIsHead ? FOOT_SHAPE : VoxelShapes.func_197881_a(footBox());
        BlockRayTraceResult hit = shape.func_212433_a(from, to, BlockPos.field_177992_a);
        if (hit == null) {
            return null;
        }
        Vector3d point = footJoint.func_178787_e(PropGeometry.rotate(footRotation, hit.func_216347_e()));
        Vector3d normal = PropGeometry.rotate(footRotation, Vector3d.func_237491_b_(hit.func_216354_b().func_176730_m()));
        Direction side = Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
        return new BlockRayTraceResult(point, side, mount, hit.func_216353_d());
    }

    static Quaternion align(Vector3d axis) {
        // Shortest rotation from model +Y. For a collinear axis the cross product
        // vanishes and normalizing would return identity: pick the stable 180
        // flip for straight down. Minecraft's float-precision normalize leaves
        // ~1e-8 of noise, so judge collinearity, not the y value.
        if (axis.field_72450_a * axis.field_72450_a + axis.field_72449_c * axis.field_72449_c < 1e-12) {
            return axis.field_72448_b < 0 ? new Quaternion(1, 0, 0, 0) : new Quaternion(0, 0, 0, 1);
        }
        return Rotations.normalized((float) axis.field_72449_c, 0, (float) -axis.field_72450_a,
            (float) (1 + axis.field_72448_b));
    }

    static final class Surface {
        final Vector3d point;
        final Vector3d normal;
        final Quaternion rotation;

        Surface(Vector3d point, Vector3d normal) {
            this(point, normal, align(normal));
        }

        Surface(Vector3d point, Vector3d normal, Quaternion rotation) {
            this.point = point;
            this.normal = normal;
            this.rotation = rotation;
        }
    }
}
