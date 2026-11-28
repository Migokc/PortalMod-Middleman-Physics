package dev.sableprops.mixin;

import dev.sableprops.WorldPropPortals;
import net.mcreator.portalmodmod.worldportal.WorldPortalGeometry;
import net.minecraft.entity.Entity;
import net.portalmod.common.entities.TestElementEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.worldportal.WorldPortalTravel", remap = false)
abstract class HeldWorldPortalMixin {
    @Inject(method = "teleport", at = @At("HEAD"))
    private static void sableprops$rebaseHeldProp(Entity holder, WorldPortalGeometry from, WorldPortalGeometry to, CallbackInfo info) {
        for (Entity passenger : holder.func_184188_bt()) {
            if (passenger instanceof TestElementEntity) {
                WorldPropPortals.holderCrossed((TestElementEntity) passenger, from, to);
            }
        }
    }
}
