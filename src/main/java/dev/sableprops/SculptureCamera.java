package dev.sableprops;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

/** Client editor motion; never changes the player's position or sends movement packets. */
public final class SculptureCamera {
    public static int guiScale(int width,int height) {return Math.max(1,Math.min(3,Math.min(width/560,height/320)));}
    public Vector3d position;
    public float yaw,pitch;
    private int tools=1<<SculptureTransform.POSITION;
    public SculptureCamera(Vector3d position,float yaw,float pitch) {this.position=position;this.yaw=yaw;this.pitch=pitch;}
    public boolean tool(int kind) {return (tools&(1<<kind))!=0;}
    public void toggle(int kind) {tools^=1<<kind;}
    public void look(double dx,double dy) {yaw+=(float)dx*.25f;pitch=(float)Math.max(-89.9,Math.min(89.9,pitch+dy*.25));}
    public void frame(Vector3d target,double distance,Vector3d origin,double radius) {
        position=limit(target.func_178788_d(forward().func_186678_a(Math.max(.1,distance))),origin,radius);
        aim(target);
    }
    public Vector3d pan(double dx,double dy,Vector3d origin,double radius) {
        Vector3d before=position;
        Vector3d up=right().func_72431_c(forward());
        position=limit(position.func_178787_e(right().func_186678_a(-dx*.025)).func_178787_e(up.func_186678_a(dy*.025)),origin,radius);
        return position.func_178788_d(before);
    }
    public void orbit(Vector3d target,double dx,double dy,Vector3d origin,double radius) {
        double distance=position.func_72438_d(target);
        if(distance<.1) return;
        aim(target);
        float oldYaw=yaw,oldPitch=pitch;
        look(dx,dy);
        Vector3d next=target.func_178788_d(forward().func_186678_a(distance));
        if(next.func_72438_d(origin)>radius) {yaw=oldYaw;pitch=oldPitch;return;}
        position=next;
    }
    private void aim(Vector3d target) {
        Vector3d delta=target.func_178788_d(position);
        if(delta.func_189985_c()<1e-12) return;
        yaw=(float)Math.toDegrees(Math.atan2(-delta.field_72450_a,delta.field_72449_c));
        pitch=(float)Math.toDegrees(Math.atan2(-delta.field_72448_b,Math.hypot(delta.field_72450_a,delta.field_72449_c)));
    }
    public Vector3d forward() {
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        return new Vector3d(-Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p));
    }
    public Vector3d right() {double a=Math.toRadians(yaw);return new Vector3d(-Math.cos(a),0,-Math.sin(a));}
    public void move(double seconds,double forward,double right,double up,double speed,Vector3d origin,double radius) {
        Vector3d direction=forward().func_186678_a(forward).func_178787_e(right().func_186678_a(right)).func_72441_c(0,up,0);
        if(direction.func_189985_c()>1) direction=direction.func_72432_b();
        position=limit(position.func_178787_e(direction.func_186678_a(Math.max(0,Math.min(.1,seconds))*speed)),origin,radius);
    }
    public static Vector3d limit(Vector3d value,Vector3d origin,double radius) {
        Vector3d delta=value.func_178788_d(origin);double length=delta.func_72433_c();
        radius=Math.max(0,radius);
        return length>radius?origin.func_178787_e(delta.func_186678_a(radius/length)):value;
    }
    public static float bodyAlpha(Vector3d camera,AxisAlignedBB body) {
        double x=Math.max(body.field_72340_a,Math.min(body.field_72336_d,camera.field_72450_a));
        double y=Math.max(body.field_72338_b,Math.min(body.field_72337_e,camera.field_72448_b));
        double z=Math.max(body.field_72339_c,Math.min(body.field_72334_f,camera.field_72449_c));
        double t=Math.min(1,camera.func_72438_d(new Vector3d(x,y,z))/2);
        return (float)(t*t*(3-2*t));
    }
}
