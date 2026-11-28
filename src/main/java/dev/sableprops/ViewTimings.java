package dev.sableprops;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/** Explicit clock inputs make nested CPU accounting independently verifiable. */
public final class ViewTimings {
    public static final int SETUP=0,TERRAIN=1,ENTITIES=2,TILES=3,OTHER=4;
    private final Deque<Span> stack=new ArrayDeque<>();
    public final Map<String,Totals> totals=new LinkedHashMap<>();
    public Span begin(String kind,int depth,long now) {
        if(!stack.isEmpty()) stack.peek().pause(now);
        Totals total=totals.computeIfAbsent(kind+" d"+Math.min(depth,32),key->new Totals(key));
        Span span=new Span(total,depth,now); stack.push(span);return span;
    }
    public void section(String name,long now) {
        if(stack.isEmpty()) return;
        Span span=stack.peek();span.pause(now);
        span.phase=name.equals("terrain_setup")||name.equals("culling")?SETUP:name.equals("terrain")?TERRAIN:
            name.equals("entities")?ENTITIES:name.equals("blockentities")?TILES:OTHER;
        span.mark=now;
    }
    public Span end(int depth,long now) {
        if(stack.isEmpty()||stack.peek().depth!=depth) return null;
        Span span=stack.pop();span.pause(now);span.totals.samples++;span.totals.inclusive+=now-span.start;
        for(int i=0;i<5;i++) {span.totals.phases[i]+=span.phases[i];span.totals.self+=span.phases[i];}
        if(!stack.isEmpty()) stack.peek().mark=now;
        return span;
    }
    public int depth() {return stack.size();}
    public void abort() {stack.clear();}
    public static final class Span {
        public final Totals totals; public final int depth; final long start; long mark; int phase=SETUP; final long[] phases=new long[5];
        Span(Totals totals,int depth,long now) {this.totals=totals;this.depth=depth;start=mark=now;}
        void pause(long now) {phases[phase]+=Math.max(0,now-mark);mark=now;}
    }
    public static final class Totals {
        public final String key;public long samples,inclusive,self,gpuSamples,gpuNanos;public final long[] phases=new long[5];
        Totals(String key) {this.key=key;}
    }
}
