package dev.sableprops;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.cube.Cube;

/** Optional Glacier APIs. No Glacier class is linked when the add-on is absent. */
public final class GlacierPhysics {
    private static final ThreadLocal<Boolean> PROFILE_READ=ThreadLocal.withInitial(()->false);
    private static final Map<Entity,CachedBounds> BOUND_CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Method PROFILE=method("net.glacier.collision.ModelCubeCollisionProfiles","getProfile",Cube.class);
    private static final Method BOUNDS=method("net.glacier.collision.ModelCubeCollisionProfile","getBounds",Entity.class,Vector3d.class,double.class);
    private static final Method WEIGHT=method("net.glacier.common.CubePhysicalProperties","getWeight",Cube.class);
    private static final Method FROZEN=tag("isFrozen"), ZERO=tag("isZeroGravity"), DISABLED=tag("isFunctionalityDisabled"), SLIPPERY=tag("isFrictionless");
    private static final Method DIRECTION=method("net.glacier.compat.GravityModCompat","getDirection",Entity.class);
    private static final Method STRENGTH=method("net.glacier.compat.GravityModCompat","getStrength",Entity.class);
    private static final Method RELEASE=method("net.glacier.event.CubeAdhesionGelHandler","releaseForExternalControl",Cube.class);
    private static final Method PASS=method("net.glacier.util.WaterCubePassThrough","shouldPassThrough",Entity.class,BlockState.class);
    private static final Method ZONES=method("net.glacier.common.sorted.clipbrush.ClipbrushZoneManager","gravityCollisionShapes",Entity.class,Vector3d.class);
    private static final Method WATER=tag("floatsOnWater"), GOO=tag("floatsOnGoo"), LAVA=tag("floatsOnLava");
    private GlacierPhysics() {}

    public static boolean readingProfile() {return PROFILE_READ.get();}
    public static AxisAlignedBB localBox(Entity entity) {
        if(!(entity instanceof Cube)||PROFILE==null||BOUNDS==null) return null;
        boolean previous=PROFILE_READ.get();PROFILE_READ.set(true);
        try {
            Object profile=call(PROFILE,null,entity);
            if(profile==null) {BOUND_CACHE.remove(entity);return null;}
            CachedBounds cached=BOUND_CACHE.get(entity);
            if(cached!=null&&cached.profile==profile&&cached.width==entity.func_213311_cf()&&cached.height==entity.func_213302_cg()) return cached.box;
            Object box=profile==null?null:call(BOUNDS,profile,entity,Vector3d.field_186680_a,0d);
            AxisAlignedBB result=box instanceof AxisAlignedBB ? ((AxisAlignedBB)box).func_72317_d(0,-entity.func_213302_cg()*.5,0):null;
            if(result!=null) BOUND_CACHE.put(entity,new CachedBounds(entity,profile,result));
            return result;
        } finally {if(previous) PROFILE_READ.set(true);else PROFILE_READ.remove();}
    }
    static double weight(Entity entity) {
        Object value=entity instanceof Cube?call(WEIGHT,null,entity):null;
        return value instanceof Number?Math.max(.25,Math.min(10,((Number)value).doubleValue())):0;
    }
    static boolean frozen(Entity entity) {return Boolean.TRUE.equals(call(FROZEN,null,entity));}
    static boolean frictionless(Entity entity) {return Boolean.TRUE.equals(call(SLIPPERY,null,entity));}
    static boolean disabled(Entity entity) {return Boolean.TRUE.equals(call(DISABLED,null,entity));}
    static boolean buoyant(Entity entity) {return Boolean.TRUE.equals(call(WATER,null,entity))||Boolean.TRUE.equals(call(GOO,null,entity))||Boolean.TRUE.equals(call(LAVA,null,entity));}
    static boolean floatsIn(Entity entity,net.minecraft.fluid.FluidState fluid) {
        return fluid.func_206884_a(net.minecraft.tags.FluidTags.field_206959_a)&&Boolean.TRUE.equals(call(WATER,null,entity))
            || fluid.func_206884_a(net.minecraft.tags.FluidTags.field_206960_b)&&Boolean.TRUE.equals(call(LAVA,null,entity))
            || fluid.func_206884_a(net.portalmod.core.init.FluidTagInit.GOO)&&Boolean.TRUE.equals(call(GOO,null,entity));
    }
    static java.util.List<AxisAlignedBB> zoneWalls(Entity entity,AxisAlignedBB hull,Vector3d motion) {
        if(ZONES==null) return Collections.emptyList();
        AxisAlignedBB original=entity.func_174813_aQ();
        try {
            entity.func_174826_a(hull);
            Object result=call(ZONES,null,entity,motion);
            if(!(result instanceof java.util.stream.Stream)) return Collections.emptyList();
            try(java.util.stream.Stream<?> shapes=(java.util.stream.Stream<?>)result) {
                java.util.List<AxisAlignedBB> boxes=new java.util.ArrayList<>();
                shapes.forEach(shape->{if(shape instanceof net.minecraft.util.math.shapes.VoxelShape)
                    boxes.addAll(((net.minecraft.util.math.shapes.VoxelShape)shape).func_197756_d());});
                return boxes;
            }
        } finally {entity.func_174826_a(original);}
    }
    static boolean air(Entity entity) {return entity.getClass().getName().equals("net.portalmod.common.sorted.cube.glacier.AirCube")&&!disabled(entity);}
    static Direction direction(Entity entity,Direction fallback) {
        if(!AddonSupport.loaded("glacier")) return fallback;
        if(entity.getClass().getName().equals("net.portalmod.common.sorted.cube.glacier.AscensionCube")) return Direction.UP;
        Object value=call(DIRECTION,null,entity);
        return fallback==Direction.DOWN&&value instanceof Direction?(Direction)value:fallback;
    }
    static float strength(Entity entity,float fallback) {
        if(Boolean.TRUE.equals(call(ZERO,null,entity))) return 0;
        if(air(entity)) return .25f;
        Object value=call(STRENGTH,null,entity);
        return value instanceof Number&&Math.abs(((Number)value).floatValue()-1)>.00001?((Number)value).floatValue():fallback;
    }
    public static void releaseAdhesion(Entity entity) {if(entity instanceof Cube) call(RELEASE,null,entity);}
    static boolean passes(Entity entity,BlockPos pos) {
        return PASS!=null&&entity instanceof Cube&&Boolean.TRUE.equals(call(PASS,null,entity,entity.field_70170_p.func_180495_p(pos)));
    }
    private static Method tag(String name) {return method("net.glacier.util.IcePickConfig",name,Entity.class);}
    private static Method method(String owner,String name,Class<?>... args) {
        try {return Class.forName(owner,false,GlacierPhysics.class.getClassLoader()).getMethod(name,args);}
        catch(ReflectiveOperationException|LinkageError absent){return null;}
    }
    private static Object call(Method method,Object owner,Object... args) {
        try {return method==null?null:method.invoke(owner,args);}
        catch(ReflectiveOperationException|RuntimeException unavailable){return null;}
    }
    private static final class CachedBounds {
        final Object profile;final float width,height;final AxisAlignedBB box;
        CachedBounds(Entity entity,Object profile,AxisAlignedBB box) {this.profile=profile;this.box=box;width=entity.func_213311_cf();height=entity.func_213302_cg();}
    }
}
