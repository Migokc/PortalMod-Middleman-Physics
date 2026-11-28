package dev.sableprops.client;
import dev.sableprops.*;
import java.lang.reflect.*;
import net.mcreator.portalmodmod.block.LightConeGeometry;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
/** Supply true polygons to the native cone's existing clipping/shadow/material path. */
public final class DecorationConeFaces {
 private static Constructor<?> planeConstructor;
 private static Method lightFace;
 private static Field meshField,lateField;
 private DecorationConeFaces(){}
 public static void add(Object survey,World world,BlockPos pos,LightConeGeometry cone){
  BeamGeometry.Scene scene=DecorationLights.scene(world,cone.region(pos));if(scene.empty())return;
  try{
   if(planeConstructor==null){
    Class<?> plane=Class.forName("net.mcreator.portalmodmod.client.renderer.LightConeRenderer$Survey$Plane");
    planeConstructor=plane.getDeclaredConstructor(int.class,double.class,double.class,double.class,double[].class,int.class);planeConstructor.setAccessible(true);
    lightFace=survey.getClass().getDeclaredMethod("lightFace",plane,double.class,double.class,double.class,double.class,double[][].class);lightFace.setAccessible(true);
    meshField=survey.getClass().getDeclaredField("mesh");meshField.setAccessible(true);
    lateField=meshField.getType().getDeclaredField("lateNext");lateField.setAccessible(true);
   }
   Object mesh=meshField.get(survey);boolean previousLate=lateField.getBoolean(mesh);
   try {
   lateField.setBoolean(mesh,true); // Decorations are drawn after chunk terrain.
   Vector3d offset=Vector3d.func_237491_b_(pos);
   for(BeamGeometry.Surface face:scene.surfaces()){
    Vector3d first=face.corners[0].func_178788_d(offset),n=face.normal;
    if(cone.origin.func_178788_d(first).func_72430_b(n)<=0)continue;
    int axis=Direction.func_210769_a(n.field_72450_a,n.field_72448_b,n.field_72449_c).func_176740_k().ordinal(),u=(axis+1)%3,v=(axis+2)%3;
    double[] normal={n.field_72450_a,n.field_72448_b,n.field_72449_c};double[][] outline=new double[4][2];
    double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY,v0=u0,v1=u1;
    for(int c=0;c<4;c++){
     Vector3d p=face.corners[c].func_178788_d(offset);double[] point={p.field_72450_a,p.field_72448_b,p.field_72449_c};
     outline[c][0]=point[u];outline[c][1]=point[v];u0=Math.min(u0,point[u]);u1=Math.max(u1,point[u]);v0=Math.min(v0,point[v]);v1=Math.max(v1,point[v]);
    }
    double area=0;for(int c=0;c<4;c++)area+=outline[c][0]*outline[(c+1)%4][1]-outline[(c+1)%4][0]*outline[c][1];
    if(area<0){double[] swap=outline[1];outline[1]=outline[3];outline[3]=swap;}
    Object plane=planeConstructor.newInstance(axis,first.func_72430_b(n)/normal[axis],-normal[u]/normal[axis],-normal[v]/normal[axis],normal,6);
    lightFace.invoke(survey,plane,u0,u1,v0,v1,outline);
   }
   }finally{lateField.setBoolean(mesh,previousLate);}
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot submit decoration faces to native cone renderer",e);}
 }
}
