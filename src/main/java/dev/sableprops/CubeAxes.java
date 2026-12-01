package dev.sableprops;
import net.minecraft.util.math.vector.Vector3d;
/** Rotation about a world axis only; the axis itself never follows body rotation. */
public final class CubeAxes {
    private CubeAxes() {}
    public static Vector3d axis(int i) {return i==0?new Vector3d(1,0,0):i==1?new Vector3d(0,1,0):new Vector3d(0,0,1);}
    public static Vector3d baseNormal(int i) {return i==0?new Vector3d(0,0,1):new Vector3d(1,0,0);}
    public static double roll(int i,Vector3d camera) {
        Vector3d axis=axis(i),base=baseNormal(i);
        Vector3d projected=camera.func_178788_d(axis.func_186678_a(camera.func_72430_b(axis)));
        if(projected.func_189985_c()<1e-12) return 0;
        Vector3d normal=projected.func_72432_b();
        return Math.toDegrees(Math.atan2(axis.func_72430_b(base.func_72431_c(normal)),base.func_72430_b(normal)));
    }
    public static double support(net.minecraft.util.math.AxisAlignedBB box,net.minecraft.util.math.vector.Quaternion rotation,int i) {
        net.minecraft.util.math.vector.Quaternion inverse=new net.minecraft.util.math.vector.Quaternion(rotation);inverse.func_195892_e();
        Vector3d n=PropGeometry.rotate(inverse,axis(i));
        return n.field_72450_a*(n.field_72450_a>=0?box.field_72336_d:box.field_72340_a)
            +n.field_72448_b*(n.field_72448_b>=0?box.field_72337_e:box.field_72338_b)
            +n.field_72449_c*(n.field_72449_c>=0?box.field_72334_f:box.field_72339_c);
    }
}
