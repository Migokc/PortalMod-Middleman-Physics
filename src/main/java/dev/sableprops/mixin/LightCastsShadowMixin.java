package dev.sableprops.mixin;
import dev.sableprops.WorldObject;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets={"net.mcreator.portalmodmod.block.LightShaftTileEntity","net.mcreator.portalmodmod.block.LightConeTileEntity"},remap=false)
abstract class LightCastsShadowMixin {
 @Inject(method="castsShadow",at=@At("HEAD"),cancellable=true)
 private static void noDuplicateEntityBox(Entity e,CallbackInfoReturnable<Boolean> c){if(e instanceof WorldObject)c.setReturnValue(false);}
}
