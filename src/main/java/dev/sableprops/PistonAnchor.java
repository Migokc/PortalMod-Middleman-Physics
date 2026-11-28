package dev.sableprops;

import java.util.List;
import java.util.function.Function;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

final class PistonAnchor {
    final BlockPos block;
    final Direction side;
    final Vector3d offset;
    final boolean sculpture;

    PistonAnchor(BlockPos block, Direction side, Vector3d offset, boolean sculpture) {
        this.block = block.func_185334_h();
        this.side = side;
        this.offset = offset;
        this.sculpture = sculpture;
    }

    static PistonAnchor from(Sculpture.Hit hit, boolean snap) {
        PanelFrame frame = hit.tile.frame();
        Vector3d point = sculpturePick(frame.localBox, hit.square, frame.localPoint(hit.func_216347_e()), snap);
        Vector3d fractions = new Vector3d(fraction(point.field_72450_a, frame.localBox.func_216364_b()),
            fraction(point.field_72448_b, frame.localBox.func_216360_c()), fraction(point.field_72449_c, frame.localBox.func_216362_d()));
        return new PistonAnchor(hit.tile.func_174877_v(), hit.side, fractions, true);
    }

    static Vector3d sculpturePick(AxisAlignedBB box, SculptureSquare square, Vector3d point, boolean snap) {
        return snap ? square.bounds(box, 0).func_189972_c() : point;
    }

    static BlockRayTraceResult blockClick(ItemUseContext context) {
        return new BlockRayTraceResult(context.func_221532_j(), context.func_196000_l(), context.func_195995_a(), context.func_221533_k());
    }

    static PistonAnchor from(World world, BlockRayTraceResult hit, boolean snap) {
        if (hit instanceof Sculpture.Hit) {
            return from((Sculpture.Hit) hit, snap);
        }
        BlockPos block = hit.func_216350_a();
        Direction side = hit.func_216354_b();
        if (!world.isAreaLoaded(block, 0)) {
            return null;
        }
        Vector3d offset = hit.func_216347_e().func_178788_d(Vector3d.func_237491_b_(block));
        Vector3d surface = blockSurface(outline(world, block), side, offset, snap);
        return surface == null ? null : new PistonAnchor(block, side, surface, false);
    }

    PistonPose.Surface resolve(World world) {
        return resolve(world, Sculpture.Tile::frame);
    }

    PistonPose.Surface resolve(World world, Function<Sculpture.Tile, PanelFrame> sample) {
        if (!world.isAreaLoaded(block, 0)) {
            return null;
        }
        if (!sculpture) {
            BlockState state = world.func_180495_p(block);
            // A piston can itself be clicked. Use the saved hit to avoid traversing other pistons' anchor chains.
            Vector3d surface = state.func_177230_c() instanceof HydraulicPiston ? offset
                : blockSurface(state.func_215700_a(world, block, ISelectionContext.func_216377_a()).func_197756_d(), side, offset, false);
            return surface == null ? null : new PistonPose.Surface(Vector3d.func_237491_b_(block).func_178787_e(surface), direction());
        }
        TileEntity anchor = Sculpture.at(world, block);
        if (!(anchor instanceof Sculpture.Tile) || anchor.func_145837_r()) {
            return null;
        }
        Sculpture.Tile tile = (Sculpture.Tile) anchor;
        PanelFrame frame = sample.apply(tile);
        Vector3d point = sculpturePoint(frame);
        SculptureSquare square = SculptureSquare.at(frame.localBox, side, point);
        return sculptureSurface(frame, point, tile.gel(square) != null);
    }

    private static List<AxisAlignedBB> outline(World world, BlockPos block) {
        return world.func_180495_p(block).func_215700_a(world, block, ISelectionContext.func_216377_a()).func_197756_d();
    }

    static Vector3d blockSurface(List<AxisAlignedBB> boxes, Direction side, Vector3d point, boolean snap) {
        Vector3d outside = Vector3d.func_237491_b_(side.func_176730_m()).func_186678_a(.00001);
        Vector3d closest = null;
        AxisAlignedBB face = null;
        double distance = Double.POSITIVE_INFINITY;
        for (AxisAlignedBB box : boxes) {
            Vector3d candidate = facePoint(box, side, point);
            double gap = candidate.func_72436_e(point);
            if (gap < distance && exposed(boxes, candidate, outside)) {
                face = box;
                closest = candidate;
                distance = gap;
            }
        }
        if (!snap || face == null) {
            return closest;
        }
        Vector3d centered = facePoint(face, side, new Vector3d(.5, .5, .5));
        if (exposed(boxes, centered, outside)) {
            return centered;
        }
        Vector3d patchCenter = new Vector3d(patchCenter(boxes, face, side, closest, outside, Direction.Axis.X),
            patchCenter(boxes, face, side, closest, outside, Direction.Axis.Y),
            patchCenter(boxes, face, side, closest, outside, Direction.Axis.Z));
        return exposed(boxes, patchCenter, outside) ? patchCenter : closest;
    }

