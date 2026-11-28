package dev.sableprops.mixin;
import dev.sableprops.DecorationLightInvalidation;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.block.LightShaftTileEntity",remap=false)
abstract class DecorationShaftInvalidationMixin implements DecorationLightInvalidation {
 @Shadow(remap=false) private LightShaftGeometry.Reach reach;
 public void sableprops$lightChanged(AxisAlignedBB b){LightShaftTileEntity t=(LightShaftTileEntity)(Object)this;if(t.geometry().region(t.func_174877_v(),t.getSettings(),64).func_72326_a(b)){reach=null;t.renderCache=null;t.dustCache=null;}}
}
