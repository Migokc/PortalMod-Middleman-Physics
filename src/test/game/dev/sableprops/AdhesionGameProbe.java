package dev.sableprops;

import java.lang.reflect.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

final class AdhesionGameProbe {
    static void check(ServerWorld world, BlockPos origin) throws Exception {
        Block gel=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("moregels:adhesion_gel"));
        Block metal=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("moregels:attraction_gel"));
        require(gel!=null&&metal!=null,"Missing real More Gels fixtures");
        for(boolean coated:new boolean[]{false,true}) for(Direction toward:Direction.values()) {
            BlockPos base=origin.func_177982_a(toward.ordinal()*8,coated?8:0,0);
            BlockPos surface=base.func_177967_a(toward,coated?2:1);
            BlockState state=coated?Blocks.field_150348_b.func_176223_P():paint(gel,toward);
            world.func_180501_a(surface,state,2);
            if(!coated) world.func_180501_a(surface.func_177972_a(toward),Blocks.field_150348_b.func_176223_P(),2);
            LivingEntity cube=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
            Vector3d axis=Vector3d.func_237491_b_(toward.func_176730_m());
            AxisAlignedBB local=PropGeometry.localBox(cube);
            double extent=(Math.abs(axis.field_72450_a)*local.func_216364_b()+Math.abs(axis.field_72448_b)*local.func_216360_c()+Math.abs(axis.field_72449_c)*local.func_216362_d())*.5;
            Vector3d center=Vector3d.func_237489_a_(base).func_178787_e(axis.func_186678_a(1.5-(coated?0:PanelGel.THICKNESS)-extent-.75));
            cube.func_70107_b(center.field_72450_a,center.field_72448_b-cube.func_213302_cg()*.5,center.field_72449_c);
            world.func_217376_c(cube);
            Object sim=simulation(world);
            try {
                if(coated) Class.forName("net.moregels.common.coat.GelCoats").getMethod("set",Entity.class,Block.class).invoke(null,cube,gel);
                java.util.function.ToDoubleFunction<Vector3d> support=n->(Math.abs(n.field_72450_a)*local.func_216364_b()+Math.abs(n.field_72448_b)*local.func_216360_c()+Math.abs(n.field_72449_c)*local.func_216362_d())*.5;
                Vector3d outside=center.func_178788_d(axis.func_186678_a(.3));
                AxisAlignedBB outsideHull=local.func_72317_d(outside.field_72450_a,outside.field_72448_b,outside.field_72449_c);
                require(MoreGelsAdhesion.find(world,cube,outside,outsideHull,support,null)==null,"Adhesion reached beyond one block: "+toward+" coated="+coated);
                tick(sim);
                Field gravity=NativeSpace.Body.class.getDeclaredField("gravityDirection");gravity.setAccessible(true);
                require(gravity.get(body(sim,cube))==toward,"Gravity did not turn toward "+toward+" coated="+coated+" got="+gravity.get(body(sim,cube))+" shape="+local+" gel="+world.func_180495_p(surface));
                Class.forName("net.moregels.common.CubeAdhesion").getMethod("stick",LivingEntity.class).invoke(null,cube);
                require(!((net.minecraft.nbt.CompoundNBT)cube.getClass().getMethod("getPersistentData").invoke(cube)).func_74767_n("moregels:cube_stuck"),"Native adhesion froze physics body");
                world.func_180501_a(surface,Blocks.field_150350_a.func_176223_P(),2);
                if(!coated) world.func_180501_a(surface.func_177972_a(toward),Blocks.field_150350_a.func_176223_P(),2);
                tick(sim);
                require(gravity.get(body(sim,cube))==Direction.DOWN,"Adhesion gravity did not release");
            } finally {cube.func_70106_y();world.func_180501_a(surface,Blocks.field_150350_a.func_176223_P(),2);}
        }
        BlockPos base=origin.func_177982_a(0,20,0);
        world.func_180501_a(base,paint(metal,Direction.DOWN),2);
        LivingEntity cube=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
        // The resting-contact assertion must not include random spawn-yaw settling.
        cube.field_70177_z=0; cube.field_70126_B=0;
        cube.func_70107_b(base.func_177958_n()+.6,base.func_177956_o()+.25,base.func_177952_p()+.6);world.func_217376_c(cube);
        Object sim=simulation(world);
        try {
            tick(sim);
            Vector3d pull=PropSimulation.faceAwareMetalPull(cube,cube.func_174813_aQ().func_186662_g(5));
            require(pull!=null&&pull.field_72448_b<0,"Attraction did not target exposed gel face: "+pull);
            require(Math.abs(pull.field_72450_a)+Math.abs(pull.field_72449_c)<1e-8,"Attraction drags prop sideways at contact: "+pull);
            NativeSpace.Body body=body(sim,cube);
            Vector3d nativePull=MoreGelsMetal.nativePull(cube,world,body.center(),cube.func_174813_aQ().func_186662_g(5),null);
            require(nativePull.func_189985_c()>0,"Native attraction fallback did not resolve the installed signature");
            Class<?> contextType=Class.forName("net.moregels.api.GelContext");
            Object context=contextType.getMethod("of",LivingEntity.class).invoke(null,cube);
            Method nativeMetal=Class.forName("net.moregels.common.MetalForceHandler").getMethod("onLivingUpdate",contextType);
            body.velocity(Vector3d.field_186680_a);
            nativeMetal.invoke(null,context);
            require(body.velocity().field_72448_b<0,"Native attraction did not reach the physics body");
            require(Math.abs(body.velocity().field_72450_a)+Math.abs(body.velocity().field_72449_c)<1e-8,"Native attraction pulled sideways");
            Vector3d start=body.center();
            for(int i=0;i<80;i++) {
                pull=PropSimulation.faceAwareMetalPull(cube,cube.func_174813_aQ().func_186662_g(5));
                require(pull!=null,"Attraction contact reverted to native pull");
                nativeMetal.invoke(null,context);tick(sim);
            }
            Vector3d finish=body.center();
            require(Math.abs(finish.field_72450_a-start.field_72450_a)+Math.abs(finish.field_72449_c-start.field_72449_c)<.03,"Resting magnetic prop drifted sideways: start="+start+" finish="+finish+" velocity="+body.velocity()+" rotation="+body.rotation());
            body.moveTo(start.func_72441_c(0,-.3,0));
            pull=PropSimulation.faceAwareMetalPull(cube,cube.func_174813_aQ().func_186662_g(5));
            require(pull!=null&&pull.func_189985_c()<1e-12,"Faded pull must stay zero instead of invoking native fallback");
        } finally {cube.func_70106_y();world.func_180501_a(base,Blocks.field_150350_a.func_176223_P(),2);}
    }
    private static BlockState paint(Block gel,Direction side) {BlockState state=gel.func_176223_P();for(Direction face:Direction.values()) state=state.func_206870_a(AbstractGelBlock.STATES.get(face),face==side);return state;}
    private static Object simulation(ServerWorld world)throws Exception {Field f=PropSimulation.class.getDeclaredField("LEVELS");f.setAccessible(true);return ((java.util.Map<?,?>)f.get(null)).get(world);}
    private static void tick(Object sim)throws Exception {Method m=PropSimulation.class.getDeclaredMethod("tick");m.setAccessible(true);m.invoke(sim);}
    private static NativeSpace.Body body(Object sim,Entity e)throws Exception {Field f=PropSimulation.class.getDeclaredField("props");f.setAccessible(true);Object p=((java.util.Map<?,?>)f.get(sim)).get(e);f=p.getClass().getDeclaredField("body");f.setAccessible(true);return (NativeSpace.Body)f.get(p);}
    private static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
}
