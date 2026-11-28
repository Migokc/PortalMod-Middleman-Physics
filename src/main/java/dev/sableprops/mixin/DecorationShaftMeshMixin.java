package dev.sableprops.mixin;
import dev.sableprops.*;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.client.renderer.LightShaftRenderer$Mesh",remap=false)
abstract class DecorationShaftMeshMixin {
 @Shadow(remap=false) @Final private IBlockReader world;
 @Shadow(remap=false) @Final private BlockPos pos;
 @Shadow(remap=false) @Final private LightShaftGeometry shape;
 @Shadow(remap=false) @Final private LightShaftSettings settings;
 @Unique private BeamGeometry.Scene sableprops$scene;
 @Unique private boolean sableprops$surfacePass;
 // Fine-mask hits already choose the nearest surface. Clipping these again against
 // the first texel's depth would incorrectly reject a merged sloping face.
 @Inject(method="lightHits",at=@At("HEAD"))
 private void surfaceStart(double a,double b,double rim,float soft,java.util.List<double[]> spots,CallbackInfo c){sableprops$surfacePass=true;}
 @Inject(method="lightHits",at=@At("RETURN"))
 private void surfaceEnd(double a,double b,double rim,float soft,java.util.List<double[]> spots,CallbackInfo c){
  if(sableprops$scene==null)sableprops$scene=DecorationLights.scene(world,shape.region(pos,settings,64));
  dev.sableprops.client.DecorationShaftBoundary.add(this,world,pos,settings,shape,sableprops$scene,a,b,rim,soft,spots);
  sableprops$surfacePass=false;
 }
 @Shadow(remap=false) @Final private double[] piece;
 @Shadow(remap=false) private void poolQuad(double[] p,int a,int b,int c,int d,int colour,int axis,Vector3d normal){throw new AssertionError();}
 @Inject(method="onFace",at=@At("RETURN"))
 private void clippedDecoration(Vector3d normal,int colour,CallbackInfo c){
  if(!sableprops$surfacePass)return;
  if(sableprops$scene==null)sableprops$scene=DecorationLights.scene(world,shape.region(pos,settings,64));
  int axis=net.minecraft.util.Direction.func_210769_a(normal.field_72450_a,normal.field_72448_b,normal.field_72449_c).func_176740_k().ordinal();
  for(double[] polygon:sableprops$scene.clipSurface(piece,4,Vector3d.func_237491_b_(pos),normal)){
   int count=polygon.length/4;for(int k=1;k+1<count;k++)poolQuad(polygon,0,k,k+1,k+1,colour,axis,normal);
  }
 }
 @Inject(method="shadowAt",at=@At("RETURN"),cancellable=true)
 private void exactDepth(double a,double b,CallbackInfoReturnable<Double> c){
  if(sableprops$surfacePass)return;
  if(sableprops$scene==null)sableprops$scene=DecorationLights.scene(world,shape.region(pos,settings,64));
  if(sableprops$scene.empty())return;
  Vector3d from=Vector3d.func_237491_b_(pos).func_178787_e(shape.origin).func_178787_e(shape.across.func_186678_a(a)).func_178787_e(shape.along.func_186678_a(b));
  BeamGeometry.Hit h=sableprops$scene.trace(from,from.func_178787_e(shape.axis.func_186678_a(64)));
  if(h!=null)c.setReturnValue(Math.min(c.getReturnValue(),h.fraction*64+.002));
 }
}
