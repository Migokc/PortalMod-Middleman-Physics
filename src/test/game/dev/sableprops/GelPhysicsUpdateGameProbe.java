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
    static void verticalWall(ServerWorld world,BlockPos pos)throws Exception {
        world.func_180501_a(pos,block("sableprops:sculpture").func_176223_P(),2);
        Sculpture.Tile tile=Sculpture.at(world,pos);
        tile.setAnimation(new SculptureTransform(80,80,8,0,0,0,0,45,0,40,40,4),null);tile.changed();
        LivingEntity pig=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("minecraft:pig")).func_200721_a(world);
        Vector3d normal=PropGeometry.rotate(tile.frame().rotation,new Vector3d(0,0,1));
        Vector3d tangent=PropGeometry.rotate(tile.frame().rotation,new Vector3d(1,0,0));
        double radius=pig.func_213311_cf()*.5*(Math.abs(normal.field_72450_a)+Math.abs(normal.field_72449_c));
        Vector3d center=tile.frame().hull().center.func_178787_e(normal.func_186678_a(.25+radius+.0001));
        pig.func_70107_b(center.field_72450_a,center.field_72448_b-pig.func_213302_cg()*.5,center.field_72449_c);world.func_217376_c(pig);
        try {
            Vector3d move=tangent.func_186678_a(.1).func_178788_d(normal.func_186678_a(.1));
            pig.func_213317_d(move);pig.func_213315_a(net.minecraft.entity.MoverType.SELF,move);
            require(pig.func_213322_ci().func_72430_b(tangent)>.09,"Walking against a rotated vertical Sculpture erased tangential momentum: "+pig.func_213322_ci());
        } finally {pig.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void platforms(ServerWorld world,BlockPos pos)throws Exception {
        for(String kind:new String[]{"PistonPanelEntity","HeavyDutyPlatformEntity","ElevatorPlatformEntity"}) {
            Entity platform=(Entity)Class.forName("org.lex.apertureprops.entity."+kind).getConstructor(net.minecraft.world.World.class).newInstance(world);
            platform.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+2,pos.func_177952_p()+.5);world.func_217376_c(platform);
            net.minecraft.util.math.AxisAlignedBB deck=(net.minecraft.util.math.AxisAlignedBB)platform.getClass()
                .getMethod(kind.equals("ElevatorPlatformEntity")?"getFloorCollisionBox":"getDeckBox").invoke(platform);
            require(deck!=null,"Platform fixture has no native deck: "+kind);
            TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            cube.func_70107_b(deck.func_189972_c().field_72450_a,deck.field_72337_e+2,deck.func_189972_c().field_72449_c);world.func_217376_c(cube);
            try {
                for(int i=0;i<100;i++) GlacierUpdateGameProbe.tick(world);
                NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
                double bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
                require(Math.abs(bottom-deck.field_72337_e)<.06,"Physics hull did not rest on "+kind+": bottom="+bottom+" deck="+deck.field_72337_e);
            } finally {cube.func_70106_y();platform.func_70106_y();}
            pos=pos.func_177982_a(12,0,0);
        }
    }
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
