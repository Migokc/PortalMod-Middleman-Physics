package dev.sableprops;

import net.minecraft.block.AbstractGlassBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ITag;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.GameType;
import net.minecraft.world.server.ServerWorld;
import net.portalmod.common.entities.TestElementEntity;

final class PropImpacts {
    static final double MIN_DAMAGE_SPEED = 7;
    static final double MIN_GLASS_SPEED = 12;
    private static final ITag<Block> GLASS = BlockTags.createOptional(new ResourceLocation("forge", "glass"));
    private static final ITag<Block> GLASS_PANES = BlockTags.createOptional(new ResourceLocation("forge", "glass_panes"));

    private PropImpacts() {}

    static float damageAt(double speed) {
        return speed >= MIN_DAMAGE_SPEED ? (float) (1 + (speed - MIN_DAMAGE_SPEED) * 0.5) : 0;
    }

    static void hurt(TestElementEntity prop, ServerPlayerEntity player, double speed) {
        if (player.field_70170_p == prop.field_70170_p && player.field_71134_c.func_73081_b() == GameType.SURVIVAL) {
            float damage = damageAt(speed);
            if (damage > 0) {
                player.func_70097_a(new EntityDamageSource("sableprops.prop", prop) {
                    @Override
                    public boolean func_76350_n() {
                        return false;
                    }
                }, damage);
            }
        }
    }

    static boolean glass(BlockState state) {
        Block block = state.func_177230_c();
        ResourceLocation id = block.getRegistryName();
        if (id != null && "portalmodbetterstuff".equals(id.func_110624_b()) && id.func_110623_a().startsWith("aperture_glass")) {
            return false;
        }
        return block instanceof AbstractGlassBlock || block.func_203417_a(GLASS) || block.func_203417_a(GLASS_PANES)
            || (id != null && "minecraft".equals(id.func_110624_b()) && id.func_110623_a().endsWith("glass_pane"));
    }

    static boolean breakGlass(ServerWorld world, Vector3d center, TestElementEntity prop) {
        boolean[] broken = {false};
        BlockPos cell = new BlockPos(center);
        BlockPos.func_239581_a_(new AxisAlignedBB(cell).func_186662_g(0.99)).forEach(pos -> {
            if (world.func_217354_b(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4) && glass(world.func_180495_p(pos))) {
                broken[0] |= world.func_225521_a_(pos, false, prop);
            }
        });
        return broken[0];
    }
}
