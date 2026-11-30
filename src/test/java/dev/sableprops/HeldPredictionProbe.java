package dev.sableprops;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
final class HeldPredictionProbe {
    static void check() {
        HeldPrediction prediction=new HeldPrediction();
        PropPose server=new PropPose(Vector3d.field_186680_a,new Quaternion(0,0,0,1),Vector3d.field_186680_a,1,false);
        Vector3d shown=prediction.sample(server,new Vector3d(1,0,0),true,1d/60,(a,b)->b);
        require(shown.field_72450_a>.9,"A delayed snapshot must not delay local held movement");
        shown=prediction.sample(server,new Vector3d(5,0,0),true,1d/60,(a,b)->b);
        require(shown.func_72433_c()<=1.50001,"Prediction exceeded its authoritative correction budget");
        shown=prediction.sample(server,new Vector3d(1,0,0),true,1d/60,(a,b)->new Vector3d(Math.min(.25,b.field_72450_a),0,0));
        require(shown.field_72450_a<=.25,"Predicted held movement ignored collision clipping");
        for(int i=0;i<20;i++) shown=prediction.sample(server,null,false,1d/60,(a,b)->b);
        require(shown.func_189985_c()<1e-9&&!prediction.active(),"Dropping did not converge back to the server without a handoff");
        PropPose crossed=new PropPose(new Vector3d(100,0,0),new Quaternion(0,0,0,1),Vector3d.field_186680_a,2,false);
        shown=prediction.sample(crossed,null,false,1d/60,(a,b)->b);
        require(shown.equals(crossed.feet),"Portal epoch changes must not interpolate across the world");
        System.out.println("HELD_PREDICTION_PASS delayed snapshot, bounded lead, collision clamp, release, portal epoch");
    }
    private static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
}
