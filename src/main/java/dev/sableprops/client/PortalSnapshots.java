package dev.sableprops.client;

import dev.sableprops.FrameListPool;
import dev.sableprops.ModSettings;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

public final class PortalSnapshots {
    public static final FrameListPool POOL=new FrameListPool(32);
    private PortalSnapshots() {}
    public static ObjectArrayList<Object> empty() {return POOL.empty(ModSettings.optimizedPortals());}
    public static ObjectArrayList<Object> copy(ObjectList<?> source) {return POOL.copy(source,ModSettings.optimizedPortals());}
    public static void newFrame() {if(ModSettings.optimizedPortals()) POOL.newFrame();else POOL.clear();}
}
