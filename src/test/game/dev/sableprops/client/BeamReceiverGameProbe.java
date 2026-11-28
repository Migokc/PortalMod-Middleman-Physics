package dev.sableprops.client;
import java.lang.reflect.Proxy;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import dev.sableprops.Sculpture;
import dev.sableprops.HydraulicPiston;
public final class BeamReceiverGameProbe {
 public static final class Stats {public final long hash,vertices,nanos;Stats(long h,long v,long n){hash=h;vertices=v;nanos=n;}}
 public static long capture(net.minecraft.tileentity.TileEntity tile){return measure(tile,1).hash;}
 public static Stats measure(net.minecraft.tileentity.TileEntity tile,int repeats){
  final long[] values={17,0};
  IVertexBuilder out=(IVertexBuilder)Proxy.newProxyInstance(IVertexBuilder.class.getClassLoader(),new Class<?>[]{IVertexBuilder.class},(p,m,a)->{
   if(m.getName().equals("func_181675_d")){values[0]=31*values[0]+1;values[1]++;}
   if(m.getName().equals("func_227886_a_")||m.getName().equals("func_225586_a_")||m.getName().equals("func_227885_a_"))for(Object v:a)values[0]=31*values[0]+v.hashCode();
   return m.getReturnType()==Void.TYPE?null:p;
  });
  IRenderTypeBuffer buffers=t->out;long start=System.nanoTime();
  for(int i=0;i<repeats;i++){
   if(tile instanceof Sculpture.Tile){Sculpture.Tile s=(Sculpture.Tile)tile;SculptureRenderer.render(s,s.transform(),new MatrixStack(),buffers,0,655360);}
   else{HydraulicPiston.Tile p=(HydraulicPiston.Tile)tile;HydraulicPistonRenderer.render(p,p.pose(1),new MatrixStack(),buffers,655360);}
  }
  return new Stats(values[0],values[1],System.nanoTime()-start);
 }
}
