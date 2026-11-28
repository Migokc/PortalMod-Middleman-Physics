package dev.sableprops.mixin;
import dev.sableprops.DecorationLights;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.block.LightConeGeometry",remap=false)
abstract class LightConeGeometryMixin {
 @Inject(method="firstStop",at=@At("RETURN"),cancellable=true)
 private static void exactStop(IBlockReader w,BlockPos p,Vector3d from,Vector3d to,CallbackInfoReturnable<BlockRayTraceResult> c){Vector3d offset=Vector3d.func_237491_b_(p);c.setReturnValue(DecorationLights.merge(w,from.func_178787_e(offset),to.func_178787_e(offset),c.getReturnValue()));}
}
