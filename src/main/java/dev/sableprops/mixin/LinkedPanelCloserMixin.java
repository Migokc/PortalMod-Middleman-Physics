package dev.sableprops.mixin;

import dev.sableprops.LinkedPanelPortals;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelPortalCloser", remap = false)
abstract class LinkedPanelCloserMixin {
    @Redirect(method = {
        "closePortalsOn(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V",
        "closePortalsOnHousing(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)V"
    },
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/portal/PortalManager;scheduleRemoval(Lnet/portalmod/common/sorted/portal/PortalEntity;)V"))
    private static void sableprops$letLinkedPortalsCheckTheirOwnBacking(PortalManager manager, PortalEntity portal) {
        if (LinkedPanelPortals.owners(portal).isEmpty() && !LinkedPanelPortals.hasMount(portal)) {
            manager.scheduleRemoval(portal);
        }
    }
}
