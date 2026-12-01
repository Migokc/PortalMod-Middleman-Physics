package dev.sableprops;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.AxisAlignedBB;
final class CubeAxesProbe {
    static void check() {
        for(int i=0;i<3;i++) for(Vector3d camera:new Vector3d[]{new Vector3d(3,4,-5),new Vector3d(-3,-2,7),CubeAxes.axis(i)}) {
            double roll=CubeAxes.roll(i,camera);require(Double.isFinite(roll),"Axial camera made the marker unstable");
            Vector3d axis=CubeAxes.axis(i);Quaternion q=new Vector3f(axis).func_229187_a_((float)roll);
            require(PropGeometry.rotate(q,axis).func_72438_d(axis)<1e-6,"Facing the camera rotated a world axis");
            Vector3d normal=PropGeometry.rotate(q,CubeAxes.baseNormal(i));
            Vector3d view=camera.func_178788_d(axis.func_186678_a(camera.func_72430_b(axis)));
            if(view.func_189985_c()>1e-10) require(normal.func_72430_b(view.func_72432_b())>.99999,"Marker did not face camera around its own axis");
            Vector3d cross=PropGeometry.rotate(new Vector3f(axis).func_229187_a_((float)roll+90),CubeAxes.baseNormal(i));
            require(Math.abs(cross.func_72430_b(normal))<1e-6,"Duplicated marker was not perpendicular");
        }
        AxisAlignedBB body=new AxisAlignedBB(-.375,-.375,-.375,.375,.375,.375);
        double half=CubeAxes.support(body,new Quaternion(0,45,0,true),0);
        require(Math.abs(half-Math.sqrt(2)*.375)<1e-6,"World marker did not follow the rotated hull surface");
        System.out.println("SCULPTURE_CUBE_AXES_PASS world-axis invariance, axial camera, camera roll, perpendicular cross, hull support");
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
