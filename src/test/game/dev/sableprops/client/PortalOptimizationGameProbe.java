package dev.sableprops.client;

import dev.sableprops.ModSettings;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalRenderer;
import net.portalmod.core.init.EntityInit;

public final class PortalOptimizationGameProbe {
    public static void check(Minecraft game) throws Exception {
        boolean original=ModSettings.optimizedPortals();
        PortalEntity portal=EntityInit.PORTAL.get().func_200721_a(game.field_71441_e);
        portal.setDirection(net.minecraft.util.Direction.SOUTH);
        portal.setUpVector(net.minecraft.util.Direction.UP);
        BlockPos site=game.field_71439_g.func_233580_cy_().func_177982_a(0,14,0);
        portal.func_70107_b(site.func_177958_n()+.5,site.func_177956_o(),site.func_177952_p()+.5);
        game.field_71441_e.func_217411_a(1000001,portal);
        Vector3d center=portal.func_174813_aQ().func_189972_c();
        TestCamera camera=new TestCamera(center.func_72441_c(0,0,4));
        java.lang.reflect.Method method=PortalRenderer.class.getDeclaredMethod("portalOpeningFullyOccluded",PortalEntity.class,ActiveRenderInfo.class);
        method.setAccessible(true);
        try {
            ModSettings.OPTIMIZED_PORTALS.set(true); PortalViewWork.newFrame();
            long scans=PortalViewWork.worldScans;
            for(int i=0;i<4;i++) for(Entity entity:PortalViewWork.portals(game.field_71441_e)) {}
            require(PortalViewWork.worldScans==scans+1,"Nested portal views repeated the world entity scan");
            for(int x=-3;x<=3;x++) for(int y=-3;y<=3;y++) for(int z=0;z<=5;z++)
                game.field_71441_e.func_180501_a(new BlockPos(center.func_72441_c(x,y,z)),Blocks.field_150350_a.func_176223_P(),2);
            long builds=PortalViewWork.openingBuilds;
            require(!compare(game,method,portal,camera),"Open-air portal was hidden");
            BlockPos wall=new BlockPos(center.func_72441_c(0,0,2));
            for(int x=-3;x<=3;x++) for(int y=-3;y<=3;y++) game.field_71441_e.func_180501_a(wall.func_177982_a(x,y,0),Blocks.field_150348_b.func_176223_P(),2);
            require(compare(game,method,portal,camera),"Solid wall failed to hide portal: eye="+camera.func_216785_c()+" center="+center+" wall="+game.field_71441_e.func_180495_p(wall));
            game.field_71441_e.func_180501_a(wall,Blocks.field_150350_a.func_176223_P(),2);
            long rays=PortalViewWork.rayTests;
            require(!compare(game,method,portal,camera),"Visible central opening was hidden");
            long centralRays=PortalViewWork.rayTests-rays;
            require(centralRays<16,"Center-first visibility did not reduce ray work: "+centralRays);
            require(PortalViewWork.openingBuilds==builds+1,"Stable portal opening geometry was rebuilt");
            portal.func_70107_b(portal.func_226277_ct_()+1,portal.func_226278_cu_(),portal.func_226281_cx_());
            java.lang.reflect.Method recalculate=PortalEntity.class.getDeclaredMethod("recalculateBoundingBox"); recalculate.setAccessible(true); recalculate.invoke(portal);
            compare(game,method,portal,camera);
            require(PortalViewWork.openingBuilds==builds+2,"Moving portal reused old opening geometry");
            System.out.println("PORTAL_OPTIMIZATION_PASS same visible/hidden results, center rays="+centralRays+", one entity scan across four views, movement invalidation");
        } finally { portal.func_70106_y(); PortalViewWork.newFrame();ModSettings.OPTIMIZED_PORTALS.set(original); }
    }
    private static boolean compare(Minecraft game,java.lang.reflect.Method method,PortalEntity portal,ActiveRenderInfo camera) throws Exception {
        ModSettings.OPTIMIZED_PORTALS.set(false);
        boolean before=(Boolean)method.invoke(PortalRenderer.getInstance(),portal,camera);
        ModSettings.OPTIMIZED_PORTALS.set(true);
        boolean after=(Boolean)method.invoke(PortalRenderer.getInstance(),portal,camera);
        require(before==after,"Portal optimization changed occlusion result");return after;
    }
    private static void require(boolean value,String why) { if(!value) throw new AssertionError(why); }
    private static final class TestCamera extends ActiveRenderInfo { TestCamera(Vector3d eye) { func_216774_a(eye); } }
}
