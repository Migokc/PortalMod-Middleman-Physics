package dev.sableprops.client;
import dev.sableprops.*;
import java.lang.reflect.*;
import java.util.List;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
/** Complete partial pixels at shared face edges without enlarging the shadow texture. */
public final class DecorationShaftBoundary {
 private static Field frames;
 private static Method level,quad;
 private DecorationShaftBoundary(){}
 public static void add(Object mesh,IBlockReader world,BlockPos pos,LightShaftSettings settings,LightShaftGeometry geometry,BeamGeometry.Scene scene,double halfA,double halfB,double rim,float soft,List<double[]> spots){
  if(scene==null||scene.empty())return;
  try{
   if(frames==null){Class<?> type=mesh.getClass();frames=type.getDeclaredField("frames");frames.setAccessible(true);
    level=type.getDeclaredMethod("poolLevel",double.class,double.class,double.class,double.class,double.class,float.class,List.class);level.setAccessible(true);
    quad=type.getDeclaredMethod("poolQuad",double[].class,int.class,int.class,int.class,int.class,int.class,int.class,Vector3d.class);quad.setAccessible(true);}
   DecorationBeamMask.Mask mask=(DecorationBeamMask.Mask)frames.get(mesh);if(mask==null)return;
   Vector3d offset=Vector3d.func_237491_b_(pos);
   DecorationBeamMask.visit(scene,pos,settings,geometry,mask,p->{
    Vector3d normal=mask.sableprops$normal(p.index);
    if(normal!=null&&normal.func_72430_b(p.face.normal)>.99999&&Math.abs(mask.sableprops$depth(p.index)-p.depth)<.0001)return;
    int count=p.polygon.length/6;Vector3d center=Vector3d.field_186680_a;double distance=0;
    for(int i=0;i<count;i++){center=center.func_72441_c(p.polygon[i*6]/count,p.polygon[i*6+1]/count,p.polygon[i*6+2]/count);distance+=p.polygon[i*6+5]/count;}
    if(distance>(settings.reachFloor?64:settings.length)+.001)return;
    Vector3d from=center.func_178788_d(geometry.axis.func_186678_a(distance)),to=center.func_178787_e(p.face.normal.func_186678_a(.002));
    if(LightConeGeometry.firstStop(world,pos,from.func_178788_d(offset),to.func_178788_d(offset))!=null)return;
    try{
     double[] polygon=new double[count*4];
     for(int i=0;i<count;i++){for(int k=0;k<3;k++)polygon[i*4+k]=p.polygon[i*6+k]-(k==0?offset.field_72450_a:k==1?offset.field_72448_b:offset.field_72449_c);
      polygon[i*4+3]=((Number)level.invoke(null,p.polygon[i*6+3],p.polygon[i*6+4],halfA,halfB,rim,soft,spots)).doubleValue();}
     int axis=Direction.func_210769_a(p.face.normal.field_72450_a,p.face.normal.field_72448_b,p.face.normal.field_72449_c).func_176740_k().ordinal();
     for(int i=1;i+1<count;i++)quad.invoke(mesh,polygon,0,i,i+1,i+1,settings.colour,axis,p.face.normal);
    }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
   });
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot complete native shaft face boundaries",e);}
 }
}
