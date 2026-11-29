package dev.sableprops;

import java.lang.reflect.Method;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

/** More Gels supplies the traits/coats; physics props supply their own surface gravity. */
public final class MoreGelsAdhesion {
    private static final Method ADHESIVE=MoreGelsApi.method("isAdhesive","net.moregels.common.GelTraits","isAdhesive",BlockState.class);
    private static final Method COAT=MoreGelsApi.method("coatOf","net.moregels.common.coat.GelCoats","get",Entity.class);
    private static final Method UNSTICK=method("net.moregels.common.CubeAdhesion","unstick",LivingEntity.class);
    private static final Method UNCOAT=method("net.moregels.common.coat.CoatBehaviours","unstick",LivingEntity.class,CompoundNBT.class);
    private MoreGelsAdhesion() {}
    public static void releaseNative(LivingEntity entity) {
        if(!AddonSupport.loaded("moregels")) return;
        CompoundNBT data=entity.getPersistentData();
        if(data.func_74767_n("moregels:cube_stuck")) call(UNSTICK,entity);
        if(data.func_74767_n("moregels:coat_stuck")) call(UNCOAT,entity,data);
    }
    private static boolean adhesive(BlockState state) {
        return state!=null&&(Boolean.TRUE.equals(call(ADHESIVE,state))
            || "glacier:adhesion_gel".equals(String.valueOf(state.func_177230_c().getRegistryName())));
    }
    static Direction find(World world,LivingEntity entity,Vector3d pivot,AxisAlignedBB hull,
        ToDoubleFunction<Vector3d> support,Direction preferred) {
        if(!AddonSupport.loaded("moregels")&&!AddonSupport.loaded("glacier")) return null;
        Object coat=call(COAT,entity);
        boolean coated=coat instanceof Block && adhesive(((Block)coat).func_176223_P());
        Contact best=new Contact(pivot,hull,support,preferred);
        AxisAlignedBB reach=hull.func_186662_g(1.001);
        for(BlockPos pos:BlockPos.func_218278_a(new BlockPos(reach.field_72340_a,reach.field_72338_b,reach.field_72339_c),
            new BlockPos(reach.field_72336_d,reach.field_72337_e,reach.field_72334_f))) {
            BlockState gel=MoreGelsMetal.state(world,pos);
            if(gel!=null && adhesive(gel)) for(Direction side:Direction.values()) {
                if(!gel.func_206871_b().containsKey(AbstractGelBlock.STATES.get(side))||!gel.func_177229_b(AbstractGelBlock.STATES.get(side))) continue;
                Vector3d attach=Vector3d.func_237491_b_(side.func_176730_m());
                best.add(Vector3d.func_237489_a_(pos).func_178787_e(attach.func_186678_a(.5-PanelGel.THICKNESS)),
                    attach.func_216371_e(),new AxisAlignedBB(pos));
            }
            if(coated) for(AxisAlignedBB local:world.func_180495_p(pos).func_196952_d(world,pos).func_197756_d()) {
                AxisAlignedBB box=local.func_72317_d(pos.func_177958_n(),pos.func_177956_o(),pos.func_177952_p());
                for(Direction side:Direction.values()) {
                    Vector3d normal=Vector3d.func_237491_b_(side.func_176730_m());
                    double extent=(Math.abs(normal.field_72450_a)*box.func_216364_b()+Math.abs(normal.field_72448_b)*box.func_216360_c()+Math.abs(normal.field_72449_c)*box.func_216362_d())*.5;
                    best.add(box.func_189972_c().func_178787_e(normal.func_186678_a(extent)),normal,box);
                }
            }
        }
        // Use the same transformed plate/tile ray hits as interaction, including resting panels.
        for(Direction side:Direction.values()) {
            Vector3d direction=Vector3d.func_237491_b_(side.func_176730_m());
            Vector3d end=pivot.func_178787_e(direction.func_186678_a(support.applyAsDouble(direction)+1.001));
            PanelGel.Hit hit=PanelGel.trace(world,pivot,end,1);
            if(hit!=null && hit.normal!=null && (coated||adhesiveState(PanelGel.current(world,hit)))) best.add(hit.point,hit.normal,null);
        }
        return best.direction;
    }
    private static boolean adhesiveState(Block block) {return block!=null && adhesive(block.func_176223_P());}
    private static final class Contact {
        final Vector3d pivot;final AxisAlignedBB hull;final ToDoubleFunction<Vector3d> support;final Direction preferred;
        double gap=Double.POSITIVE_INFINITY;Direction direction;
        Contact(Vector3d pivot,AxisAlignedBB hull,ToDoubleFunction<Vector3d> support,Direction preferred) {this.pivot=pivot;this.hull=hull;this.support=support;this.preferred=preferred;}
        void add(Vector3d surface,Vector3d normal,AxisAlignedBB footprint) {
            double distance=pivot.func_178788_d(surface).func_72430_b(normal)-support.applyAsDouble(normal.func_216371_e());
            if(distance<-.08||distance>1.00001) return;
            if(footprint!=null && !overlaps(hull,footprint,normal)) return;
            Direction target=Direction.func_210769_a(-normal.field_72450_a,-normal.field_72448_b,-normal.field_72449_c);
            if(direction==null||distance<gap-.04||(target==preferred&&distance<=gap+.04)) {direction=target;gap=distance;}
        }
    }
    static boolean overlaps(AxisAlignedBB a,AxisAlignedBB b,Vector3d normal) {
        return (Math.abs(normal.field_72450_a)>.5||a.field_72336_d>b.field_72340_a+.001&&a.field_72340_a<b.field_72336_d-.001)
            &&(Math.abs(normal.field_72448_b)>.5||a.field_72337_e>b.field_72338_b+.001&&a.field_72338_b<b.field_72337_e-.001)
            &&(Math.abs(normal.field_72449_c)>.5||a.field_72334_f>b.field_72339_c+.001&&a.field_72339_c<b.field_72334_f-.001);
    }
    private static Method method(String owner,String name,Class<?>... args) {try {Method m=Class.forName(owner).getDeclaredMethod(name,args);m.setAccessible(true);return m;}catch(ReflectiveOperationException|LinkageError absent){return null;}}
    private static Object call(Method method,Object... args) {try{return method==null?null:method.invoke(null,args);}catch(ReflectiveOperationException|RuntimeException failed){return null;}}
}
