package dev.sableprops.mixin;
import dev.sableprops.client.DecorationBeamMask;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.client.renderer.LightShaftFrameShadow",remap=false)
abstract class LightShaftFrameShadowMixin implements DecorationBeamMask.Mask {
 @Shadow(remap=false) @Final private int countA,countB;
 @Shadow(remap=false) @Final private double width,depth;
 @Shadow(remap=false) @Final private float[] hitT;
 @Shadow(remap=false) @Final private boolean[] dark;
 @Shadow(remap=false) private void hit(int index,double t,int side,double[] normal){throw new AssertionError();}
 public int sableprops$columnsA(){return countA;}public int sableprops$columnsB(){return countB;}
 public double sableprops$edgeA(int a){return a*width/countA-width*.5;}public double sableprops$edgeB(int b){return b*depth/countB-depth*.5;}
 @Shadow(remap=false) private Vector3d hitNormal(int index){throw new AssertionError();}
 public float sableprops$depth(int i){return hitT[i];}
 public Vector3d sableprops$normal(int i){return Float.isNaN(hitT[i])?null:hitNormal(i);}
 public void sableprops$hit(int i,double t,Vector3d n){dark[i]=true;hit(i,t,Direction.func_210769_a(n.field_72450_a,n.field_72448_b,n.field_72449_c).func_176745_a(),new double[]{n.field_72450_a,n.field_72448_b,n.field_72449_c});}
 @Inject(method="of",at=@At("RETURN"),cancellable=true)
 private static void exactSurfaces(IBlockReader w,BlockPos p,LightShaftSettings s,LightShaftGeometry g,LightShaftGeometry.Reach r,CallbackInfoReturnable<Object> c){c.setReturnValue(DecorationBeamMask.apply(w,p,s,g,r,c.getReturnValue()));}
}
