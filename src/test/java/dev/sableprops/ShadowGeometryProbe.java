package dev.sableprops;

import java.util.List;
import net.minecraft.util.math.vector.Vector3d;

final class ShadowGeometryProbe {
    static void check() {
        checkAmbientDirections();
        Vector3d[] box = new Vector3d[8];
        for (int i = 0; i < 8; i++) box[i] = new Vector3d((i & 1) == 0 ? 0 : 1, (i & 2) == 0 ? 2 : 3, (i & 4) == 0 ? 0 : 1);
        Vector3d u = new Vector3d(2, 0, 0), v = new Vector3d(0, 0, 2);
        List<Vector3d> shadow = ShadowGeometry.project(box, new Vector3d(-.5, 0, -.5), u, v);
        require(Math.abs(area(shadow) - 1) < 1e-8, "Box shadow is not its exact footprint");
        shadow = ShadowGeometry.project(box, new Vector3d(.5, 0, -.5), u, v);
        require(Math.abs(area(shadow) - .5) < 1e-8, "Shadow not clipped to receiver boundary");
        shadow = ShadowGeometry.project(box, new Vector3d(-.5, 4, -.5), u, v);
        require(shadow.isEmpty(), "Box cast shadow upward onto a higher receiver");
        shadow = ShadowGeometry.project(box, Vector3d.field_186680_a, new Vector3d(2, 1, 0), v);
        require(!shadow.isEmpty(), "Sloped receiver lost shadow");
        for (Vector3d p : shadow) require(Math.abs(p.field_72448_b - .5 * p.field_72450_a) < 1e-8, "Shadow detached from sloped receiver");
        shadow = ShadowGeometry.project(box, Vector3d.field_186680_a, new Vector3d(0, 2, 0), v);
        require(shadow.isEmpty(), "Vertical skylight shadow projected onto a vertical face");
        List<ShadowGeometry.Vertex[]> soft = ShadowGeometry.soft(box, new Vector3d(-.5,0,-.5), u,v,.24,.24);
        boolean feather=false, outside=false;
        for(ShadowGeometry.Vertex[] triangle:soft) for(ShadowGeometry.Vertex vertex:triangle) {
            require(vertex.alpha>=-1e-8 && vertex.alpha<=.2400001, "Invalid feather opacity");
            require(vertex.point.field_72450_a>=-.5000001 && vertex.point.field_72450_a<=1.5000001
                && vertex.point.field_72449_c>=-.5000001 && vertex.point.field_72449_c<=1.5000001, "Feather escaped its receiver");
            feather |= vertex.alpha>0 && vertex.alpha<.24;
            outside |= vertex.point.field_72450_a<0 || vertex.point.field_72450_a>1;
        }
        require(feather && outside, "Soft shadow lacks an actual penumbra");
        soft=ShadowGeometry.soft(box,Vector3d.field_186680_a,new Vector3d(2,1,0),v,.24,.24);
        for(ShadowGeometry.Vertex[] triangle:soft) for(ShadowGeometry.Vertex vertex:triangle)
            require(Math.abs(vertex.point.field_72448_b-.5*vertex.point.field_72450_a)<1e-8, "Feather floats above an angled receiver");
    }
    private static void checkAmbientDirections() {
        double expected=-1;
        for(net.minecraft.util.Direction side:net.minecraft.util.Direction.values()) {
            Vector3d normal=Vector3d.func_237491_b_(side.func_176730_m());
            Vector3d a=Math.abs(normal.field_72448_b)>.5?new Vector3d(1,0,0):new Vector3d(0,1,0);
            Vector3d b=normal.func_72431_c(a);
            Vector3d[] source=new Vector3d[8];
            for(int i=0;i<8;i++) source[i]=a.func_186678_a((i&1)==0?.5:1.5)
                .func_178787_e(normal.func_186678_a((i&2)==0?0:1)).func_178787_e(b.func_186678_a((i&4)==0?.5:1.5));
            List<ShadowGeometry.Vertex[]> contact=AmbientGeometry.contact(source,Vector3d.field_186680_a,a.func_186678_a(2),b.func_186678_a(2),normal);
            double weight=0;
            for(ShadowGeometry.Vertex[] t:contact) weight+=t[1].point.func_178788_d(t[0].point).func_72431_c(t[2].point.func_178788_d(t[0].point)).func_72433_c()
                *(t[0].alpha+t[1].alpha+t[2].alpha)/6;
            require(weight>.02,"Missing contact AO on "+side);
            if(expected<0) expected=weight; else require(Math.abs(expected-weight)<1e-8,"Contact AO depends on cardinal side");
            for(int i=0;i<8;i++) source[i]=source[i].func_178787_e(normal.func_186678_a(.51));
            require(AmbientGeometry.contact(source,Vector3d.field_186680_a,a.func_186678_a(2),b.func_186678_a(2),normal).isEmpty(),"Floating geometry caused contact AO");
            for(int i=0;i<8;i++) source[i]=source[i].func_178788_d(normal.func_186678_a(1.51));
            require(AmbientGeometry.contact(source,Vector3d.field_186680_a,a.func_186678_a(2),b.func_186678_a(2),normal).isEmpty(),"Flush backing caused an AO seam");
            for(int i=0;i<8;i++) source[i]=source[i].func_178787_e(normal.func_186678_a(.25));
            require(!AmbientGeometry.contact(source,Vector3d.field_186680_a,a.func_186678_a(2),b.func_186678_a(2),normal).isEmpty(),"Partly embedded Sculpture lost contact AO");
        }
    }
    private static double area(List<Vector3d> polygon) {
        double sum = 0;
        for (int i = 0; i < polygon.size(); i++) {
            Vector3d a = polygon.get(i), b = polygon.get((i + 1) % polygon.size());
            sum += a.field_72450_a * b.field_72449_c - b.field_72450_a * a.field_72449_c;
        }
        return Math.abs(sum) * .5;
    }
    private static void require(boolean pass, String message) { if (!pass) throw new AssertionError(message); }
}
