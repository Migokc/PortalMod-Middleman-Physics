package dev.sableprops;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.*;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.storage.ChunkSerializer;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;

final class WorldObjectSaveGameProbe {
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        world.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
        Sculpture.Tile tile=(Sculpture.Tile)world.func_175625_s(pos);
        tile.setAnimation(new SculptureTransform(48,8,32,3,5,7,15,25,35,24,4,16),null);
        SculptureSquare square=new SculptureSquare(Direction.UP,1,1);
        tile.setMaterial(square,Blocks.field_150349_c.func_176223_P(),Direction.DOWN);
        tile.setCoat(square,net.portalmod.core.init.BlockInit.REPULSION_GEL.get());
        tile.oldShading(true);
        require(WorldObject.space(tile,false),"Cannot convert Sculpture to grid-free storage");
        tile=Sculpture.at(world,pos);WorldObject owner=WorldObject.owner(tile);
        CompoundNBT expected=tile.func_189517_E_();
        WorldObject restored=null;
        try {
            CompoundNBT engineSave=new CompoundNBT();
            require(owner.func_70039_c(engineSave),"Minecraft excludes the grid-free backing from entity saves");
            world.func_180501_a(pos,Blocks.field_150348_b.func_176223_P(),2);
            CompoundNBT chunk=ChunkSerializer.func_222645_a(world,world.func_175726_f(pos));
            ByteArrayOutputStream disk=new ByteArrayOutputStream();CompressedStreamTools.func_74799_a(chunk,disk);
            CompoundNBT reloaded=CompressedStreamTools.func_74796_a(new ByteArrayInputStream(disk.toByteArray()));
            ListNBT entities=reloaded.func_74775_l("Level").func_150295_c("Entities",10);
            CompoundNBT saved=null;int copies=0;
            for(int i=0;i<entities.size();i++) {
                CompoundNBT entity=entities.func_150305_b(i);
                if("sableprops:world_object".equals(entity.func_74779_i("id"))&&entity.func_74775_l("Decoration").func_74775_l("Tile").func_74762_e("x")==pos.func_177958_n()) {saved=entity;copies++;}
            }
            require(copies==1,"Native chunk save lost or duplicated grid-free Sculpture: "+copies);
            owner.func_70106_y();
            Entity loaded=EntityType.func_220330_a(saved,world).orElse(null);
            require(loaded instanceof WorldObject,"Native entity loader did not restore the backing");
            restored=(WorldObject)loaded;Sculpture.Tile result=(Sculpture.Tile)restored.tile();
            require(result!=null&&!result.realSpace()&&Sculpture.at(world,pos)==result,"Reload did not register the grid-free Sculpture");
            require(PanelMotion.sweeps(world).containsKey(pos),"Reload did not restore Sculpture collision tracking");
            require(expected.equals(result.func_189517_E_()),"Reload changed Sculpture configuration/material/gel NBT");
            require(world.func_180495_p(pos).func_177230_c()==Blocks.field_150348_b,"Reload replaced a real block at the virtual anchor");
        } finally {
            owner.func_70106_y();if(restored!=null)restored.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);
        }
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
