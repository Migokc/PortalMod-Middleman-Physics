package dev.sableprops;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.EmptyBlockReader;
import net.minecraft.util.Direction;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

final class PanelAttachments {
    private List<Object> previous = new ArrayList<>();
    private final List<Piece> pieces = new ArrayList<>();
    long revision;

    List<Piece> geometry(PanelLinkedBlocks linked) {
        int index = 0;
        boolean changed = false;
        for (PanelLinkedBlocks.Link link : linked.getLinks()) {
            if (link.isDrawn()) {
                changed |= index + 1 >= previous.size() || previous.get(index) != link
                    || previous.get(index + 1) != link.getState();
                index += 2;
            }
        }
        if (changed || index != previous.size()) {
            previous.clear();
            for (PanelLinkedBlocks.Link link : linked.getLinks()) {
                if (link.isDrawn()) {
                    previous.add(link);
                    previous.add(link.getState());
                }
            }
            rebuild(linked);
            revision++;
        }
        return pieces;
    }

    private void rebuild(PanelLinkedBlocks linked) {
        Map<List<Long>, Group> groups = new LinkedHashMap<>();
        pieces.clear();
        for (PanelLinkedBlocks.Link link : linked.getLinks()) {
            if (!link.isDrawn()) {
                continue;
            }
            double[] frame = link.getLocal();
            if (link.getState().func_177230_c() instanceof AbstractGelBlock) {
                GelType material = GelType.surface(link.getState().func_177230_c());
                for (Direction side : Direction.values()) {
                    if (link.getState().func_177229_b(AbstractGelBlock.STATES.get(side))) {
                        for (AxisAlignedBB box : AbstractGelBlock.SHAPES.get(side).getShape().func_197756_d()) {
                            Vector3d outward = Vector3d.func_237491_b_(side.func_176734_d().func_176730_m());
                            pieces.add(new Piece(frame, box, Arrays.asList(link, box), material, outward, link.getState().func_177230_c()));
                        }
                    }
                }
                continue;
            }
            List<Long> orientation = new ArrayList<>(9);
            for (int i = 3; i < frame.length; i++) {
                orientation.add(Math.round(frame[i] * 100_000));
            }
            Group group = groups.computeIfAbsent(orientation, key -> new Group(frame));
            Vector3d origin = new Vector3d(frame[0], frame[1], frame[2]);
            group.add(origin, link.getState().func_196952_d(EmptyBlockReader.INSTANCE, BlockPos.field_177992_a));
        }
        groups.forEach((orientation, group) -> {
            for (AxisAlignedBB box : group.shape.func_197753_c().func_197756_d()) {
                pieces.add(new Piece(group.frame, box, Arrays.asList(orientation, box), GelType.NONE, null, null));
            }
        });
    }

    private static final class Group {
        final double[] frame;
        final Vector3d x, y, z;
        VoxelShape shape = VoxelShapes.func_197880_a();

        Group(double[] orientation) {
            frame = orientation.clone();
            Arrays.fill(frame, 0, 3, 0);
            x = new Vector3d(frame[3], frame[4], frame[5]);
            y = new Vector3d(frame[6], frame[7], frame[8]);
            z = new Vector3d(frame[9], frame[10], frame[11]);
        }

        void add(Vector3d origin, VoxelShape block) {
            // Keep shared faces coincident without filling gaps between attached blocks.
            double dx = Math.rint(origin.func_72430_b(x) * 100_000) / 100_000;
            double dy = Math.rint(origin.func_72430_b(y) * 100_000) / 100_000;
            double dz = Math.rint(origin.func_72430_b(z) * 100_000) / 100_000;
            shape = VoxelShapes.func_197872_a(shape, block.func_197751_a(dx, dy, dz));
        }
    }

    static final class Piece {
        final double[] frame;
        final AxisAlignedBB box;
        final Object key;
        final GelType material;
        final Vector3d outward;
        final Block gelBlock;

        Piece(double[] frame, AxisAlignedBB box, Object key, GelType material, Vector3d outward, Block gelBlock) {
            this.frame = frame;
            this.box = box;
            this.key = key;
            this.material = material;
            this.outward = outward;
            this.gelBlock = gelBlock;
        }
    }
}
