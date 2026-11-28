package dev.sableprops;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.PanelPlateSupportBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.server.ServerWorld;

final class PanelCollisions {
    private PanelCollisions() {}

    static VoxelShape shape(ServerWorld world, BlockPos pos, BlockState state) {
        return shape(world, pos, state, null);
    }

    static VoxelShape shape(ServerWorld world, BlockPos pos, BlockState state, net.minecraft.entity.Entity entity) {
        if (entity != null && GlacierFields.isField(state)) {
            return GlacierFields.physicsShape(world, pos, state, entity);
        }
        Block block = state.func_177230_c();
        if (LeaningPanels.owner(state, pos) != null) {
            return VoxelShapes.func_197880_a();
        }
        // The block-state cache samples without a tile entity or an owning panel.
        return block instanceof AnimatedPanelBlock || block instanceof PanelPlateSupportBlock
            ? state.func_215685_b(world, pos, ISelectionContext.func_216377_a()) : state.func_196952_d(world, pos);
    }

    static void includeOrigins(ServerWorld world, List<AxisAlignedBB> searches, Set<BlockPos> needed) {
        Set<Chunk> chunks = new HashSet<>();
        List<AxisAlignedBB> reaches = new ArrayList<>(searches.size());
        for (AxisAlignedBB search : searches) {
            AxisAlignedBB reach = search.func_186662_g(PanelPlateSupportBlock.MAX_OFFSET);
            reaches.add(reach);
            int minX = MathHelper.func_76128_c(reach.field_72340_a) >> 4;
            int maxX = MathHelper.func_76128_c(reach.field_72336_d) >> 4;
            int minZ = MathHelper.func_76128_c(reach.field_72339_c) >> 4;
            int maxZ = MathHelper.func_76128_c(reach.field_72334_f) >> 4;
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Chunk chunk = world.func_72863_F().func_225313_a(x, z);
                    if (chunk != null) {
                        chunks.add(chunk);
                    }
                }
            }
        }
        for (Chunk chunk : chunks) {
            for (BlockPos pos : chunk.func_177434_r().keySet()) {
                if (!needed.contains(pos) && chunk.func_180495_p(pos).func_177230_c() instanceof AnimatedPanelBlock) {
                    AxisAlignedBB home = new AxisAlignedBB(pos);
                    if (reaches.stream().anyMatch(home::func_72326_a)) {
                        needed.add(pos);
                    }
                }
            }
        }
    }
}
