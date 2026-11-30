package dev.sableprops.client;

import dev.sableprops.ModSettings;
import dev.sableprops.PortalSightSamples;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.ModUtil;

/** Frame-local view preparation. No previous-frame visibility or reduced-quality pictures. */
@Mod.EventBusSubscriber(modid="sableprops",value=Dist.CLIENT)
public final class PortalViewWork {
    private static final Map<PortalEntity,Opening> OPENINGS=new WeakHashMap<>();
    private static ClientWorld listWorld;
    private static List<Entity> portals;
    public static long worldScans,rayTests,openingBuilds;
    private PortalViewWork() {}
    @SubscribeEvent public static void tick(TickEvent.RenderTickEvent event) { if(event.phase==TickEvent.Phase.START) {newFrame();PropRendering.framePartial(event.renderTickTime);} }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggedOutEvent event) { newFrame(); OPENINGS.clear(); PortalSnapshots.POOL.clear();PortalViewProfiler.stop();ModSettings.disconnected(); }
    public static void newFrame() { listWorld=null;portals=null; SculptureShadows.newRenderFrame(); PropRendering.newFrame(); PortalSnapshots.newFrame();PortalViewProfiler.newFrame(); }
    public static Iterable<Entity> portals(ClientWorld world) {
        if(!ModSettings.optimizedPortals()) return world.func_217416_b();
        if(listWorld!=world || portals==null) {
            worldScans++; listWorld=world; portals=new ArrayList<>();
            for(Entity entity:world.func_217416_b()) if(entity instanceof PortalEntity) portals.add(entity);
        }
        return portals;
    }
    public static boolean hidden(PortalEntity portal,ActiveRenderInfo camera) {
        ClientWorld world=net.minecraft.client.Minecraft.func_71410_x().field_71441_e;
        if(world==null) return false;
        Vec3 right=portal.getSourceBasis().getX().clone().normalize(),up=portal.getSourceBasis().getY().clone().normalize();
        Vector3d center=portal.func_174813_aQ().func_189972_c();
        Vector3d x=new Vector3d(right.x*.5,right.y*.5,right.z*.5),y=new Vector3d(up.x,up.y,up.z);
        Opening opening=OPENINGS.get(portal);
        if(opening==null || !opening.center.equals(center)||!opening.x.equals(x)||!opening.y.equals(y)) {
            opening=new Opening(center,x,y); OPENINGS.put(portal,opening); openingBuilds++;
        }
        Opening shape=opening;
        Vector3d eye=camera.func_216785_c();
        Entity viewer=camera.func_216773_g()==null?net.minecraft.client.Minecraft.func_71410_x().field_71439_g:camera.func_216773_g();
        return !PortalSightSamples.visible(index->{
            rayTests++; Vector3d point=shape.point(index);
            BlockRayTraceResult hit=ModUtil.customClip(world,new RayTraceContext(eye,point,RayTraceContext.BlockMode.COLLIDER,RayTraceContext.FluidMode.NONE,viewer),pos->{
                net.minecraft.block.BlockState state=world.func_180495_p(pos);
                return !state.func_196958_f()&&state.func_200132_m()&&state.func_185904_a().func_76230_c()?Optional.empty():Optional.of(VoxelShapes.func_197880_a());
            });
            return hit.func_216346_c()==RayTraceResult.Type.MISS || eye.func_72438_d(hit.func_216347_e())>=eye.func_72438_d(point)-.08;
        });
    }
    private static final class Opening {
        final Vector3d center,x,y; final Vector3d[] points=new Vector3d[128];
        Opening(Vector3d center,Vector3d x,Vector3d y) {this.center=center;this.x=x;this.y=y;}
        Vector3d point(int index) { if(points[index]==null) points[index]=center.func_178787_e(x.func_186678_a(PortalSightSamples.x(index))).func_178787_e(y.func_186678_a(PortalSightSamples.y(index))); return points[index]; }
    }
}
