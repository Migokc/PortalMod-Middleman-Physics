package dev.sableprops.client;
import dev.sableprops.*;
import java.lang.reflect.Constructor;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
/** Adds exact surface depths/normals to the native fine shadow atlas, without extra world cells. */
public final class DecorationBeamMask {
 private static Constructor<?> constructor;
 private DecorationBeamMask(){}
 public interface Mask {
  int sableprops$columnsA();int sableprops$columnsB();double sableprops$edgeA(int x);double sableprops$edgeB(int y);
  float sableprops$depth(int index);Vector3d sableprops$normal(int index);void sableprops$hit(int index,double depth,Vector3d normal);
 }
 public static Object apply(IBlockReader world,BlockPos pos,LightShaftSettings settings,LightShaftGeometry geometry,LightShaftGeometry.Reach reach,Object original){
  if(reach==null)return original;
  BeamGeometry.Scene scene=DecorationLights.scene(world,geometry.region(pos,settings,reach.max).func_186662_g(.001));
  if(scene.empty())return original;
  Object result=original;
  if(result==null)try{
   if(constructor==null){constructor=Class.forName("net.mcreator.portalmodmod.client.renderer.LightShaftFrameShadow").getDeclaredConstructor(int.class,int.class,double.class,double.class);constructor.setAccessible(true);}
   result=constructor.newInstance(reach.columnsA*8,reach.columnsB*8,settings.widthBlocks(),settings.depthBlocks());
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot create native beam shadow mask",e);}
  Mask mask=(Mask)result;final boolean[] hitAny={false};
  visit(scene,pos,settings,geometry,mask,pixel->{
   double limit=reach.pool(reach.columnA(pixel.u),reach.columnB(pixel.v));
   BeamGeometry.Hit exact=scene.trace(pixel.from,pixel.from.func_178787_e(geometry.axis.func_186678_a(limit)));
   double t=exact==null?pixel.depth:exact.fraction*limit;Vector3d normal=exact==null?pixel.face.normal:exact.normal;
   if(t<=0||t>limit+.001)return;float old=mask.sableprops$depth(pixel.index);
   if(!Float.isNaN(old)&&old<t-1e-5)return;
   mask.sableprops$hit(pixel.index,t,normal);hitAny[0]=true;
  });
  return original==null&&!hitAny[0]?null:result;
 }
 public static final class Pixel {
  public final BeamGeometry.Surface face;public final double[] polygon;public final int index;
  public final double u,v,depth;public final Vector3d from;
  Pixel(BeamGeometry.Surface f,double[] p,int i,double a,double b,double t,Vector3d ray){face=f;polygon=p;index=i;u=a;v=b;depth=t;from=ray;}
 }
 public interface Visitor {void visit(Pixel pixel);}
 public static void visit(BeamGeometry.Scene scene,BlockPos pos,LightShaftSettings settings,LightShaftGeometry geometry,Mask mask,Visitor visitor){
  Vector3d origin=Vector3d.func_237491_b_(pos).func_178787_e(geometry.origin);
  // Conservatively cover each projected face, then clip the drawn light to the
  // exact face. Pixel centres alone miss diagonal boundary fragments.
  int countA=mask.sableprops$columnsA(),countB=mask.sableprops$columnsB();
  double width=settings.widthBlocks(),depth=settings.depthBlocks();
  for(BeamGeometry.Surface face:scene.surfaces()){
   double into=geometry.axis.func_72430_b(face.normal);if(into>=-1e-7)continue;
   double[] polygon=new double[24],coords=new double[3];
   double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY,v0=u0,v1=u1;
   for(int c=0;c<4;c++){
    Vector3d point=face.corners[c],relative=point.func_178788_d(Vector3d.func_237491_b_(pos));
    geometry.coords(relative.field_72450_a,relative.field_72448_b,relative.field_72449_c,coords);
    polygon[c*6]=point.field_72450_a;polygon[c*6+1]=point.field_72448_b;polygon[c*6+2]=point.field_72449_c;
    for(int k=0;k<3;k++)polygon[c*6+3+k]=coords[k];
    u0=Math.min(u0,coords[0]);u1=Math.max(u1,coords[0]);v0=Math.min(v0,coords[1]);v1=Math.max(v1,coords[1]);
   }
   int firstA=Math.max(0,(int)Math.floor((u0+width*.5)*countA/width)),lastA=Math.min(countA-1,(int)Math.floor((u1+width*.5)*countA/width));
   int firstB=Math.max(0,(int)Math.floor((v0+depth*.5)*countB/depth)),lastB=Math.min(countB-1,(int)Math.floor((v1+depth*.5)*countB/depth));
   for(int a=firstA;a<=lastA;a++)for(int b=firstB;b<=lastB;b++){
    double lowU=mask.sableprops$edgeA(a),highU=mask.sableprops$edgeA(a+1),lowV=mask.sableprops$edgeB(b),highV=mask.sableprops$edgeB(b+1);
    double[] p=BeamGeometry.clipAxis(polygon,6,3,lowU,true);p=BeamGeometry.clipAxis(p,6,3,highU,false);
    p=BeamGeometry.clipAxis(p,6,4,lowV,true);p=BeamGeometry.clipAxis(p,6,4,highV,false);
    if(p.length<18)continue;double area=0;int n=p.length/6;
    for(int c=0;c<n;c++)area+=p[c*6+3]*p[((c+1)%n)*6+4]-p[((c+1)%n)*6+3]*p[c*6+4];
    if(Math.abs(area)<1e-12)continue;
    double u=(lowU+highU)*.5,v=(lowV+highV)*.5;
    Vector3d from=origin.func_178787_e(geometry.across.func_186678_a(u)).func_178787_e(geometry.along.func_186678_a(v));
    double t=face.corners[0].func_178788_d(from).func_72430_b(face.normal)/into;
    if(t<=0)continue;
    visitor.visit(new Pixel(face,p,a*countB+b,u,v,t,from));
   }
  }
 }
}
