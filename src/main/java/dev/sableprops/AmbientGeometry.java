package dev.sableprops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.vector.Vector3d;

/** Short-range contact occlusion in a receiver's plane, independent of the block grid. */
public final class AmbientGeometry {
    private AmbientGeometry() {}
    public static List<ShadowGeometry.Vertex[]> contact(Vector3d[] corners,Vector3d origin,Vector3d u,Vector3d v,Vector3d normal) {
        Vector3d a=u.func_72432_b(), b=v.func_72432_b();
        Vector3d[] local=new Vector3d[8];
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(int i=0;i<8;i++) {
            Vector3d p=corners[i].func_178788_d(origin);
            double gap=p.func_72430_b(normal);
            min=Math.min(min,gap);max=Math.max(max,gap);
            local[i]=new Vector3d(p.func_72430_b(a),gap,p.func_72430_b(b));
        }
        // A coplanar continuation/backing has no volume in front of this face.
        if(max<.001 || min>=.5) return Collections.emptyList();
        List<ShadowGeometry.Vertex[]> result=new ArrayList<>();
        for(ShadowGeometry.Vertex[] triangle:ShadowGeometry.soft(local,Vector3d.field_186680_a,
            new Vector3d(u.func_72433_c(),0,0),new Vector3d(0,0,v.func_72433_c()),.35,.24*(1-2*Math.max(0,min)))) {
            ShadowGeometry.Vertex[] world=new ShadowGeometry.Vertex[3];
            for(int i=0;i<3;i++) {
                Vector3d p=triangle[i].point;
                world[i]=new ShadowGeometry.Vertex(origin.func_178787_e(a.func_186678_a(p.field_72450_a))
                    .func_178787_e(b.func_186678_a(p.field_72449_c)),triangle[i].alpha);
            }
            result.add(world);
        }
        return result;
    }
}
