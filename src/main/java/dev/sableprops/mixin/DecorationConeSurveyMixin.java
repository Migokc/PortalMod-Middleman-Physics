package dev.sableprops.mixin;
import dev.sableprops.DecorationLights;
import dev.sableprops.client.DecorationConeFaces;
import net.mcreator.portalmodmod.block.LightConeGeometry;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.client.renderer.LightConeRenderer$Survey",remap=false)
abstract class DecorationConeSurveyMixin {
 @Shadow(remap=false) @Final private World world;
 @Shadow(remap=false) @Final private BlockPos pos;
 @Shadow(remap=false) @Final private LightConeGeometry cone;
 @Unique private boolean sableprops$facesAdded;
 @Inject(method="step",at=@At("RETURN"))
 private void surfaces(long until,CallbackInfoReturnable<Boolean> c){
  if(c.getReturnValue()&&!sableprops$facesAdded){sableprops$facesAdded=true;DecorationConeFaces.add(this,world,pos,cone);}
 }
 @Inject(method="trace",at=@At("RETURN"),cancellable=true)
 private void exactFan(Vector3d to,CallbackInfoReturnable<BlockRayTraceResult> c){
  Vector3d offset=Vector3d.func_237491_b_(pos);
  c.setReturnValue(DecorationLights.merge(world,offset.func_178787_e(cone.start(to)),offset.func_178787_e(to),c.getReturnValue()));
 }
}
