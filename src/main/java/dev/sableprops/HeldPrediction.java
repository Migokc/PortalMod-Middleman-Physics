package dev.sableprops;

import java.util.function.BiFunction;
import net.minecraft.util.math.vector.Vector3d;

/** Bounded local presentation prediction. Authoritative simulation never changes owners. */
public final class HeldPrediction {
    private Vector3d position,anchor;
    private int epoch=Integer.MIN_VALUE;
    private double releasing;
    public Vector3d sample(PropPose server,Vector3d localAnchor,boolean held,double seconds,
        BiFunction<Vector3d,Vector3d,Vector3d> clip) {
        seconds=Math.max(0,Math.min(.1,seconds));
        boolean reset=position==null||epoch!=server.epoch||position.func_72436_e(server.feet)>9;
        if(reset) {position=server.feet;anchor=null;epoch=server.epoch;releasing=0;}
        boolean predict=held&&!server.recoveringCarry&&localAnchor!=null&&server.carryOffset.func_189985_c()<2.25;
        Vector3d target=server.feet;
        if(predict) {
            Vector3d delta=localAnchor.func_178788_d(server.feet.func_178788_d(server.carryOffset));
            predict=delta.func_189985_c()<36;
            if(predict) target=server.feet.func_178787_e(limit(delta,1.5));
        }
        if(predict) {
            if(anchor!=null) position=position.func_178787_e(limit(localAnchor.func_178788_d(anchor),1.5));
            position=reset?target:position.func_178787_e(target.func_178788_d(position).func_186678_a(1-Math.exp(-26*seconds)));
            anchor=localAnchor;releasing=.2;
        } else {
            anchor=null;releasing=Math.max(0,releasing-seconds);
            position=releasing>0?position.func_178787_e(server.feet.func_178788_d(position).func_186678_a(1-Math.exp(-24*seconds))):server.feet;
        }
        position=server.feet.func_178787_e(limit(position.func_178788_d(server.feet),1.5));
        position=clip.apply(server.feet,position);
        return position;
    }
    public boolean active() {return anchor!=null||releasing>0;}
    private static Vector3d limit(Vector3d vector,double maximum) {
        double length=vector.func_72433_c();return length>maximum?vector.func_186678_a(maximum/length):vector;
    }
}
