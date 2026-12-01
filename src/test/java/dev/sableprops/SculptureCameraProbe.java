package dev.sableprops;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.AxisAlignedBB;
final class SculptureCameraProbe {
    static void check() {
        SculptureCamera camera=new SculptureCamera(new Vector3d(2,4,8),0,0);
        require(SculptureCamera.guiScale(1920,1080)==3,"Full HD editor did not choose scale 3");
        require(SculptureCamera.guiScale(1280,720)==2,"Small editor window did not choose scale 2");
        require(SculptureCamera.guiScale(854,480)==1,"Compact editor window did not choose scale 1");
        Vector3d target=new Vector3d(3,2,5);
        SculptureCamera orbit=new SculptureCamera(new Vector3d(3,2,-5),0,0);
        orbit.frame(target,10,Vector3d.field_186680_a,64);
        orbit.orbit(target,120,80,Vector3d.field_186680_a,64);
        require(Math.abs(orbit.position.func_72438_d(target)-10)<1e-6,"Orbit changed camera distance");
        require(orbit.forward().func_72430_b(target.func_178788_d(orbit.position).func_72432_b())>.999999,"Orbit stopped facing its center");
        require(orbit.position.field_72450_a>7,"Orbit drag panned instead of circling");
        Vector3d beforePan=orbit.position;
        float panYaw=orbit.yaw,panPitch=orbit.pitch;
        Vector3d pan=orbit.pan(20,-10,Vector3d.field_186680_a,64);
        require(pan.func_72433_c()>.5&&orbit.position.func_72438_d(beforePan.func_178787_e(pan))<1e-8,"Pan did not translate the camera");
        require(orbit.yaw==panYaw&&orbit.pitch==panPitch,"Panning rotated the camera");
        target=target.func_178787_e(pan);
        orbit.orbit(target,10,5,Vector3d.field_186680_a,64);
        require(Math.abs(orbit.position.func_72438_d(target)-10)<1e-6,"Panning did not retain the translated orbit focus");
        orbit.orbit(target,1000,1000,Vector3d.field_186680_a,12);
        require(orbit.position.func_72438_d(Vector3d.field_186680_a)<=12,"Orbit escaped render distance");
        orbit.frame(target,30,Vector3d.field_186680_a,8);
        require(orbit.position.func_72438_d(Vector3d.field_186680_a)<=8.000001,"Frame escaped render distance");
        require(orbit.forward().func_72430_b(target.func_178788_d(orbit.position).func_72432_b())>.999999,"Clamped Frame missed its center");
        for(float yaw:new float[]{0,90,180,270}) {
            SculptureCamera facing=new SculptureCamera(Vector3d.field_186680_a,yaw,0);
            Vector3d expected=facing.forward().func_72431_c(new Vector3d(0,1,0));
            facing.move(.1,0,1,0,1,Vector3d.field_186680_a,32);
            require(facing.position.func_72430_b(expected)>.09,"Right input moved left at yaw="+yaw);
        }
        Vector3d origin=camera.position;
        for(int i=0;i<1000;i++) camera.move(.05,1,1,1,24,origin,32);
        require(camera.position.func_72438_d(origin)<=32.000001,"Diagonal flight escaped render range");
        camera.move(0,1,0,0,24,origin,16);
        require(camera.position.func_72438_d(origin)<=16.000001,"Reducing render distance did not clamp an idle camera");
        camera.look(10000,10000);require(camera.pitch<90,"Camera flipped past vertical");
        camera.toggle(SculptureTransform.ROTATION);camera.toggle(SculptureTransform.SIZE);
        require(camera.tool(SculptureTransform.POSITION)&&camera.tool(SculptureTransform.ROTATION)&&camera.tool(SculptureTransform.SIZE),"Tools replaced one another");
        camera.toggle(SculptureTransform.SIZE);require(camera.tool(SculptureTransform.POSITION)&&!camera.tool(SculptureTransform.SIZE),"Toggle changed unrelated tool");
        AxisAlignedBB body=new AxisAlignedBB(0,0,0,1,2,1);
        require(SculptureCamera.bodyAlpha(new Vector3d(.5,1,.5),body)==0,"Inside-body camera obstructed");
        require(Math.abs(SculptureCamera.bodyAlpha(new Vector3d(2,1,.5),body)-.5)<.001,"Body fade was not smooth at one block");
        require(SculptureCamera.bodyAlpha(new Vector3d(3,1,.5),body)==1,"Body did not recover opacity at two blocks");
        System.out.println("SCULPTURE_CAMERA_PASS bounded flight, live distance reduction, combined tools, smooth body fade");
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
