package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.EntityInit;

final class GelPhysicsUpdateGameProbe {
    static void sizeGel(ServerWorld world, BlockPos pos) throws Exception {
        world.func_180501_a(pos,block("sableprops:sculpture").func_176223_P(),2);
        Sculpture.Tile tile=Sculpture.at(world,pos);
        tile.setAnimation(new SculptureTransform(48,8,48,0,0,0,0,20,0,24,4,24),null);
        Block gel=block("moregels:expansion_gel");
        SculptureSquare square=new SculptureSquare(Direction.UP,1,1);
        tile.setCoat(square,gel);tile.changed();
        PanelFrame frame=tile.frame();
        Vector3d p=frame.center.func_178787_e(PropGeometry.rotate(frame.rotation,square.bounds(frame.localBox,0).func_189972_c()));
        LivingEntity pig=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("minecraft:pig")).func_200721_a(world);
        pig.func_70107_b(p.field_72450_a,p.field_72448_b+.001,p.field_72449_c);
        world.func_217376_c(pig);
        try {
            Class<?> type=Class.forName("net.moregels.api.GelContext");
            Object context=type.getMethod("of",LivingEntity.class).invoke(null,pig);
            require((Boolean)type.getMethod("standsOn",Block.class).invoke(context,gel),"Native gel context cannot see a painted Sculpture tile");
            Class<?> size=Class.forName("net.moregels.common.SizeGel");
            size.getMethod("onLivingUpdate",type).invoke(null,context);
            float scale=((Number)size.getMethod("scale",Entity.class,float.class).invoke(null,pig,10f)).floatValue();
            require(Math.abs(scale-2)<.01,"Expansion gel did not resize a Sculpture rider: "+scale);
        } finally {pig.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void zone(ServerWorld world, BlockPos pos) throws Exception {
        world.func_180501_a(pos,block("glacier:clipbrush_zone").func_176223_P(),2);
        Object tile=world.func_175625_s(pos);
        require(tile!=null,"Clipbrush fixture did not create its controller");
        Class<?> type=tile.getClass();
        type.getMethod("setQuarterField",int.class,int.class,int.class,int.class,int.class,int.class)
            .invoke(tile,8,-40,0,9,40,12);
        CompoundNBT config=(CompoundNBT)Class.forName("net.glacier.common.sorted.clipbrush.ClipbrushZoneConfiguration")
            .getMethod("defaultBrushProfile").invoke(null);
        config.func_74757_a("BlockCubes",true);
        type.getMethod("setBoundaryProfile",int.class,CompoundNBT.class).invoke(tile,0,config);
        type.getMethod("setBoundarySolidVolume",int.class,boolean.class).invoke(tile,0,true);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        cube.func_70107_b(pos.func_177958_n()+.8,pos.func_177956_o()+2,pos.func_177952_p()+1.5);world.func_217376_c(cube);
        try {
            GlacierUpdateGameProbe.tick(world);
            NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
            for(int i=0;i<7;i++) {body.velocity(new Vector3d(20,0,0));GlacierUpdateGameProbe.tick(world);}
            require(body.center().field_72450_a<pos.func_177958_n()+1.8,"Physics cube crossed a cube-blocking Clipbrush Zone");
        } finally {cube.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void buoyancy(ServerWorld world,BlockPos pos)throws Exception {
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<4;y++)
            world.func_180501_a(pos.func_177982_a(x,y,z),Blocks.field_150355_j.func_176223_P(),2);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        cube.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+4.06,pos.func_177952_p()+.5);world.func_217376_c(cube);
        try {
            Class<?> options=Class.forName("net.glacier.util.IcePickConfig");
            int flags=((Number)options.getMethod("flags",Entity.class).invoke(null,cube)).intValue();
            options.getMethod("setFlags",Entity.class,int.class).invoke(null,cube,flags|65536);
            GlacierUpdateGameProbe.tick(world);
            NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
            body.moveTo(new Vector3d(pos.func_177958_n()+.5,pos.func_177956_o()+4.46,pos.func_177952_p()+.5));
            body.snapRotation(Vector3f.field_229183_f_.func_229187_a_(45));body.velocity(Vector3d.field_186680_a);
            GlacierUpdateGameProbe.tick(world);
            require(body.velocity().field_72448_b> -1.2,"Rotated hull touching water received no buoyancy: "+body.velocity());
        } finally {cube.func_70106_y();for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<4;y++)world.func_180501_a(pos.func_177982_a(x,y,z),Blocks.field_150350_a.func_176223_P(),2);}
    }
    private static Block block(String id) {Block b=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));require(b!=null,"Missing fixture "+id);return b;}
    private static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
}
