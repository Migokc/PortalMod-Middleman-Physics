package dev.sableprops.client;

import dev.sableprops.ModSettings;
import dev.sableprops.ViewTimings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portal.PortalRenderer;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;

/** Optional diagnostics: timestamps nest safely and results are never waited for. */
@Mod.EventBusSubscriber(modid="sableprops",value=Dist.CLIENT)
public final class PortalViewProfiler {
    private static final ViewTimings CPU=new ViewTimings();
    private static final Deque<String> CONTEXT=new ArrayDeque<>();
    private static final List<Slot> QUERIES=new ArrayList<>();
    private static final Map<ViewTimings.Span,Slot> ACTIVE=new IdentityHashMap<>();
    private static final int MAX_QUERIES=64;
    private static long lastReport,lastLog,created,reused;
    private static int frames;
    private static List<String> report=new ArrayList<>();
    public static long completedViews,completedGpu,abortedViews;
    private PortalViewProfiler() {}
    public static void context(String kind) {if(ModSettings.portalProfiler()) CONTEXT.push(kind);}
    public static void leaveContext() {if(!CONTEXT.isEmpty()) CONTEXT.pop();}
    public static void begin(int depth) {
        if(!ModSettings.portalProfiler()) return;
        String kind=PortalRenderer.getInstance().recursion>0?"portal":CONTEXT.isEmpty()?(depth==1?"main":"nested"):CONTEXT.peek();
        ViewTimings.Span span=CPU.begin(kind,depth,System.nanoTime());
        Slot slot=acquire();if(slot!=null) {slot.active=true;ARBTimerQuery.glQueryCounter(slot.start,ARBTimerQuery.GL_TIMESTAMP);ACTIVE.put(span,slot);}
    }
    public static String section(String name) {if(CPU.depth()>0) CPU.section(name,System.nanoTime());return name;}
    public static void end(int depth) {
        if(CPU.depth()==0) return;
        ViewTimings.Span span=CPU.end(depth,System.nanoTime());if(span==null) return;
        completedViews++;
        Slot slot=ACTIVE.remove(span);
        if(slot!=null) {slot.total=span.totals;finish(slot);}
    }
    public static void newFrame() {
        if(CPU.depth()>0) {
            abortedViews+=CPU.depth(); CPU.abort();
            for(Slot slot:ACTIVE.values()) {slot.total=null;finish(slot);}ACTIVE.clear();
        }
        CONTEXT.clear();
        if(!ModSettings.portalProfiler()) {stop();return;}
        prepareQueries();poll();frames++;
        long now=System.nanoTime();
        if(lastReport==0) lastReport=now;
        if(now-lastReport<1000000000L) return;
        if(CPU.totals.isEmpty()) {frames=0;lastReport=now;return;}
        updateReport(); CPU.totals.clear(); frames=0;lastReport=now;
        if(now-lastLog>=5000000000L) {for(String line:report) org.apache.logging.log4j.LogManager.getLogger("SablePortalProfile").info(line);lastLog=now;}
    }
    private static boolean supported() {
        org.lwjgl.opengl.GLCapabilities caps=GL.getCapabilities();
        return caps.OpenGL33||caps.GL_ARB_timer_query;
    }
    private static Slot acquire() {
        if(!supported()) return null;
        for(Slot slot:QUERIES) if(!slot.active&&!slot.pending) return slot;
        return null;
    }
    private static void prepareQueries() {
        if(QUERIES.size()>=MAX_QUERIES||!supported()) return;
        // Some Intel drivers return query ID zero if generated inside an elapsed-time query.
        // Prepare at frame boundaries; skip GPU sampling while another profiler owns that scope.
        if(GL15.glGetQueryi(ARBTimerQuery.GL_TIME_ELAPSED,GL15.GL_CURRENT_QUERY)!=0) return;
        while(QUERIES.size()<MAX_QUERIES) {
            int start=GL15.glGenQueries(),end=GL15.glGenQueries();
            if(start==0||end==0) {
                if(start!=0) GL15.glDeleteQueries(start);
                if(end!=0) GL15.glDeleteQueries(end);
                return;
            }
            QUERIES.add(new Slot(start,end));
        }
    }
    private static void finish(Slot slot) {ARBTimerQuery.glQueryCounter(slot.end,ARBTimerQuery.GL_TIMESTAMP);slot.active=false;slot.pending=true;}
    public static void poll() {
        for(Slot slot:QUERIES) {
            if(!slot.pending || GL15.glGetQueryObjecti(slot.end,GL15.GL_QUERY_RESULT_AVAILABLE)==0
                ||GL15.glGetQueryObjecti(slot.start,GL15.GL_QUERY_RESULT_AVAILABLE)==0) continue;
            long elapsed=ARBTimerQuery.glGetQueryObjectui64(slot.end,GL15.GL_QUERY_RESULT)-ARBTimerQuery.glGetQueryObjectui64(slot.start,GL15.GL_QUERY_RESULT);
            if(slot.total!=null && elapsed>=0) {slot.total.gpuNanos+=elapsed;slot.total.gpuSamples++;completedGpu++;}
            slot.pending=false;slot.total=null;
        }
    }
    private static double ms(long nanos,long samples) {return nanos/Math.max(1.0,samples)/1000000.0;}
    private static void updateReport() {
        report=new ArrayList<>();report.add("Sable portal views: CPU self / GPU inclusive (ms/view)");
        List<ViewTimings.Totals> rows=new ArrayList<>(CPU.totals.values());rows.sort((a,b)->Long.compare(b.inclusive,a.inclusive));
        for(int i=0;i<rows.size();i++) {
            ViewTimings.Totals total=rows.get(i);
            report.add(String.format(Locale.ROOT,"%s x%.1f/frame CPU %.2f GPU %s",total.key,total.samples/(double)Math.max(1,frames),ms(total.self,total.samples),
                total.gpuSamples==0?"pending/unavailable":String.format(Locale.ROOT,"%.2f",ms(total.gpuNanos,total.gpuSamples))));
            report.add(String.format(Locale.ROOT,"  setup %.2f terrain %.2f entities %.2f tiles %.2f other %.2f",ms(total.phases[0],total.samples),ms(total.phases[1],total.samples),ms(total.phases[2],total.samples),ms(total.phases[3],total.samples),ms(total.phases[4],total.samples)));
        }
        long allocations=PortalSnapshots.POOL.created-created,hits=PortalSnapshots.POOL.reused-reused;
        created=PortalSnapshots.POOL.created;reused=PortalSnapshots.POOL.reused;
        report.add("Chunk snapshots: "+hits+" buffers reused, "+allocations+" new; aborted views "+abortedViews);
    }
    public static List<String> summary() {updateReport();return new ArrayList<>(report);}
    @SubscribeEvent public static void overlay(RenderGameOverlayEvent.Text event) {
        if(ModSettings.portalProfiler() && Minecraft.func_71410_x().field_71474_y.field_74330_P && !report.isEmpty()) {
            event.getLeft().addAll(report.subList(0,Math.min(9,report.size()-1)));
            event.getLeft().add(report.get(report.size()-1));
        }
    }
    public static void stop() {
        for(Slot slot:QUERIES) {GL15.glDeleteQueries(slot.start);GL15.glDeleteQueries(slot.end);}
        QUERIES.clear();ACTIVE.clear();CPU.abort();CPU.totals.clear();CONTEXT.clear();report.clear();lastReport=0;frames=0;
        created=PortalSnapshots.POOL.created;reused=PortalSnapshots.POOL.reused;
    }
    public static int pendingQueries() {int n=0;for(Slot slot:QUERIES) if(slot.pending||slot.active)n++;return n;}
    private static final class Slot {
        final int start,end;boolean active,pending;ViewTimings.Totals total;
        Slot(int start,int end) {this.start=start;this.end=end;}
    }
}