    private static double patchCenter(List<AxisAlignedBB> boxes, AxisAlignedBB face, Direction side, Vector3d point,
        Vector3d outside, Direction.Axis axis) {
        Direction.Axis normal = side.func_176740_k();
        double hit = point.func_216370_a(axis);
        if (normal == axis) {
            return hit;
        }
        double plane = point.func_216370_a(normal) + outside.func_216370_a(normal);
        double min = face.func_197745_a(axis), max = face.func_197742_b(axis);
        for (AxisAlignedBB box : boxes) {
            if (box.func_197745_a(normal) <= plane && box.func_197742_b(normal) > plane) {
                double low = box.func_197745_a(axis), high = box.func_197742_b(axis);
                if (low > hit) {
                    max = Math.min(max, low);
                }
                if (high <= hit) {
                    min = Math.max(min, high);
                }
            }
        }
        return (min + max) * .5;
    }

    private static boolean exposed(List<AxisAlignedBB> boxes, Vector3d point, Vector3d outside) {
        Vector3d probe = point.func_178787_e(outside);
        for (AxisAlignedBB box : boxes) {
            if (box.func_72318_a(probe)) {
                return false;
            }
        }
        return true;
    }

    private static Vector3d facePoint(AxisAlignedBB box, Direction side, Vector3d point) {
        return new Vector3d(faceCoordinate(box, side, point, Direction.Axis.X), faceCoordinate(box, side, point, Direction.Axis.Y),
            faceCoordinate(box, side, point, Direction.Axis.Z));
    }

    private static double faceCoordinate(AxisAlignedBB box, Direction side, Vector3d point, Direction.Axis axis) {
        double min = box.func_197745_a(axis), max = box.func_197742_b(axis);
        if (side.func_176740_k() == axis) {
            return side.func_176743_c() == Direction.AxisDirection.POSITIVE ? max : min;
        }
        return Math.max(min, Math.min(max, point.func_216370_a(axis)));
    }

    Vector3d sculpturePoint(PanelFrame frame) {
        double x = coordinate(Direction.Axis.X, offset.field_72450_a) * frame.localBox.func_216364_b();
        double y = coordinate(Direction.Axis.Y, offset.field_72448_b) * frame.localBox.func_216360_c();
        double z = coordinate(Direction.Axis.Z, offset.field_72449_c) * frame.localBox.func_216362_d();
        return new Vector3d(x, y, z);
    }

    PistonPose.Surface sculptureSurface(PanelFrame frame, Vector3d localPoint, boolean coated) {
        Vector3d normal = PropGeometry.rotate(frame.rotation, direction()).func_72432_b();
        Vector3d point = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, localPoint));
        Quaternion rotation = new Quaternion(frame.rotation);
        rotation.func_195890_a(PistonPose.align(direction()));
        return new PistonPose.Surface(coated ? point.func_178787_e(normal.func_186678_a(PanelGel.THICKNESS)) : point, normal, rotation);
    }

    private double coordinate(Direction.Axis axis, double fraction) {
        return side.func_176740_k() == axis ? (side.func_176743_c() == Direction.AxisDirection.POSITIVE ? 1 : 0) : fraction;
    }

    private Vector3d direction() {
        return Vector3d.func_237491_b_(side.func_176730_m());
    }

    private static double fraction(double coordinate, double size) {
        return Math.max(0, Math.min(1, coordinate / size));
    }

    CompoundNBT write() {
        CompoundNBT tag = new CompoundNBT();
        tag.func_74772_a("Block", block.func_218275_a());
        tag.func_74768_a("Face", side.func_176745_a());
        tag.func_74780_a("X", offset.field_72450_a);
        tag.func_74780_a("Y", offset.field_72448_b);
        tag.func_74780_a("Z", offset.field_72449_c);
        tag.func_74757_a("Sculpture", sculpture);
        return tag;
    }

    static PistonAnchor read(CompoundNBT tag) {
        if (!tag.func_150297_b("Block", 4) || !tag.func_150297_b("Face", 99)
            || !tag.func_150297_b("X", 99) || !tag.func_150297_b("Y", 99) || !tag.func_150297_b("Z", 99)) {
            return null;
        }
        int face = tag.func_74762_e("Face");
        boolean sculpture = tag.func_74767_n("Sculpture");
        Vector3d offset = new Vector3d(tag.func_74769_h("X"), tag.func_74769_h("Y"), tag.func_74769_h("Z"));
        if (face < 0 || face > 5 || !valid(offset.field_72450_a, sculpture) || !valid(offset.field_72448_b, sculpture)
            || !valid(offset.field_72449_c, sculpture)) {
            return null;
        }
        return new PistonAnchor(BlockPos.func_218283_e(tag.func_74763_f("Block")), Direction.func_82600_a(face), offset, sculpture);
    }

    private static boolean valid(double value, boolean sculpture) {
        return sculpture ? value >= 0 && value <= 1 : value >= -2 && value <= 3;
    }
}
