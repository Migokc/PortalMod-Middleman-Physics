package dev.sableprops;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particles.BlockParticleData;
import net.minecraft.particles.IParticleData;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.core.init.SoundInit;

/** Supplies the surface path missing from the add-ons' thrown gel projectiles. */
public final class GunGel {
    private GunGel() {}
    public static boolean cleanser(Block gel) {
        if(gel==Blocks.field_150355_j) return true;
        ResourceLocation id=gel==null?null:gel.getRegistryName();
        return id!=null && (id.toString().equals("moregels:cleansing_gel")||id.toString().equals("portalmodadditions:cleansing_gel"));
    }
    public static Sculpture.Hit impact(Entity shot) {
        if(shot.field_70170_p.field_72995_K) return null;
        Vector3d from=shot.func_213303_ch(),to=from.func_178787_e(shot.func_213322_ci());
        if(from.func_72436_e(to)<1e-10) return null;
        Sculpture.Hit hit=Sculpture.trace(shot.field_70170_p,from,to,1);
        if(hit==null) return null;
        double distance=from.func_72436_e(hit.func_216347_e());
        BlockRayTraceResult block=shot.field_70170_p.func_217299_a(new RayTraceContext(from,to,RayTraceContext.BlockMode.OUTLINE,RayTraceContext.FluidMode.NONE,shot));
        if(block.func_216346_c()==RayTraceResult.Type.BLOCK&&from.func_72436_e(block.func_216347_e())<distance-1e-7) return null;
        Entity owner=shot instanceof ProjectileEntity?((ProjectileEntity)shot).func_234616_v_():null;
        for(Entity entity:shot.field_70170_p.func_175674_a(shot,new AxisAlignedBB(from,to).func_186662_g(1),e->e!=owner&&e.func_70089_S()&&e.func_70067_L())) {
            AxisAlignedBB box=entity.func_174813_aQ().func_186662_g(.1);
            Vector3d entry=box.func_72318_a(from)?from:box.func_216365_b(from,to).orElse(null);
            if(entry!=null&&from.func_72436_e(entry)<distance) return null;
        }
        return hit;
    }
    public static void paint(Sculpture.Hit hit,Block gel,double spread,Entity shot) {
        if(gel!=null&&!cleanser(gel)&&!(gel instanceof AbstractGelBlock)) return;
        Block coating=cleanser(gel)?null:gel;
        double radius=Double.isFinite(spread)?Math.max(0,spread):0;
        World world=hit.tile.func_145831_w();
        Vector3d point=hit.func_216347_e();
        AxisAlignedBB splash=new AxisAlignedBB(point,point).func_186662_g(radius+2);
        Sculpture.visit(world,tile-> {
            if(tile.func_145837_r()||tile.ghost()||tile!=hit.tile&&!tile.getRenderBoundingBox().func_72326_a(splash)) return;
            PanelFrame frame=tile.frame();
            Vector3d local=frame.localPoint(point);
            boolean changed=false;
            if(tile==hit.tile) changed=coatRegion(tile,hit.side,hit.square,local,radius,coating);
            else for(Direction face:Direction.values()) {
                Vector3d normal=Vector3d.func_237491_b_(face.func_176730_m());
                Direction.Axis axis=face.func_176740_k();
                double plane=face.func_176743_c()==Direction.AxisDirection.POSITIVE
                    ?frame.localBox.func_197742_b(axis):frame.localBox.func_197745_a(axis);
                double depth=local.func_72430_b(normal)-plane;
                if(Math.abs(depth)>radius+1e-7) continue;
                double inPlane=Math.sqrt(Math.max(0,radius*radius-depth*depth));
                Vector3d projected=local.func_178787_e(normal.func_186678_a(-depth));
                changed|=coatRegion(tile,face,SculptureSquare.at(frame.localBox,face,projected),projected,inPlane,coating);
            }
            if(changed) tile.changed();
        });
        landed(hit,gel,spread,shot);
    }
    private static boolean coatRegion(Sculpture.Tile tile,Direction side,SculptureSquare center,Vector3d local,double radius,Block coating) {
        PanelFrame frame=tile.frame();
        int reach=(int)Math.min(SculptureTransform.MAX_PIXELS/16,Math.ceil(radius)+1);
        Vector3d normal=Vector3d.func_237491_b_(side.func_176730_m());
        boolean changed=false;
        for(int u=Math.max(0,center.u-reach);u<Math.min(center.width(frame.localBox),center.u+reach+1);u++)
            for(int v=Math.max(0,center.v-reach);v<Math.min(center.height(frame.localBox),center.v+reach+1);v++) {
                SculptureSquare square=new SculptureSquare(side,u,v);
                Vector3d delta=square.bounds(frame.localBox,0).func_189972_c().func_178788_d(local);
                double distance=delta.func_189985_c()-Math.pow(delta.func_72430_b(normal),2);
                if(u==center.u&&v==center.v&&center.exists(frame.localBox)||distance<=radius*radius+1e-7) changed|=tile.setCoat(square,coating);
            }
        return changed;
    }
    /** Manual-use cleanser: wipe gel around a square's face, like {@code GelWipe.around}. */
    public static boolean rinse(Sculpture.Tile tile,SculptureSquare center,double spread) {
        PanelFrame frame=tile.frame();
        Vector3d local=center.bounds(frame.localBox,0).func_189972_c();
        return coatRegion(tile,center.side,center,local,spread,null);
    }
    /** Repeat the shooter mod's own landing effect so a Sculpture hit feels like any surface. */
    private static void landed(Sculpture.Hit hit,Block gel,double spread,Entity shot) {
        World world=hit.tile.func_145831_w();
        world.func_184133_a(null,hit.func_216350_a(),cleanser(gel)?SoundInit.GEL_COLLECT.get():SoundInit.GEL_PLACE.get(),SoundCategory.BLOCKS,1,1);
        if(!(world instanceof ServerWorld)||shot==null) return;
        String type=shot.getClass().getName();
        if(type.equals("ua.axolotl.portalmodadditions.entity.GelBallEntity")) splat((ServerWorld)world,hit.func_216347_e(),gel,shot);
        else if(type.equals("net.moregels.common.paintgun.PaintBlobEntity")) splatter((ServerWorld)world,hit,gel,spread,shot);
    }
    /** GelBallEntity.splat: a burst of gel-coloured block flecks, or a splash for water blobs. */
    private static void splat(ServerWorld world,Vector3d at,Block gel,Entity shot) {
        IParticleData particle=gel==null||gel==Blocks.field_150355_j?ParticleTypes.field_218422_X
            :new BlockParticleData(ParticleTypes.field_197611_d,gel.func_176223_P());
        world.func_195598_a(particle,at.field_72450_a,at.field_72448_b,at.field_72449_c,Math.max(1,(int)(8*memberFloat(shot,"getSize"))),.1,.1,.1,.15);
    }
    /** PaintBlobEntity.splatter: trail-coloured dust scattered over the hit face's plane. */
    private static void splatter(ServerWorld world,Sculpture.Hit hit,Block gel,double spread,Entity shot) {
        int rgb=trailColour(gel);
        float red=((rgb>>16)&255)/255f,green=((rgb>>8)&255)/255f,blue=(rgb&255)/255f;
        Vector3d at=hit.func_216347_e(),normal=Vector3d.func_237491_b_(hit.side.func_176730_m());
        Vector3d across,around;
        switch(hit.side.func_176740_k()) {
            case X:across=new Vector3d(0,1,0);around=new Vector3d(0,0,1);break;
            case Y:across=new Vector3d(1,0,0);around=new Vector3d(0,0,1);break;
            default:across=new Vector3d(1,0,0);around=new Vector3d(0,1,0);
        }
        int count=12+(int)Math.min(16,memberFloat(shot,"getBulk")*5+spread*3);
        java.util.Random random=world.func_201674_k();
        for(int i=0;i<count;i++) {
            double angle=random.nextDouble()*Math.PI*2,radius=.05+random.nextDouble()*.2;
            Vector3d point=at.func_178787_e(normal.func_186678_a(.04))
                .func_178787_e(across.func_186678_a(Math.cos(angle)*radius+(random.nextDouble()-.5)*.2))
                .func_178787_e(around.func_186678_a(Math.sin(angle)*radius+(random.nextDouble()-.5)*.2));
            Vector3d motion=normal.func_186678_a(.02+random.nextDouble()*.05)
                .func_178787_e(across.func_186678_a((random.nextDouble()-.5)*.1))
                .func_178787_e(around.func_186678_a((random.nextDouble()-.5)*.1));
            world.func_195598_a(new RedstoneParticleData(red,green,blue,.7f+random.nextFloat()*.9f),
                point.field_72450_a,point.field_72448_b,point.field_72449_c,0,motion.field_72450_a,motion.field_72448_b,motion.field_72449_c,1);
        }
    }
    private static int trailColour(Block gel) {
        GelType type=GelType.surface(gel);
        return type!=GelType.NONE?type.rgb():MoreGelsCoat.colourOf(gel);
    }
    private static float memberFloat(Entity entity,String getter) {
        try {
            Object value=entity.getClass().getMethod(getter).invoke(entity);
            return value instanceof Number?((Number)value).floatValue():1f;
        } catch(ReflectiveOperationException|RuntimeException missing) {
            return 1f;
        }
    }
    /** Clear our state without calling back into More Gels' set/wash API. */
    public static void clearOwn(Entity entity) {
        if(entity instanceof PropAccess&&!entity.field_70170_p.field_72995_K&&((PropAccess)entity).sableprops$coating().gel!=GelType.NONE) {
            ((PropAccess)entity).sableprops$setCoating(GelCoating.EMPTY);
            if(entity instanceof TestElementEntity) PropSimulation.shareGelCoating((TestElementEntity)entity,GelCoating.EMPTY);
        }
    }
    public static void wash(Entity entity) {
        if(!(entity instanceof PropAccess)||entity.field_70170_p.field_72995_K) return;
        ((PropAccess)entity).sableprops$washGel();
        if(AddonSupport.loaded("portalmodadditions")) try {
            Class<?> painted=Class.forName("ua.axolotl.portalmodadditions.core.util.IPaintedCube");
            if(painted.isInstance(entity)) painted.getMethod("addGelHit",int.class).invoke(entity,4);
            else Class.forName("ua.axolotl.portalmodadditions.core.util.GelPaint").getMethod("addHit",Entity.class,int.class).invoke(null,entity,4);
        } catch(ReflectiveOperationException|LinkageError unavailable) { /* Optional integration absent. */ }
    }
}
