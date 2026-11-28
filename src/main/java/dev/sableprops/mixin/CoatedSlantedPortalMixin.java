package dev.sableprops.mixin;

import dev.sableprops.PanelGelPortals;
import net.mcreator.portalmodmod.block.SlantedPlate;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.compat.SlantedPortals", remap = false)
abstract class CoatedSlantedPortalMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private static void sableprops$checkApertureOverlap(World world, PortalEnd end, String hue, UUID gun, SlantedPlate plate,
        Vector3d spot, CallbackInfoReturnable<PortalEntity> info) {
        Vector3d aligned = PanelGelPortals.Panels.slantedPosition(world, plate, spot);
        if (aligned == null || PanelGelPortals.occupied(world, aligned, plate.getNormal(), plate.getUp(), gun, end)) {
            info.setReturnValue(null);
        }
    }

    @ModifyVariable(method = "place", at = @At("HEAD"), argsOnly = true)
    private static Vector3d sableprops$placeOnCoating(Vector3d spot, World world, PortalEnd end, String hue, UUID gun, SlantedPlate plate) {
        return PanelGelPortals.Panels.slantedPosition(world, plate, spot);
    }

    @Inject(method = "place", at = @At("RETURN"))
    private static void sableprops$rememberCoatingOffset(World world, PortalEnd end, String hue, UUID gun, SlantedPlate plate,
        Vector3d spot, CallbackInfoReturnable<PortalEntity> info) {
        PortalEntity portal = info.getReturnValue();
        if (portal != null && PanelGelPortals.onCoating(world, portal.func_213303_ch(), plate.getNormal(), plate.getUp())) {
            portal.getPersistentData().func_74757_a("SablePropsGelMount", true);
            double offset = portal.func_213303_ch().func_178788_d(plate.getCenter()).func_72430_b(plate.getNormal()) - .0635;
            if (Math.abs(offset) > .001) {
                portal.getPersistentData().func_74780_a("SablePropsPanelGelOffset", offset);
            }
        }
    }
}
