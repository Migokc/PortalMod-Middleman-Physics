package dev.sableprops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.math.vector.Vector3d;

/** Orthographic skylight shadow of a transformed box, clipped to a receiver face. */
public final class ShadowGeometry {
    private ShadowGeometry() {}
    public static List<Vector3d> project(Vector3d[] box, Vector3d origin, Vector3d u, Vector3d v) {
        return project(box, origin, u, v, true);
    }
    private static List<Vector3d> project(Vector3d[] box, Vector3d origin, Vector3d u, Vector3d v, boolean clipped) {
        Vector3d normal = u.func_72431_c(v).func_72432_b();
        if (normal.field_72448_b < .01) { normal = normal.func_186678_a(-1); }
        if (normal.field_72448_b < .01) return Collections.emptyList();
        List<Vector3d> volume = new ArrayList<>();
        double[] gap = new double[8];
        for (int i = 0; i < 8; i++) {
            gap[i] = box[i].func_178788_d(origin).func_72430_b(normal);
            if (gap[i] > .00001) volume.add(box[i]);
        }
        for (int i = 0; i < 8; i++) for (int bit = 1; bit <= 4; bit *= 2) {
            int j = i ^ bit;
            if (i < j && gap[i] * gap[j] < 0) {
                double t = gap[i] / (gap[i] - gap[j]);
                volume.add(box[i].func_178787_e(box[j].func_178788_d(box[i]).func_186678_a(t)));
            }
        }
        List<Point> points = new ArrayList<>();
        for (Vector3d point : volume) {
            double drop = Math.max(0, point.func_178788_d(origin).func_72430_b(normal) / normal.field_72448_b);
            Vector3d local = point.func_72441_c(0, -drop, 0).func_178788_d(origin);
            points.add(new Point(local.func_72430_b(u) / u.func_189985_c(), local.func_72430_b(v) / v.func_189985_c()));
        }
        List<Point> hull = hull(points);
        if (clipped) for (int axis = 0; axis < 2; axis++) { hull = clip(hull, axis, 0, true); hull = clip(hull, axis, 1, false); }
        List<Vector3d> result = new ArrayList<>();
        for (Point point : hull) result.add(origin.func_178787_e(u.func_186678_a(point.x)).func_178787_e(v.func_186678_a(point.y)));
        return result;
    }

