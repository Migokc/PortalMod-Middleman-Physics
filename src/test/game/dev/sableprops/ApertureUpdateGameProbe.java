package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.blocks.PortalableBlock;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import org.lex.apertureprops.entity.PortalPlacementHelperEntity;

/** Exercises AP's replacement helper API and the removed slanted-spawner path. */
final class ApertureUpdateGameProbe {
    static void check(ServerWorld world, BlockPos pos) throws Exception {
        world.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
        Sculpture.Tile tile = (Sculpture.Tile) world.func_175625_s(pos);
        tile.setAnimation(new SculptureTransform(64,64,16,0,0,0,0,25,15,32,32,8), null);
        BlockState portable = ForgeRegistries.BLOCKS.getValues().stream().map(block -> block.func_176223_P())
            .filter(state -> PortalableBlock.isPortalable(state, Direction.SOUTH, world)).findFirst().get();
        for (int u=0; u<4; u++) for (int v=0; v<4; v++)
            tile.setMaterial(new SculptureSquare(Direction.SOUTH,u,v),portable,Direction.SOUTH);
        tile.func_73660_a(); tile.func_73660_a();
        Vector3d normal = tile.normal(Direction.SOUTH);
        Vector3d face = tile.frame().hull().center.func_178787_e(normal.func_186678_a(.5));
        Vector3d from = face.func_178787_e(normal.func_186678_a(4));
        Sculpture.Hit hit = Sculpture.trace(world,from,face.func_178788_d(normal),1);
        require(hit != null, "Missing rotated Sculpture face");
        LinkedPanelPortals.Face target = LinkedPanelPortals.target(world,hit.func_216347_e(),hit.func_216354_b());
        require(target != null, "Missing linked portal target");
        PortalEntity portal = LinkedPanelPortals.place(world,target,hit.func_216347_e(),Direction.UP,PortalEnd.PRIMARY,"blue",UUID.randomUUID());
        require(portal != null && PropPortals.normal(portal).func_72430_b(normal) > .9999,
            "Angled portal did not retain its native frame with AP present");
        portal.func_70106_y();
        FakePlayer player = FakePlayerFactory.get(world,new GameProfile(UUID.randomUUID(),"APHelperTest"));
        player.field_71075_bZ.field_75098_d = true;
        player.func_184611_a(Hand.MAIN_HAND,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("apertureprops:portal_placement_helper"))));
        SculpturePortalHelpers.place(player,Hand.MAIN_HAND,hit);
        PortalPlacementHelperEntity helper = world.func_217357_a(PortalPlacementHelperEntity.class,tile.frame().bounds().func_186662_g(2)).get(0);
        try {
            require(helper.getAnchor().equals(pos), "AP helper lost its Sculpture anchor");
            helper.func_70071_h_();
            require(helper.func_70089_S(), "AP helper rejected its Sculpture mount");
            require(helper.getMountSlopeSurface() != null, "AP helper lost the transformed surface");
            BlockRayTraceResult snapped = SculpturePortalHelpers.snap(world,from,hit);
            require(snapped.func_216347_e().func_72436_e(helper.getTargetSurface()) < 1e-8, "AP helper snap missed its mounted surface");
            CompoundNBT saved = new CompoundNBT(); helper.func_189511_e(saved);
            PortalPlacementHelperEntity copy = new PortalPlacementHelperEntity(world); copy.func_70020_e(saved);
            require(copy.getAnchor().equals(pos) && copy.getMountSlopeSurface() != null,"AP helper mount did not survive NBT");
        } finally { helper.func_70106_y(); world.func_180501_a(pos, net.minecraft.block.Blocks.field_150350_a.func_176223_P(), 2); }
    }
    private static void require(boolean yes,String message) {if(!yes) throw new AssertionError(message);}
}
