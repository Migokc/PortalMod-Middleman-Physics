package dev.sableprops;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

final class PortalWorkProbe {
    static void check() {
        FrameListPool pool=new FrameListPool(2);
        Object one=new Object(),two=new Object();
        ObjectArrayList<Object> source=new ObjectArrayList<>();source.add(one);source.add(two);
        ObjectArrayList<Object> parent=pool.copy(source,true); source.clear();source.add(two);
        ObjectArrayList<Object> child=pool.copy(source,true);
        require(parent!=child && parent.size()==2 && parent.get(0)==one,"Nested snapshot overwrote its parent");
        ObjectArrayList<Object> overflow=pool.copy(source,true);
        require(overflow!=parent&&overflow!=child&&pool.retained()==2,"Snapshot pool is not bounded");
        pool.newFrame();require(parent.isEmpty()&&child.isEmpty(),"Old snapshots retained chunk references");
        require(pool.copy(source,true)==parent && pool.created==3 && pool.reused==1,"Next frame did not reuse snapshot storage");
        require(pool.copy(source,false)!=child,"Disabled optimization borrowed pooled storage");
        pool.clear();require(pool.retained()==0,"World cleanup retained snapshot arrays");

        ViewTimings timing=new ViewTimings();
        timing.begin("main",1,0);timing.section("terrain_setup",10);
        timing.begin("portal",2,20);timing.section("entities",30);timing.end(2,50);
        timing.section("terrain",60);timing.end(1,100);
        ViewTimings.Totals main=timing.totals.get("main d1"),portal=timing.totals.get("portal d2");
        require(main.inclusive==100&&main.self==70&&portal.self==30,"Nested CPU time was counted twice");
        require(main.phases[ViewTimings.SETUP]==30&&main.phases[ViewTimings.TERRAIN]==40&&portal.phases[ViewTimings.ENTITIES]==20,"Per-view CPU phases lost time");
        timing.begin("main",1,110);require(timing.end(2,120)==null&&timing.depth()==1,"An unprofiled child ended its parent");
        timing.abort();require(timing.depth()==0,"Aborted view leaked profiler state");
    }
    private static void require(boolean value,String why) {if(!value)throw new AssertionError(why);}
}
