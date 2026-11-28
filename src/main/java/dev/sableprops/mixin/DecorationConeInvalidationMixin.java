package dev.sableprops.mixin;
import dev.sableprops.DecorationLightInvalidation;
import net.mcreator.portalmodmod.block.*;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="net.mcreator.portalmodmod.block.LightConeTileEntity",remap=false)
abstract class DecorationConeInvalidationMixin implements DecorationLightInvalidation {
 @Shadow(remap=false) private long seen;
 @Shadow(remap=false) private int survey;
 @Shadow(remap=false) private LightConeGeometry geometry;
 @Shadow(remap=false) private AxisAlignedBB region;
 public void sableprops$lightChanged(AxisAlignedBB b){LightConeTileEntity t=(LightConeTileEntity)(Object)this;if(t.region().func_72326_a(b)){seen=-1;survey++;geometry=null;region=null;t.renderCache=null;t.renderBuilding=null;}}
}
