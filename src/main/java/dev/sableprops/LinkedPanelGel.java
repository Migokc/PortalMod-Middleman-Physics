package dev.sableprops;

import dev.sableprops.mixin.PanelLinkAccess;
import dev.sableprops.mixin.PanelLinksAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import net.mcreator.portalmodmod.block.TubeGelSplat;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.EmptyBlockReader;
import net.minecraft.world.World;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

public final class LinkedPanelGel {
    private static final AxisAlignedBB CELL = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

    private LinkedPanelGel() {}

    public static boolean isGel(Link link) {
        return link.getState().func_177230_c() instanceof AbstractGelBlock;
    }

    public interface Owner {
        void sableprops$syncLinks();
    }

    public static void adoptAtRest(AnimatedPanelTileEntity panel) {
        PanelLinkedBlocks links = panel.getLinkedBlocks();
        if (!links.isAtRest() || links.isEmpty()) {
            return;
        }
        World world = panel.func_145831_w();
        BlockPos origin = panel.func_174877_v();
        List<BlockPos> gels = new ArrayList<>();
        for (Link link : links.getLinks()) {
            BlockPos offset = ((PanelLinkAccess) (Object) link).sableprops$realOffset();
            if (offset == null || isGel(link)) {
                continue;
            }
            BlockPos backing = origin.func_177971_a(offset);
            if (world.func_180495_p(backing).func_177230_c() != link.getState().func_177230_c()) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos cell = backing.func_177972_a(side);
                if (!world.func_175667_e(cell) || gels.contains(cell)) {
                    continue;
                }
                BlockState state = world.func_180495_p(cell);
                if (state.func_177230_c() instanceof AbstractGelBlock
                    && state.func_177229_b(AbstractGelBlock.STATES.get(side.func_176734_d()))) {
                    gels.add(cell);
                }
            }
        }
        for (BlockPos cell : gels) {
            BlockState gel = world.func_180495_p(cell);
            BlockState moving = linkedFaces(links, world, origin, cell, gel);
            if (moving.func_196958_f()) {
                continue;
            }
            Link existing = links.linkAt(origin, cell);
            if (existing != null && !isGel(existing)) {
                continue;
            }
            if (existing != null && moving == gel && existing.getState().func_177230_c() == gel.func_177230_c()) {
                continue;
            }
            if (existing != null) {
                links.unlink(panel, existing);
            }
            links.link(panel, cell);
            if (moving != gel) {
                Link split = links.linkAt(origin, cell);
                if (split != null) {
                    PanelLinkAccess target = (PanelLinkAccess) (Object) split;
                    // Leave the other faces in the world. Their normal neighbor updates remove the moved faces.
                    target.sableprops$state(moving);
                    target.sableprops$realOffset(null);
                }
            }
        }
    }

    private static BlockState linkedFaces(PanelLinkedBlocks links, World world, BlockPos origin, BlockPos cell, BlockState state) {
        BlockState moving = state;
        for (Direction side : Direction.values()) {
            if (state.func_177229_b(AbstractGelBlock.STATES.get(side))) {
                BlockPos backing = cell.func_177972_a(side);
                Link link = links.linkAt(origin, backing);
                if (link == null || isGel(link) || world.func_180495_p(backing).func_177230_c() != link.getState().func_177230_c()) {
                    moving = AbstractGelBlock.removeSide(side, moving);
                    if (moving.func_196958_f()) {
                        break;
                    }
                }
            }
        }
        return moving;
    }

    public static BlockState mergeFaces(BlockState gel, BlockState existing) {
        if (gel.func_177230_c() != existing.func_177230_c()) {
            return gel;
        }
        for (Direction side : Direction.values()) {
            if (existing.func_177229_b(AbstractGelBlock.STATES.get(side))) {
                gel = AbstractGelBlock.addSide(side, gel);
            }
        }
        return gel;
    }

    public static BlockState rotate(BlockState state, int[] turn) {
        BlockState result = state;
        for (Direction direction : Direction.values()) {
            int x = direction.func_82601_c(), y = direction.func_96559_d(), z = direction.func_82599_e();
            Direction rotated = Direction.func_210769_a(turn[0] * x + turn[3] * y + turn[6] * z,
                turn[1] * x + turn[4] * y + turn[7] * z, turn[2] * x + turn[5] * y + turn[8] * z);
            result = result.func_206870_a(AbstractGelBlock.STATES.get(rotated), state.func_177229_b(AbstractGelBlock.STATES.get(direction)));
        }
        return result;
    }

    static PanelGel.Hit trace(World world, Map.Entry<BlockPos, PanelMotion.Sweep> entry, PanelFrame pose,
        Vector3d from, Vector3d to, double limit, AxisAlignedBB ray) {
        TileEntity tile = world.func_175625_s(entry.getKey());
        if (!(tile instanceof AnimatedPanelTileEntity) || !entry.getValue().bounds.func_72326_a(ray)) {
            return null;
        }
        PanelGel.Hit closest = null;
        double distance = to.func_72438_d(from);
        for (Link link : ((AnimatedPanelTileEntity) tile).getLinkedBlocks().getLinks()) {
            if (!link.isDrawn() || isGel(link)) {
                continue;
            }
            PanelFrame frame = pose.attachment(link.getLocal(), CELL);
            Vector3d point = PropGeometry.clip(frame.localBox, frame.center, frame.rotation, from, to).orElse(null);
            if (point == null) {
                continue;
            }
            double fraction = point.func_72438_d(from) / distance;
            if (fraction < limit) {
                Vector3d local = frame.localPoint(point);
                Direction face = Direction.func_210769_a(local.field_72450_a, local.field_72448_b, local.field_72449_c);
                if (holdsGel(link, face)) {
                    closest = new PanelGel.Hit(entry.getKey(), point, fraction, link, face,
                        PropGeometry.rotate(frame.rotation, unit(face)));
                    limit = fraction;
                }
            }
        }
        return closest;
    }

    static boolean holdsGel(Link support, Direction face) {
        return Block.func_208061_a(support.getState().func_196952_d(EmptyBlockReader.INSTANCE, BlockPos.field_177992_a), face);
    }

    static Block current(AnimatedPanelTileEntity panel, Link support, Direction face) {
        Link gel = at(panel.getLinkedBlocks(), offset(support.getLocal(), unit(face)));
        return gel != null && gel.isDrawn() && isGel(gel) && gel.getState().func_177229_b(AbstractGelBlock.STATES.get(
            relativeFace(support.getLocal(), gel.getLocal(), face.func_176734_d())))
            ? gel.getState().func_177230_c() : null;
    }

    static boolean change(AnimatedPanelTileEntity panel, Link support, Direction face, Block block) {
        PanelLinkedBlocks links = panel.getLinkedBlocks();
        if (!support.isDrawn() || !links.getLinks().contains(support) || !holdsGel(support, face)) {
            return false;
        }
        double[] frame = offset(support.getLocal(), unit(face));
        Link gel = at(links, frame);
        if (gel != null && (!isGel(gel) || !gel.isDrawn()) || block == null && gel == null) {
            return false;
        }
        Direction side = gel == null ? face.func_176734_d() : relativeFace(support.getLocal(), gel.getLocal(), face.func_176734_d());
        BlockState before = gel == null ? Blocks.field_150350_a.func_176223_P() : gel.getState();
        BlockState after = paintFace(before, side, block);
        if (after == before) {
            return false;
        }
        if (after.func_196958_f()) {
            links.unlink(panel, gel);
        } else {
            if (gel == null) {
                PanelLinksAccess data = (PanelLinksAccess) (Object) links;
                int id = data.sableprops$nextId();
                data.sableprops$links().add(PanelLinkAccess.sableprops$create(id, after, frame));
                data.sableprops$nextId(id + 1);
            } else {
                ((PanelLinkAccess) (Object) gel).sableprops$state(after);
            }
            ((Owner) (Object) panel).sableprops$syncLinks();
        }
        LinkedPanelPortals.Panels.coatingChanged(panel, support, face);
        return true;
    }

    static BlockState paintFace(BlockState before, Direction side, Block block) {
        if (block == null) {
            return AbstractGelBlock.removeSide(side, before);
        }
        BlockState state = block.func_176223_P();
        for (Direction direction : Direction.values()) {
            boolean present = direction == side || before.func_177230_c() instanceof AbstractGelBlock
                && before.func_177229_b(AbstractGelBlock.STATES.get(direction));
            state = state.func_206870_a(AbstractGelBlock.STATES.get(direction), present);
        }
        return state;
    }

    static boolean splash(AnimatedPanelTileEntity panel, Link support, Direction face, Block material) {
        double[] frame = support.getLocal();
        PanelLinkedBlocks links = panel.getLinkedBlocks();
        List<int[]> coats = TubeGelSplat.coats(0, 0, 0, face.func_176745_a(), new TubeGelSplat.Cells() {
            private Link link(int x, int y, int z) {
                return at(links, offset(frame, new Vector3d(x, y, z)));
            }

            @Override
            public boolean solid(int x, int y, int z) {
                Link backing = link(x, y, z);
                return backing != null && backing.isDrawn() && !isGel(backing);
            }

            @Override
            public boolean holdsGel(int x, int y, int z) {
                Link gel = link(x, y, z);
                return gel == null || gel.isDrawn() && isGel(gel);
            }

            @Override
            public boolean fullFace(int x, int y, int z, int side) {
                Link backing = link(x, y, z);
                return backing != null && LinkedPanelGel.holdsGel(backing, relativeFace(frame, backing.getLocal(), Direction.func_82600_a(side)));
            }

            @Override
            public boolean portalled(int x, int y, int z, int side) {
                return false;
            }
        });
        boolean changed = false;
        for (int[] coat : coats) {
            Direction side = Direction.func_82600_a(coat[3]);
            Vector3d backing = new Vector3d(coat[0], coat[1], coat[2]).func_178787_e(unit(side));
            Link link = at(links, offset(frame, backing));
            if (link != null) {
                changed |= change(panel, link, relativeFace(frame, link.getLocal(), side.func_176734_d()), material);
            }
        }
        return changed;
    }

    private static Link at(PanelLinkedBlocks links, double[] frame) {
        double[] center = PanelLinkedBlocks.center(frame);
        for (Link link : links.getLinks()) {
            double[] candidate = PanelLinkedBlocks.center(link.getLocal());
            if (Math.abs(candidate[0] - center[0]) < .035 && Math.abs(candidate[1] - center[1]) < .035
                && Math.abs(candidate[2] - center[2]) < .035) {
                return link;
            }
        }
        return null;
    }

    static double[] offset(double[] frame, Vector3d cells) {
        double[] target = frame.clone();
        for (int axis = 0; axis < 3; axis++) {
            target[axis] += frame[3 + axis] * cells.field_72450_a + frame[6 + axis] * cells.field_72448_b
                + frame[9 + axis] * cells.field_72449_c;
        }
        return target;
    }

    static Direction relativeFace(double[] from, double[] to, Direction face) {
        double[] shifted = offset(from, unit(face));
        double x = shifted[0] - from[0], y = shifted[1] - from[1], z = shifted[2] - from[2];
        return Direction.func_210769_a(x * to[3] + y * to[4] + z * to[5],
            x * to[6] + y * to[7] + z * to[8], x * to[9] + y * to[10] + z * to[11]);
    }

    private static Vector3d unit(Direction face) {
        return Vector3d.func_237491_b_(face.func_176730_m());
    }
}
