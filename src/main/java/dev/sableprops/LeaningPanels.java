package dev.sableprops;

import net.mcreator.portalmodmod.block.AbsorbableLeaningBlock;
import net.mcreator.portalmodmod.block.AbsorbableLeaningPartBlock;
import net.mcreator.portalmodmod.block.LeaningShape;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalBlock;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

public final class LeaningPanels {
    private LeaningPanels() {}

    public static BlockPos owner(BlockState state, BlockPos pos) {
        if (state.func_177230_c() instanceof AbsorbableLeaningPartBlock) {
            return AbsorbableLeaningPartBlock.ownerOf(state, pos);
        }
        return state.func_177230_c() instanceof AbsorbableLeaningBlock ? pos : null;
    }

    static PanelFrame frame(BlockState state, BlockPos pos) {
        LeaningShape shape = LeaningShape.of(state.func_177230_c());
        if (shape == null) {
            return null;
        }
        Direction facing = state.func_177229_b(HorizontalBlock.field_185512_D);
        Vector3d normal = LeaningShape.normal(facing);
        Vector3d up = LeaningShape.up(facing);
        Vector3d center = Vector3d.func_237491_b_(pos).func_178787_e(shape.centre(facing));
        double across = shape == LeaningShape.LARGE ? 1 : .5;
        double along = shape == LeaningShape.PLATE ? .5 : 1;
        return new PanelFrame(center, Rotations.fromAxes(normal.func_72431_c(up), normal, up),
            new AxisAlignedBB(-across, -.03125, -along, across, .03125, along));
    }

    public static PanelMotion.PanelFrameView localFrame(BlockState state) {
        PanelFrame frame = frame(state, BlockPos.field_177992_a);
        return frame == null ? null : new PanelMotion.PanelFrameView(frame.center, frame.rotation, frame.localBox);
    }

    public static AxisAlignedBB renderBounds(BlockState state, BlockPos pos) {
        PanelFrame frame = frame(state, pos);
        return frame == null ? null : frame.bounds().func_186662_g(PanelGel.THICKNESS + .002);
    }

    public static void track(World world, BlockPos pos, PanelGel gel) {
        PanelFrame frame = frame(world.func_180495_p(pos), pos);
        if (frame != null) {
            PanelMotion.trackLeaning(world, pos, frame, gel);
        }
    }
}
