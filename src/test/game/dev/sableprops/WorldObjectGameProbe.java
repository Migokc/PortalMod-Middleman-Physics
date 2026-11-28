package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Hand;

final class WorldObjectGameProbe {
    static void check(ServerWorld world, BlockPos pos) throws Exception {
        FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000094"), "MountTest"));
        player.field_71075_bZ.field_75101_c = true;
        player.field_71075_bZ.field_75098_d = true;
        player.func_70107_b(pos.func_177958_n() + .5, pos.func_177956_o() + 1, pos.func_177952_p() + 2);
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 3; y++) for (int z = -2; z <= 2; z++)
            world.func_180501_a(pos.func_177982_a(x, y, z), Blocks.field_150355_j.func_176223_P(), 2);
        world.func_180501_a(pos, Blocks.field_150348_b.func_176223_P(), 2);
        world.func_180501_a(pos.func_177982_a(0, 3, 0), Blocks.field_150348_b.func_176223_P(), 2);
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops:hydraulic_piston")));
        Method select = HydraulicPiston.class.getDeclaredMethod("select", net.minecraft.entity.player.ServerPlayerEntity.class, ItemStack.class, PistonAnchor.class);
        select.setAccessible(true);
        select.invoke(null, player, stack, new PistonAnchor(pos, Direction.UP, new Vector3d(.5, 1, .5), false));
        select.invoke(null, player, stack, new PistonAnchor(pos.func_177982_a(0, 3, 0), Direction.DOWN, new Vector3d(.5, 0, .5), false));
        if (stack.func_179543_a("SablePistonFoot") != null)
            throw new AssertionError("Liquid-filled mount rejected a valid underwater piston");
        if (world.func_180495_p(pos.func_177982_a(0, 1, 0)).func_177230_c() != Blocks.field_150355_j)
            throw new AssertionError("Underwater piston destroyed its liquid");

        HydraulicPiston.Tile piston = HydraulicPiston.at(world, pos.func_177982_a(0, 1, 0));
        require(piston != null && !piston.realSpace(), "Liquid mount must use grid-free storage");
        for (int ends = 0; ends < 4; ends++) {
            piston.configure(6 + ends, true, ends);
            int parts=ends==2?5:4;
            require(piston.pose().frames().size() == parts, "Piston layout has missing physical parts");
            java.util.List<PanelFrame> geometry = piston.pose().frames();
            if (ends == 2 || ends == 3) require(Math.abs(geometry.get(2).localBox.func_216364_b()-geometry.get(3).localBox.func_216364_b())<1e-8,
                "Matching piston ends must have matching rod sections");
            require(geometry.get(0).overlaps(geometry.get(2).bounds()) && geometry.get(1).overlaps(geometry.get(3).bounds()),
                "Telescoping rods do not meet the selected end plates");
            require(PanelMotion.sweeps(world).get(piston.func_174877_v()).parts().size() == parts, "Piston collider missing a model part");
        }
        PistonPose copiedPose=piston.pose();
        piston.r1Stretch(3.25);
        AxisAlignedBBSupport.check(player,piston);
        ItemStack copied=HydraulicPiston.copy(piston,true);
        require(copied.func_179543_a("BlockEntityTag")!=null,"Control-pick did not copy piston NBT");
        BlockPos other=pos.func_177982_a(6,0,0);
        world.func_180501_a(other,Blocks.field_150348_b.func_176223_P(),2);
        world.func_180501_a(other.func_177982_a(0,3,0),Blocks.field_150348_b.func_176223_P(),2);
        player.func_70107_b(other.func_177958_n()+.5,other.func_177956_o()+1,other.func_177952_p()+2);
        select.invoke(null,player,copied,new PistonAnchor(other,Direction.UP,new Vector3d(.5,1,.5),false));
        select.invoke(null,player,copied,new PistonAnchor(other.func_177982_a(0,3,0),Direction.DOWN,new Vector3d(.5,0,.5),false));
        HydraulicPiston.Tile duplicate=HydraulicPiston.at(world,other.func_177984_a());
        require(duplicate!=null && duplicate.width()==9 && duplicate.ends()==3 && duplicate.collisions() && !duplicate.realSpace(),
            "Piston copied settings were not applied at its new mount");
        require(duplicate.r1Stretch()==3.25,"Piston copy lost r1 stretch setting");
        require(duplicate.pose().footJoint.func_72436_e(copiedPose.footJoint)>25,"Copied piston kept its original absolute mounts");
        WorldObject.owner(duplicate).func_70106_y();
        CompoundNBT pistonSave = new CompoundNBT();
        WorldObject pistonOwner = WorldObject.owner(piston);
        require(pistonOwner.func_70039_c(pistonSave),"Minecraft excluded grid-free piston from world saves");
        pistonOwner.func_70106_y();
        WorldObject loaded = (WorldObject)net.minecraft.entity.EntityType.func_220330_a(pistonSave,world).orElseThrow(()->new AssertionError("Native piston entity reload failed"));
        HydraulicPiston.Tile restoredPiston = (HydraulicPiston.Tile) loaded.tile();
        require(restoredPiston.ends() == 3 && restoredPiston.width() == 9 && restoredPiston.collisions(), "Piston configuration lost across save/reload");
        require(restoredPiston.r1Stretch()==3.25,"Piston save/reload lost r1 stretch setting");
        require(restoredPiston.pose() != null, "Piston anchors lost across save/reload");
        loaded.func_70106_y();

