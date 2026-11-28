package dev.sableprops.client;

import dev.sableprops.ModSettings;
import it.unimi.dsi.fastutil.objects.ObjectList;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WorldRenderer;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

public final class PortalWorkGameProbe {
    private static boolean started,originalProfile;
    private static int frames;
    private static long baseline;
    public static boolean tick(Minecraft game) throws Exception {
        if(!started) {check(game);started=true;originalProfile=ModSettings.portalProfiler();ModSettings.PORTAL_PROFILER.set(true);baseline=PortalViewProfiler.completedViews;return false;}
        Field field=PortalViewProfiler.class.getDeclaredField("CPU");field.setAccessible(true);
        dev.sableprops.ViewTimings data=(dev.sableprops.ViewTimings)field.get(null);
        long terrain=0,entities=0;for(dev.sableprops.ViewTimings.Totals total:data.totals.values()) {terrain+=total.phases[1];entities+=total.phases[2];}
        if(PortalViewProfiler.completedViews-baseline>=3&&terrain>0&&entities>0) {
            ModSettings.PORTAL_PROFILER.set(originalProfile);PortalViewProfiler.stop();
            System.out.println("PORTAL_PROFILER_HOOK_PASS real world renders and terrain/entity CPU phases");return true;
        }
        require(++frames<60,"Real world-render profiler hooks did not collect phase timings");return false;
    }
    public static void check(Minecraft game) throws Exception {
        boolean optimize=ModSettings.optimizedPortals(),profile=ModSettings.portalProfiler();
        try {
            Field field=WorldRenderer.class.getDeclaredField("field_72755_R");field.setAccessible(true);
            @SuppressWarnings("unchecked") ObjectList<Object> chunks=(ObjectList<Object>)field.get(game.field_71438_f);
            List<Object> before=new ArrayList<>(chunks);
            Class<?> renderer=Class.forName("net.mcreator.portalmodmod.client.worldportal.WorldPortalRenderer");
            Method capture=renderer.getMethod("captureView",Object.class,Runnable.class);
            ModSettings.OPTIMIZED_PORTALS.set(true);PortalSnapshots.POOL.clear();PortalSnapshots.newFrame();
            long created=PortalSnapshots.POOL.created,reused=PortalSnapshots.POOL.reused;
            Runnable inner=()->chunks.clear();
            Runnable outer=()-> {
                List<Object> own=new ArrayList<>(chunks);
                chunks.clear();
                try {capture.invoke(null,"pool-inner",inner);}catch(Exception error){throw new RuntimeException(error);}
                require(chunks.isEmpty(),"Inner capture restored its parent's parent");
                chunks.addAll(own);
            };
            capture.invoke(null,"pool-outer",outer);
            require(chunks.equals(before),"Portal capture did not restore visible chunks");
            require(PortalSnapshots.POOL.created-created==2,"Native nested captures did not use snapshot buffers");
            PortalSnapshots.newFrame();capture.invoke(null,"pool-outer",outer);
            require(PortalSnapshots.POOL.created-created==2&&PortalSnapshots.POOL.reused-reused==2,"Native next-frame captures allocated new snapshots");
            try {capture.invoke(null,"pool-error",(Runnable)()-> {chunks.clear();throw new IllegalStateException("probe");});}
            catch(java.lang.reflect.InvocationTargetException expected) {require(expected.getCause() instanceof IllegalStateException,"Unexpected capture failure");}
            require(chunks.equals(before),"Exception lost the parent's visible chunks");
            ModSettings.OPTIMIZED_PORTALS.set(false);PortalSnapshots.newFrame();capture.invoke(null,"pool-off",outer);
            require(chunks.equals(before)&&PortalSnapshots.POOL.retained()==0,"Disabled optimization did not retain native restoration");

            ModSettings.PORTAL_PROFILER.set(true);PortalViewProfiler.newFrame();
            long completed=PortalViewProfiler.completedViews,gpu=PortalViewProfiler.completedGpu;
            boolean supported=GL.getCapabilities().OpenGL33||GL.getCapabilities().GL_ARB_timer_query;
            for(int i=0;i<16&&GL11.glGetError()!=GL11.GL_NO_ERROR;i++) {}
            int external=0;
            if(supported) {external=GL15.glGenQueries();GL15.glBeginQuery(ARBTimerQuery.GL_TIME_ELAPSED,external);require(GL11.glGetError()==0,"External elapsed query could not start");}
            PortalViewProfiler.begin(1);PortalViewProfiler.section("terrain_setup");
            require(GL11.glGetError()==0,"Root timestamp failed");
            PortalViewProfiler.context("reflection");PortalViewProfiler.begin(2);PortalViewProfiler.section("entities");
            require(GL11.glGetError()==0,"Child timestamp failed");
            PortalViewProfiler.end(2);PortalViewProfiler.leaveContext();PortalViewProfiler.end(1);
            require(GL11.glGetError()==0,"End timestamps failed");
            if(supported) GL15.glEndQuery(ARBTimerQuery.GL_TIME_ELAPSED);
            GL11.glFinish(); // Test-only: make results ready without adding a wait to production.
            PortalViewProfiler.poll();
            require(PortalViewProfiler.completedViews-completed==2,"Nested views were not profiled independently");
            if(supported) require(PortalViewProfiler.completedGpu-gpu==2&&PortalViewProfiler.pendingQueries()==0,"Nested GPU timestamps were not collected: completed="+(PortalViewProfiler.completedGpu-gpu)+" pending="+PortalViewProfiler.pendingQueries()+" GL error="+GL11.glGetError());
            require(GL11.glGetError()==GL11.GL_NO_ERROR,"GPU profiler interfered with another mod's elapsed-time query");
            if(external!=0) GL15.glDeleteQueries(external);
            require(PortalViewProfiler.summary().stream().anyMatch(line->line.startsWith("reflection d2")),"Reflection view lost its own statistics");
            ModSettings.PORTAL_PROFILER.set(false);PortalViewProfiler.newFrame();
            completed=PortalViewProfiler.completedViews;PortalViewProfiler.begin(1);PortalViewProfiler.end(1);
            require(PortalViewProfiler.completedViews==completed&&PortalViewProfiler.pendingQueries()==0,"Disabled profiler still collected timings");
            System.out.println("PORTAL_WORK_PASS real nested capture restoration, exception cleanup, next-frame reuse, optimization-off fallback, nested CPU/GPU timings; gpu="+supported);
        } finally {ModSettings.OPTIMIZED_PORTALS.set(optimize);ModSettings.PORTAL_PROFILER.set(profile);PortalViewProfiler.stop();PortalSnapshots.POOL.clear();}
    }
    private static void require(boolean value,String why) {if(!value)throw new AssertionError(why);}
}
