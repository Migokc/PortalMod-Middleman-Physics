package dev.sableprops;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.cubedropper.*;

final class SculptureToolsGameProbe {
    static void check(ServerWorld world,BlockPos origin,FakePlayer player) {
        world.func_180501_a(origin,Sculpture.state(),2);
        Sculpture.Tile tile=Sculpture.at(world,origin);
        tile.setAnimation(SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,64).with(SculptureTransform.SIZE,2,64),null);
        BlockState stone=Blocks.field_150348_b.func_176223_P(),wool=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft:white_wool")).func_176223_P(),gold=Blocks.field_150340_R.func_176223_P();
        SculptureSquare first=new SculptureSquare(Direction.UP,1,1);
        require(tile.fill(first,wool,0,square->true),"Whole-face fill failed");
        for(int v=1;v<=2;v++) for(int u=1;u<=2;u++) tile.setMaterial(new SculptureSquare(Direction.UP,u,v),stone,Direction.UP);
        tile.setMaterial(new SculptureSquare(Direction.UP,0,0),stone,Direction.UP);
        require(tile.fill(first,gold,1,square->true),"Connected fill failed");
        require(tile.material(new SculptureSquare(Direction.UP,2,2))==gold,"Connected 2x2 patch was not filled");
        require(tile.material(new SculptureSquare(Direction.UP,0,0))==stone,"Connected fill crossed a diagonal");
        require(tile.material(new SculptureSquare(Direction.UP,3,3))==wool,"Connected fill escaped its material boundary");
        require(tile.material(new SculptureSquare(Direction.DOWN,1,1))==null,"Face fill painted the opposite face");
        CompoundNBT before=tile.func_189517_E_();
        require(!tile.fill(first,stone,0,square->square.u!=3),"Fill bypassed a protected square");
        require(tile.material(first)==gold,"Rejected fill partially changed the face");
        tile.fill(first,stone,2,square->true);
        tile.setAnimation(tile.transform().with(SculptureTransform.SIZE,0,96),null);
        require(tile.material(new SculptureSquare(Direction.UP,5,2))==stone,"Face default did not cover newly scaled tiles");
        require(tile.material(new SculptureSquare(Direction.DOWN,5,2))==null,"Face default leaked to another face");
        tile.fill(first,gold,3,square->true);
        CompoundNBT saved=tile.func_189517_E_();
        Sculpture.Tile loaded=new Sculpture.Tile();loaded.func_230337_a_(Sculpture.state(),saved);
        require(loaded.material(new SculptureSquare(Direction.EAST,0,0))==gold,"All-face defaults did not persist");
        tile.restoreMaterials(before);
        require(tile.material(first)==gold&&tile.material(new SculptureSquare(Direction.UP,3,3))==wool,"Cancel did not restore per-tile materials");
        require(tile.material(new SculptureSquare(Direction.UP,5,2))==null,"Cancel retained expanded defaults");
        world.func_180501_a(origin,Blocks.field_150350_a.func_176223_P(),2);
        dropper(world,origin.func_177982_a(8,0,0),player);
        System.out.println("SCULPTURE_TOOLS_SERVER_PASS face/region/default fills, scaled defaults, NBT, atomic permission checks, preview rollback, dropper assignment and recovery");
    }
    private static void dropper(ServerWorld world,BlockPos pos,FakePlayer player) {
        CubeDropperBlock block=(CubeDropperBlock)ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod:cube_dropper"));
        BlockState seed=block.func_176223_P();
        java.util.Map<BlockPos,BlockState> parts=block.getOtherParts(seed,pos);
        parts.put(pos,seed);
        // Suppress neighbor validation until the complete multiblock exists.
        parts.forEach((where,state)->world.func_180501_a(where,state,2));
        BlockPos main=block.getMainPosition(seed,pos);
        CubeDropperTileEntity dropper=(CubeDropperTileEntity)world.func_175625_s(main);
        require(dropper!=null,"Dropper fixture missing controller");
        player.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+3,pos.func_177952_p()+.5);
        player.func_226284_e_(true);player.field_71075_bZ.field_75098_d=true;
        ItemStack stack=SculptureCube.item();player.func_184611_a(Hand.MAIN_HAND,stack);
        for(BlockPos part:parts.keySet()) {
            BlockRayTraceResult hit=new BlockRayTraceResult(Vector3d.func_237489_a_(part).func_72441_c(0,.5,0),Direction.UP,part,false);
            require(SculptureCube.place(new ItemUseContext(player,Hand.MAIN_HAND,hit)).func_226246_a_(),"Assignment failed on dropper part");
            require(dropper.getEntityType().orElse(null)==SculptureCube.type,"Dropper did not save Sculpture cube type");
            require(stack.func_190916_E()==1,"Creative dropper assignment consumed the item");
        }
        CompoundNBT nbt=dropper.func_189515_b(new CompoundNBT());
        CubeDropperTileEntity restored=new CubeDropperTileEntity();restored.func_230337_a_(seed,nbt);
        require(restored.getEntityType().orElse(null)==SculptureCube.type,"Dropper cube configuration did not serialize");
        dropper.addEntity();
        require(!world.func_175647_a(SculptureCube.class,new AxisAlignedBB(pos).func_186662_g(6),e->true).isEmpty(),"Configured dropper did not spawn the Sculpture cube");
        dropper.dropEgg();
        require(world.func_175647_a(ItemEntity.class,new AxisAlignedBB(main).func_186662_g(3),e->SculptureCube.held(e.func_92059_d())).size()>0,"Dropper did not return the Sculpture item");
        dropper.removeAllEntities();dropper.removeEntityNBT();
        parts.keySet().forEach(where->world.func_180501_a(where,Blocks.field_150350_a.func_176223_P(),2));
    }
    private static void require(boolean value,String message) {if(!value) throw new AssertionError(message);}
}
