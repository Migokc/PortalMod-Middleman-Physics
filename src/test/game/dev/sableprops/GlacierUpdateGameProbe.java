package dev.sableprops;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;

final class GlacierUpdateGameProbe {
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        ButtonPhysicsGameProbe.check(world,pos.func_177982_a(12,-4,0));
        if(!AddonSupport.loaded("glacier")) return;
        TestElementEntity air=spawn(world,"air_cube",pos),ascension=spawn(world,"ascension_cube",pos.func_177982_a(3,0,0));
        try {
            tick(world);
            NativeSpace.Body airBody=body(world,air),ascensionBody=body(world,ascension);
            Field scale=NativeSpace.Body.class.getDeclaredField("gravityScale");scale.setAccessible(true);
            require(Math.abs(scale.getFloat(airBody)-.25)<1e-6,"Glacier Air Cube lost its quarter-strength gravity");
            Field down=NativeSpace.Body.class.getDeclaredField("gravityDirection");down.setAccessible(true);
            require(down.get(ascensionBody)==Direction.UP,"Glacier Ascension Cube lost inverted gravity");
            Class<?> profiles=Class.forName("net.glacier.collision.ModelCubeCollisionProfiles");
            require(!((Boolean)profiles.getMethod("usesModelCollision",Entity.class).invoke(null,air)),"Glacier model solver overlaps the active native physics body");
            double width=PropGeometry.localBox(air).func_216364_b();
            require(Math.abs(width-air.func_213311_cf()/0.8*13/16)<1e-5,"Native hull did not adopt Glacier's model envelope: "+width);
            Class<?> weight=Class.forName("net.glacier.common.CubePhysicalProperties");
            weight.getMethod("setWeight",net.portalmod.common.sorted.cube.Cube.class,double.class).invoke(null,air,4d);
            tick(world);
            Field nativeId=NativeSpace.Body.class.getDeclaredField("id");nativeId.setAccessible(true);
            double mass=cc.modlabs.box3d.global.Box3D.b3Body_GetMass((cc.modlabs.box3d.b3BodyId)nativeId.get(airBody));
            require(Math.abs(mass-2.048)<.01,"Glacier configured weight did not reach native mass: "+mass);
            Class<?> tags=Class.forName("net.glacier.util.IcePickConfig");
            tags.getMethod("setFlags",Entity.class,int.class).invoke(null,air,0x800000);
            tick(world);
            require(airBody.material()==GelType.FRICTIONLESS,"Glacier frictionless tag did not reach the physics material");
            tags.getMethod("setFlags",Entity.class,int.class).invoke(null,air,1024);
            tick(world);
            require(cc.modlabs.box3d.global.Box3D.b3Body_GetType((cc.modlabs.box3d.b3BodyId)nativeId.get(airBody))==cc.modlabs.box3d.global.Box3D.b3_staticBody,"Frozen cube still had a dynamic body");
            tags.getMethod("setFlags",Entity.class,int.class).invoke(null,air,2048);
            tick(world);
            require(scale.getFloat(airBody)==0,"Zero gravity tag did not reach the body");
            System.out.println("GLACIER_UPDATE_PASS Air/Ascension gravity, model envelope, single solver, frictionless tag");
        } finally {air.func_70106_y();ascension.func_70106_y();}
    }
    static TestElementEntity spawn(ServerWorld world,String id,BlockPos pos) {
        net.minecraft.entity.EntityType<?> type=ForgeRegistries.ENTITIES.getValue(new ResourceLocation("glacier",id));
        require(type!=null,"Missing Glacier update entity "+id);
        TestElementEntity entity=(TestElementEntity)type.func_200721_a(world);
        entity.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o(),pos.func_177952_p()+.5);
        world.func_217376_c(entity);return entity;
    }
    static void tick(ServerWorld world)throws Exception {
        Field field=PropSimulation.class.getDeclaredField("LEVELS");field.setAccessible(true);
        Object sim=((Map<?,?>)field.get(null)).get(world);
        Method tick=PropSimulation.class.getDeclaredMethod("tick");tick.setAccessible(true);tick.invoke(sim);
    }
    static NativeSpace.Body body(ServerWorld world,Entity entity)throws Exception {
        Field field=PropSimulation.class.getDeclaredField("LEVELS");field.setAccessible(true);Object sim=((Map<?,?>)field.get(null)).get(world);
        field=PropSimulation.class.getDeclaredField("props");field.setAccessible(true);Object prop=((Map<?,?>)field.get(sim)).get(entity);
        field=prop.getClass().getDeclaredField("body");field.setAccessible(true);return (NativeSpace.Body)field.get(prop);
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
