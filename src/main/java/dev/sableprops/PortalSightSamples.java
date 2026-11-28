package dev.sableprops;

import java.util.Arrays;
import java.util.function.IntPredicate;

/** Same 8x16 visibility grid as PortalMod; visit central samples first. */
public final class PortalSightSamples {
    private static final int[] ORDER;
    static {
        Integer[] indices=new Integer[128]; for(int i=0;i<128;i++) indices[i]=i;
        Arrays.sort(indices,(a,b)->Double.compare(radius(a),radius(b)));
        ORDER=new int[128]; for(int i=0;i<128;i++) ORDER[i]=indices[i];
    }
    private PortalSightSamples() {}
    public static double x(int index) { return -1+2*(index%8)/7.0; }
    public static double y(int index) { return -1+2*(index/8)/15.0; }
    private static double radius(int index) { return x(index)*x(index)+y(index)*y(index); }
    public static boolean visible(IntPredicate ray) { for(int index:ORDER) if(ray.test(index)) return true; return false; }
}