        BlockPos anchor = pos.func_177982_a(8, 0, 0);
        world.func_180501_a(anchor, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 3);
        Sculpture.Tile sculpture = (Sculpture.Tile) world.func_175625_s(anchor);
        CompoundNBT oldSave=sculpture.func_189517_E_(); oldSave.func_82580_o("OldShading");
        sculpture.func_230337_a_(sculpture.func_195044_w(),oldSave);
        require(!sculpture.oldShading(),"Existing Sculptures switched away from current shading");
        sculpture.oldShading(true);
        CompoundNBT shadingSave=sculpture.func_189517_E_();
        sculpture.oldShading(false); sculpture.func_230337_a_(sculpture.func_195044_w(),shadingSave);
        require(sculpture.oldShading(),"Old shading was not saved in Sculpture NBT");
        SculptureSquare square = new SculptureSquare(Direction.UP, 0, 0);
        sculpture.setMaterial(square, Blocks.field_150349_c.func_176223_P(), Direction.UP);
        PistonAnchor attachment = new PistonAnchor(anchor, Direction.UP, new Vector3d(.5, 1, .5), true);
        Vector3d attachmentBefore = attachment.resolve(world).point;
        require(WorldObject.space(sculpture, false), "Sculpture could not release its block cell");
        sculpture = Sculpture.at(world, anchor);
        require(sculpture.oldShading(),"Storage conversion lost the shading choice");
        sculpture.oldShading(false);
        require(sculpture != null && !sculpture.realSpace() && world.func_175623_d(anchor), "Grid-free Sculpture still occupies a block cell");
        require(attachment.resolve(world).point.equals(attachmentBefore), "Conversion moved the piston attachment");
        require(sculpture.material(square).func_177230_c() == Blocks.field_150349_c, "Conversion lost assigned tile");
        world.func_180501_a(anchor, Blocks.field_150486_ae.func_176223_P(), 3);
        TileEntity chest = world.func_175625_s(anchor);
        require(chest != null && Sculpture.at(world, anchor) == sculpture, "Real block entity cannot share the original cell");
        require(!WorldObject.space(sculpture, true) && world.func_175625_s(anchor) == chest, "Restoring block space overwrote a real block entity");
        world.func_180501_a(anchor, Blocks.field_150350_a.func_176223_P(), 3);
        Vector3d center = sculpture.frame().bounds().func_189972_c();
        Vector3d from = center.func_72441_c(0, 3, 0), to = center.func_72441_c(0, -3, 0);
        require(Sculpture.trace(world, from, to, 1) != null, "Grid-free Sculpture lost ray solidity");
        sculpture.ghost(true);
        require(!PanelMotion.sweeps(world).containsKey(anchor), "Ghost Sculpture retained collision hulls");
        require(Sculpture.trace(world, from, to, 1) == null, "Ghost Sculpture still blocks system rays");
        player.func_184611_a(Hand.MAIN_HAND, new ItemStack(Blocks.field_150348_b));
        require(Sculpture.traceEditable(player, from, to, 1) != null, "Ghost Sculpture cannot be assigned a material");
        require(WorldObject.space(sculpture, true), "Cleared cell could not regain block storage");
        sculpture = Sculpture.at(world, anchor);
        require(sculpture.realSpace() && sculpture.ghost(), "Reverse conversion lost Ghost setting");
        sculpture.ghost(false);
        require(PanelMotion.sweeps(world).containsKey(anchor), "Turning Ghost off did not restore physical hull");
        // Existing native indicator coordinates must continue addressing a virtual Sculpture.
        BlockPos source = anchor.func_177982_a(3, 0, 0);
        net.minecraft.block.Block indicator = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod_mod:panel_linkage_indicator"));
        if (AddonSupport.portalModMod() && indicator != null) {
            net.minecraft.block.BlockState active = indicator.func_176223_P();
            for (net.minecraft.state.Property<?> property : active.func_206871_b().keySet()) {
                if (property.func_177701_a().equals("powered") || property.func_177701_a().equals("active"))
                    active = setTrue(active, property);
            }
            for (Direction side : Direction.values()) world.func_180501_a(source.func_177972_a(side),
                ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft:redstone_block")).func_176223_P(), 3);
            world.func_180501_a(source, active, 3);
            world.func_180501_a(source, active, 2);
            ((net.mcreator.portalmodmod.block.PanelLinkageIndicatorTileEntity) world.func_175625_s(source))
                .setPanels(java.util.Collections.singleton(anchor));
            System.out.println("WIRELESS_FIXTURE state=" + world.func_180495_p(source)
                + " linked=" + net.mcreator.portalmodmod.block.IndicatorLinks.isLinked(world, anchor)
                + " native=" + net.mcreator.portalmodmod.block.IndicatorLinks.withLinks(new net.portalmod.common.sorted.antline.indicator.IndicatorInfo(0,0), world, anchor).activatedIndicators);
            int before = sculpture.checkIndicators(sculpture.func_195044_w(), world, anchor).activatedIndicators;
            require(before > 0, "Wireless indicator fixture failed to activate before conversion");
            require(WorldObject.space(sculpture, false), "Signal fixture conversion failed");
            sculpture = Sculpture.at(world, anchor);
            int after = sculpture.checkIndicators(sculpture.func_195044_w(), world, anchor).activatedIndicators;
            System.out.println("WIRELESS_CONVERSION before=" + before + " after=" + after + " address=" + sculpture.func_174877_v()
                + " source=" + world.func_180495_p(source) + " linked=" + net.mcreator.portalmodmod.block.IndicatorLinks.isLinked(world, anchor));
            require(after == before,
                "Wireless indicator link did not survive storage conversion");
        }
        System.out.println("WORLD_OBJECT_PASS liquid mounts, four layouts, colliders, save/reload, coexistence, Ghost, links");
    }

    private static final class AxisAlignedBBSupport {
        static void check(FakePlayer player,HydraulicPiston.Tile piston) {
            net.minecraft.util.math.AxisAlignedBB foot=piston.pose().footBounds();
            player.func_70107_b((foot.field_72340_a+foot.field_72336_d)*.5,foot.field_72337_e,(foot.field_72339_c+foot.field_72334_f)*.5);
            player.func_230245_c_(true);
            require(HydraulicPiston.stepSound(player)!=null,"Standing on a solid piston has no native step sound state");
            piston.configure(9,false,3);
            require(HydraulicPiston.stepSound(player)==null,"Non-colliding piston produces footstep sounds");
            piston.configure(9,true,3);
        }
    }

    private static <T extends Comparable<T>> net.minecraft.block.BlockState setTrue(net.minecraft.block.BlockState state, net.minecraft.state.Property<T> property) {
        return property.func_185929_b("true").map(value -> state.func_206870_a(property, value)).orElse(state);
    }
    private static void require(boolean pass, String message) { if (!pass) throw new AssertionError(message); }
}
