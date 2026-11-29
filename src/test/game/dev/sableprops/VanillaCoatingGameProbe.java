package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.EntityInit;

final class VanillaCoatingGameProbe {
    static void check(ServerWorld world, BlockPos floor) throws Exception {
        for (int x=-3;x<=3;x++) for(int z=-3;z<=3;z++)
            world.func_180501_a(floor.func_177982_a(x,0,z),Blocks.field_150348_b.func_176223_P(),2);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        PropAccess coat=(PropAccess)cube;
        cube.func_70107_b(floor.func_177958_n()+.5,floor.func_177956_o()+1.02,floor.func_177952_p()+.5);
        world.func_217376_c(cube);
        try {
            Vector3d center=cube.func_174813_aQ().func_189972_c();
            require(PropCoatings.clip(cube,center.func_72441_c(-2,0,0),center.func_72441_c(2,0,0)).isPresent(),"Vacuum ray missed vanilla hull");
            require(PropCoatings.overlaps(cube,cube.func_174813_aQ()),"Vacuum splash missed vanilla hull");
            if(AddonSupport.loaded("portalmod_mod")) VacuumCoatingGameProbe.check(cube);
            for(boolean gun:new boolean[]{false,true}) {
                if(gun&&!AddonSupport.loaded("moregels")) continue;
                if(!gun&&!AddonSupport.loaded("portalmodadditions")) continue;
                Block gel=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod:repulsion_gel"));
                Entity shot=gun?(Entity)Class.forName("net.moregels.common.paintgun.PaintBlobEntity").getConstructor(World.class,Block.class).newInstance(world,gel)
                    :(Entity)Class.forName("ua.axolotl.portalmodadditions.entity.GelBallEntity").getConstructor(World.class,double.class,double.class,double.class,Block.class,float.class).newInstance(world,0d,0d,0d,gel,.5f);
                try {
                    Method hit=shot.getClass().getDeclaredMethod("func_70227_a",RayTraceResult.class);hit.setAccessible(true);
                    hit.invoke(shot,new EntityRayTraceResult(cube));
                    require(coat.sableprops$coating().gel==GelType.REPULSION,"Projectile did not coat with physics off: MoreGels="+gun);
                    coat.sableprops$washGelFromTube();
                    require(coat.sableprops$coating().gel==GelType.NONE,"Tube cleanser did not remove projectile coat");
                } finally {shot.func_70106_y();}
            }
            coat.sableprops$applyGel(GelType.REPULSION,GelType.REPULSION.rgb());
            double bottom=floor.func_177956_o()+1,peak=bottom;
            cube.func_213317_d(new Vector3d(0,-.1,0));
            for(int tick=0;tick<65;tick++) {
                cube.func_213352_e(Vector3d.field_186680_a);
                peak=Math.max(peak,cube.func_226278_cu_());
            }
            require(peak-bottom>4.6&&peak-bottom<5.5,"Vanilla coated first bounce height="+(peak-bottom));
            require(!coat.sableprops$active(),"Coating enabled a rigid body with physics disabled");
            cube.func_70107_b(floor.func_177958_n()+.5,bottom+9,floor.func_177952_p()+.5);
            cube.func_213317_d(Vector3d.field_186680_a);cube.func_230245_c_(false);
            double rebound=bottom;boolean fell=false,landed=false;
            for(int tick=0;tick<140;tick++) {
                double beforeY=cube.func_213322_ci().field_72448_b;
                cube.func_213352_e(Vector3d.field_186680_a);
                if(beforeY<-.1) fell=true;
                if(fell&&cube.func_213322_ci().field_72448_b>.5) landed=true;
                if(landed) rebound=Math.max(rebound,cube.func_226278_cu_());
            }
            require(rebound-bottom>8.5,"Vanilla coating lost energy after a nine-block drop: "+(rebound-bottom));
            cube.func_70107_b(floor.func_177958_n()+.5,bottom,floor.func_177952_p()+.5);
            world.func_180501_a(floor.func_177982_a(1,1,0),Blocks.field_150348_b.func_176223_P(),2);
            cube.func_213317_d(new Vector3d(.7,0,0));cube.func_213352_e(Vector3d.field_186680_a);
            require(cube.func_213322_ci().field_72450_a<-.5,"Coated vanilla prop did not bounce off a wall");
            world.func_180501_a(floor.func_177982_a(1,1,0),Blocks.field_150350_a.func_176223_P(),2);
            for(GelType gel:new GelType[]{GelType.PROPULSION,GelType.FRICTIONLESS}) {
                cube.func_70107_b(floor.func_177958_n()+.5,bottom,floor.func_177952_p()+.5);
                cube.func_230245_c_(true);cube.func_213317_d(new Vector3d(.2,-.08,0));
                coat.sableprops$applyGel(gel,gel.rgb());
                cube.func_213352_e(Vector3d.field_186680_a);
                require(cube.func_213322_ci().field_72450_a>.195,"Vanilla coating lost sliding momentum: "+gel);
            }
            coat.sableprops$applyGel(GelType.REPULSION,GelType.REPULSION.rgb());
            world.func_180501_a(floor.func_177984_a(),Blocks.field_150355_j.func_176223_P(),2);
            cube.func_70107_b(floor.func_177958_n()+.5,bottom,floor.func_177952_p()+.5);
            cube.func_70071_h_();
            require(coat.sableprops$coating().gel==GelType.NONE,"Water did not wash a vanilla prop");
            System.out.println("VANILLA_COATING_PASS projectile coats, tube wash, vacuum hull, five-block bounce, sliding, water, no rigid body");
        } finally {cube.func_70106_y();}
    }
    private static void require(boolean value,String why) {if(!value)throw new AssertionError(why);}
}
