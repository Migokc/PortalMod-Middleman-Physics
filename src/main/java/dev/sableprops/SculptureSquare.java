package dev.sableprops;

import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;

public final class SculptureSquare {
    private static final int LIMIT = SculptureTransform.MAX_PIXELS / 16;
    public static final int KEY_LIMIT = 6 * LIMIT * LIMIT;

    public final Direction side;
    public final int u, v;

    public SculptureSquare(Direction side, int u, int v) {
        this.side = side;
        this.u = u;
        this.v = v;
    }

    public int key() {
        return (side.func_176745_a() * LIMIT + v) * LIMIT + u;
    }

    public static SculptureSquare fromKey(int key) {
        return new SculptureSquare(Direction.func_82600_a(key / (LIMIT * LIMIT)), key % LIMIT, key / LIMIT % LIMIT);
    }

    public int width(AxisAlignedBB box) {
        return count(box, uAxis());
    }

    public int height(AxisAlignedBB box) {
        return count(box, vAxis());
    }

    public boolean exists(AxisAlignedBB box) {
        return u >= 0 && v >= 0 && u < width(box) && v < height(box);
    }

    public static SculptureSquare at(AxisAlignedBB box, Direction side, Vector3d local) {
        SculptureSquare axes = new SculptureSquare(side, 0, 0);
        return new SculptureSquare(side, index(component(local, axes.uAxis()), axes.width(box)),
            index(component(local, axes.vAxis()), axes.height(box)));
    }

    public AxisAlignedBB bounds(AxisAlignedBB body, double thickness) {
        int depth = axis(), across = uAxis(), vertical = vAxis();
        double[] low = new double[3], high = new double[3];
        low[across] = u;
        high[across] = Math.min(u + 1, extent(body, across));
        low[vertical] = v;
        high[vertical] = Math.min(v + 1, extent(body, vertical));
        if (positive()) {
            low[depth] = extent(body, depth);
            high[depth] = low[depth] + thickness;
        } else {
            low[depth] = -thickness;
        }
        return new AxisAlignedBB(low[0], low[1], low[2], high[0], high[1], high[2]);
    }

    BlockPos backing(AxisAlignedBB body) {
        int[] xyz = new int[3];
        xyz[uAxis()] = u;
        xyz[vAxis()] = v;
        xyz[axis()] = positive() ? count(body, axis()) - 1 : 0;
        return new BlockPos(xyz[0], xyz[1], xyz[2]);
    }

    static SculptureSquare exterior(AxisAlignedBB body, BlockPos backing, Direction side) {
        SculptureSquare axes = new SculptureSquare(side, component(backing, uAxis(side)), component(backing, vAxis(side)));
        return axes.exists(body) && axes.backing(body).equals(backing) ? axes : null;
    }

    static boolean contains(AxisAlignedBB body, BlockPos cell) {
        return cell.func_177958_n() >= 0 && cell.func_177958_n() < count(body, 0)
            && cell.func_177956_o() >= 0 && cell.func_177956_o() < count(body, 1)
            && cell.func_177952_p() >= 0 && cell.func_177952_p() < count(body, 2);
    }

    public SculptureSquare neighbor(Direction neighbor) {
        BlockPos delta = BlockPos.field_177992_a.func_177972_a(neighbor);
        return new SculptureSquare(side, u + component(delta, uAxis()), v + component(delta, vAxis()));
    }

    public static int uAxis(Direction side) {
        return side.func_176740_k() == Direction.Axis.X ? 1 : 0;
    }

    public static int vAxis(Direction side) {
        return side.func_176740_k() == Direction.Axis.Z ? 1 : 2;
    }

    private int axis() {
        return side.func_176740_k().ordinal();
    }

    private int uAxis() {
        return uAxis(side);
    }

    private int vAxis() {
        return vAxis(side);
    }

    private boolean positive() {
        return side.func_176743_c() == Direction.AxisDirection.POSITIVE;
    }

    private static int count(AxisAlignedBB box, int axis) {
        return (int) Math.ceil(extent(box, axis));
    }

    private static double extent(AxisAlignedBB box, int axis) {
        return axis == 0 ? box.func_216364_b() : axis == 1 ? box.func_216360_c() : box.func_216362_d();
    }

    private static int index(double value, int count) {
        return Math.max(0, Math.min(count - 1, (int) Math.floor(value)));
    }

    private static double component(Vector3d vector, int axis) {
        return axis == 0 ? vector.field_72450_a : axis == 1 ? vector.field_72448_b : vector.field_72449_c;
    }

    private static int component(BlockPos pos, int axis) {
        return axis == 0 ? pos.func_177958_n() : axis == 1 ? pos.func_177956_o() : pos.func_177952_p();
    }
}
