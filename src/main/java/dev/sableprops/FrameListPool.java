package dev.sableprops;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import java.util.ArrayList;
import java.util.List;

/** Unique snapshots within a frame; reuse capacity only after all views have finished. */
public final class FrameListPool {
    private final int limit;
    private final List<ObjectArrayList<Object>> buffers=new ArrayList<>();
    private int used;
    public long created,reused,copiedEntries;
    public FrameListPool(int limit) {this.limit=limit;}
    public ObjectArrayList<Object> empty(boolean enabled) {
        if(!enabled || used>=limit) {created++;return new ObjectArrayList<>();}
        ObjectArrayList<Object> result;
        if(used==buffers.size()) {result=new ObjectArrayList<>(16);buffers.add(result);created++;}
        else {result=buffers.get(used);reused++;}
        used++; return result;
    }
    public ObjectArrayList<Object> copy(ObjectList<?> source,boolean enabled) {
        if(!enabled || used>=limit) {created++;copiedEntries+=source.size();return new ObjectArrayList<Object>(source);}
        ObjectArrayList<Object> result=empty(enabled);
        int count=source.size();
        // Pooled lists use explicit capacity: fastutil 8.2 cannot size() its default empty array.
        result.size(count);source.getElements(0,result.elements(),0,count);
        copiedEntries+=count;return result;
    }
    public void newFrame() {for(int i=0;i<used;i++) buffers.get(i).clear();used=0;}
    public void clear() {buffers.clear();used=0;}
    public int retained() {return buffers.size();}
}