    /** Feather in world space before clipping, so receiver block boundaries cannot become shadow borders. */
    public static List<Vertex[]> soft(Vector3d[] box, Vector3d origin, Vector3d u, Vector3d v, double blur, double strength) {
        List<Vector3d> hull = project(box, origin, u, v, false);
        List<Vertex[]> result = new ArrayList<>();
        if (hull.size() < 3) return result;
        double signedArea = 0;
        Vector3d center = Vector3d.field_186680_a;
        for (int i=0;i<hull.size();i++) {
            Vector3d a=hull.get(i), b=hull.get((i+1)%hull.size());
            Vector3d base=hull.get(0);
            signedArea += (a.field_72450_a-base.field_72450_a)*(b.field_72449_c-base.field_72449_c)
                -(b.field_72450_a-base.field_72450_a)*(a.field_72449_c-base.field_72449_c);
            center=center.func_178787_e(a);
        }
        if (Math.abs(signedArea)<1e-9) return result;
        if (signedArea<0) Collections.reverse(hull);
        center=center.func_186678_a(1.0/hull.size());
        double radius=Double.POSITIVE_INFINITY;
        for(int i=0;i<hull.size();i++) {
            Vector3d a=hull.get(i),b=hull.get((i+1)%hull.size());
            double dx=b.field_72450_a-a.field_72450_a,dz=b.field_72449_c-a.field_72449_c,len=Math.hypot(dx,dz);
            radius=Math.min(radius,Math.abs(dx*(center.field_72449_c-a.field_72449_c)-dz*(center.field_72450_a-a.field_72450_a))/len);
        }
        double inner=Math.min(blur,radius*.6);
        strength*=Math.min(1,radius/blur);
        double[] widths={-inner,-inner*.4,blur*.4,blur};
        double[] alpha={strength,strength*.82,strength*.18,0};
        List<Vertex[]> rings=new ArrayList<>();
        Vector3d normal=u.func_72431_c(v).func_72432_b();
        for(int ring=0;ring<widths.length;ring++) {
            Vertex[] vertices=new Vertex[hull.size()];
            for(int i=0;i<hull.size();i++) {
                Vector3d a=hull.get((i+hull.size()-1)%hull.size()),b=hull.get(i),c=hull.get((i+1)%hull.size());
                double ax=b.field_72450_a-a.field_72450_a,az=b.field_72449_c-a.field_72449_c,al=Math.hypot(ax,az);
                double bx=c.field_72450_a-b.field_72450_a,bz=c.field_72449_c-b.field_72449_c,bl=Math.hypot(bx,bz);
                double nx=az/al,nz=-ax/al,mx=bz/bl,mz=-bx/bl;
                double amount=widths[ring]/Math.max(1e-8,1+nx*mx+nz*mz);
                if(widths[ring]>0) {
                    double reach=Math.hypot(nx+mx,nz+mz)*Math.abs(amount);
                    if(reach>2*widths[ring]) amount*=2*widths[ring]/reach;
                }
                double x=b.field_72450_a+(nx+mx)*amount,z=b.field_72449_c+(nz+mz)*amount;
                double y=origin.field_72448_b-(normal.field_72450_a*(x-origin.field_72450_a)+normal.field_72449_c*(z-origin.field_72449_c))/normal.field_72448_b;
                vertices[i]=new Vertex(new Vector3d(x,y,z),alpha[ring]);
            }
            rings.add(vertices);
        }
        Vertex[] inside=rings.get(0);
        for(int i=1;i+1<inside.length;i++) triangle(result,inside[0],inside[i],inside[i+1],origin,u,v);
        for(int ring=1;ring<rings.size();ring++) for(int i=0;i<hull.size();i++) {
            int j=(i+1)%hull.size(); Vertex[] a=rings.get(ring-1),b=rings.get(ring);
            triangle(result,a[i],b[i],b[j],origin,u,v); triangle(result,a[i],b[j],a[j],origin,u,v);
        }
        return result;
    }
    private static void triangle(List<Vertex[]> result,Vertex a,Vertex b,Vertex c,Vector3d origin,Vector3d u,Vector3d v) {
        List<Vertex> polygon=new ArrayList<>(java.util.Arrays.asList(a,b,c));
        for(Vector3d axis:new Vector3d[]{u,v}) for(int edge=0;edge<=1;edge++) {
            List<Vertex> clipped=new ArrayList<>();
            if(polygon.isEmpty()) return;
            Vertex previous=polygon.get(polygon.size()-1);
            double before=coordinate(previous,origin,axis)-edge;
            for(Vertex next:polygon) {
                double after=coordinate(next,origin,axis)-edge;
                boolean inA=edge==0?before>=-1e-9:before<=1e-9,inB=edge==0?after>=-1e-9:after<=1e-9;
                if(inA!=inB) {
                    double t=before/(before-after);
                    clipped.add(new Vertex(previous.point.func_178787_e(next.point.func_178788_d(previous.point).func_186678_a(t)),
                        previous.alpha+(next.alpha-previous.alpha)*t));
                }
                if(inB) clipped.add(next);
                previous=next;before=after;
            }
            polygon=clipped;
        }
        for(int i=1;i+1<polygon.size();i++) result.add(new Vertex[]{polygon.get(0),polygon.get(i),polygon.get(i+1)});
    }
    private static double coordinate(Vertex vertex,Vector3d origin,Vector3d axis) {
        return vertex.point.func_178788_d(origin).func_72430_b(axis)/axis.func_189985_c();
    }
    public static final class Vertex {
        public final Vector3d point; public final double alpha;
        Vertex(Vector3d point,double alpha) {this.point=point;this.alpha=alpha;}
    }
    private static List<Point> hull(List<Point> points) {
        if (points.size() < 3) return Collections.emptyList();
        points.sort(Comparator.comparingDouble((Point p) -> p.x).thenComparingDouble(p -> p.y));
        List<Point> result = new ArrayList<>();
        for (Point p : points) add(result, p, 0);
        int lower = result.size();
        for (int i = points.size() - 2; i >= 0; i--) add(result, points.get(i), lower - 1);
        if (!result.isEmpty()) result.remove(result.size() - 1);
        return result;
    }
    private static void add(List<Point> result, Point p, int floor) {
        while (result.size() >= floor + 2) {
            Point a = result.get(result.size() - 2), b = result.get(result.size() - 1);
            if ((b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x) > 1e-10) break;
            result.remove(result.size() - 1);
        }
        result.add(p);
    }
    private static List<Point> clip(List<Point> polygon, int axis, double edge, boolean greater) {
        List<Point> result = new ArrayList<>();
        if (polygon.isEmpty()) return result;
        Point a = polygon.get(polygon.size() - 1);
        double da = a.value(axis) - edge;
        for (Point b : polygon) {
            double db = b.value(axis) - edge;
            boolean insideA = greater ? da >= 0 : da <= 0, insideB = greater ? db >= 0 : db <= 0;
            if (insideA != insideB) {
                double t = da / (da - db);
                result.add(new Point(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t));
            }
            if (insideB) result.add(b);
            a = b; da = db;
        }
        return result;
    }
    private static final class Point {
        final double x, y;
        Point(double x, double y) { this.x = x; this.y = y; }
        double value(int axis) { return axis == 0 ? x : y; }
    }
}
