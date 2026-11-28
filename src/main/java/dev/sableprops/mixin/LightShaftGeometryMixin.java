package dev.sableprops.mixin;
import dev.sableprops.Sculpture;
import dev.sableprops.HydraulicPiston;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.block.LightShaftGeometry",remap=false)
abstract class LightShaftGeometryMixin {
 @Inject(method="letsLightThrough",at=@At("HEAD"),cancellable=true)
 private static void decorationAnchors(BlockState s,CallbackInfoReturnable<Boolean> c){if(s.func_177230_c() instanceof Sculpture||s.func_177230_c() instanceof HydraulicPiston)c.setReturnValue(true);}
 @Inject(method="stopShape",at=@At("HEAD"),cancellable=true)
 private static void noAnchorBox(BlockState s,IBlockReader w,BlockPos p,CallbackInfoReturnable<VoxelShape> c){if(s.func_177230_c() instanceof Sculpture||s.func_177230_c() instanceof HydraulicPiston)c.setReturnValue(VoxelShapes.func_197880_a());}
}
