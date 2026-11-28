package dev.sableprops;
import java.util.Collections;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
final class BeamGeometryProbe {
 static void check(){
  PanelFrame frame=new PanelFrame(new Vector3d(.5,.5,.5),Vector3f.field_229179_b_.func_229187_a_(27),new AxisAlignedBB(-.4,-1.0/32,-.4,.4,1.0/32,.4));
  BeamGeometry.Scene scene=new BeamGeometry.Scene(Collections.singletonList(BeamGeometry.box(frame)));
  Vector3d from=new Vector3d(.31,2,.37),to=new Vector3d(.31,-1,.37);
  Vector3d exact=PropGeometry.clip(frame.localBox,frame.center,frame.rotation,from,to).orElseThrow(()->new AssertionError("Missing thin surface fixture"));
  BeamGeometry.Hit hit=scene.trace(from,to);
  require(hit!=null&&hit.point.func_72438_d(exact)<1e-6,"Trace must hug rotated one-pixel surface");
  require(Math.abs(hit.normal.func_72433_c()-1)<1e-9&&Math.abs(hit.normal.func_72430_b(frame.hull().axes[4]))>1-1e-9,"True transformed face normal");
  require(scene.trace(new Vector3d(.9,2,.9),new Vector3d(.9,-1,.9))==null,"Broad bounds must not become occluders");
  Vector3d shift=new Vector3d(143,82,-317);
  BeamGeometry.Scene moved=new BeamGeometry.Scene(Collections.singletonList(BeamGeometry.box(new PanelFrame(frame.center.func_178787_e(shift),frame.rotation,frame.localBox))));
  BeamGeometry.Hit translated=moved.trace(from.func_178787_e(shift),to.func_178787_e(shift));
  require(translated!=null&&Math.abs(translated.fraction-hit.fraction)<1e-10,"Translation-invariant ray trace");
  // Clipping must preserve a straight rotated outline and interpolate light attributes.
  BeamGeometry.Surface top=scene.surfaces().stream().filter(f->f.normal.func_72430_b(frame.hull().axes[4])>.99999).findFirst().get();
  Vector3d clipNormal=top.normal,base=top.corners[0];double[] wide=new double[16];
  Vector3d clipU=frame.hull().axes[3],clipV=frame.hull().axes[5];
  for(int c=0;c<4;c++){double a=c==1||c==2?1.2:-.2,b=c>=2?1.2:-.2;Vector3d p=base.func_178787_e(clipU.func_186678_a(a)).func_178787_e(clipV.func_186678_a(b));wide[c*4]=p.field_72450_a;wide[c*4+1]=p.field_72448_b;wide[c*4+2]=p.field_72449_c;wide[c*4+3]=a;}
  java.util.List<double[]> polygons=scene.clipSurface(wide,4,Vector3d.field_186680_a,clipNormal);
  require(polygons.size()==1,"Clipped face missing");
  for(int i=0;i<polygons.get(0).length;i+=4){double[] p=polygons.get(0);Vector3d d=new Vector3d(p[i],p[i+1],p[i+2]).func_178788_d(base);require(d.func_72430_b(clipU)>=-1e-8&&d.func_72430_b(clipU)<=.8+1e-8,"Clipped outline escaped geometry");require(Math.abs(p[i+3]-d.func_72430_b(clipU))<1e-8,"Light attribute changed while clipping");}
  for(String part:new String[]{"foot","head","r1","r2"}){
   BeamGeometry.Part mesh=BeamGeometry.mesh(Vector3d.field_186680_a,Vector3f.field_229179_b_.func_229187_a_(0),part,1,2.3);
   require(mesh!=null,"Missing piston mesh "+part);
   int rays=0;
   for(PistonMesh.Quad q:PistonMesh.build(part,1,2.3)){
    Vector3d p=Vector3d.field_186680_a;for(double[] v:q.vertices)p=p.func_72441_c(v[0]/4,v[1]/4,v[2]/4);
    Vector3d n=Vector3d.func_237491_b_(q.side.func_176730_m());
    BeamGeometry.Hit h=new BeamGeometry.Scene(Collections.singletonList(mesh)).trace(p.func_178787_e(n.func_186678_a(.0001)),p.func_178788_d(n.func_186678_a(.0001)));
    require(h!=null&&h.point.func_72438_d(p)<1e-6,"Piston surface lost at texture seam "+part);rays++;
   }require(rays>0,"Empty piston "+part);
  }
 }
 private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
