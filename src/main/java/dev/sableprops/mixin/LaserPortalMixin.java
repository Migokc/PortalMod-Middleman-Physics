package dev.sableprops.mixin;

import java.util.Collections;
import dev.sableprops.PropPortals;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import org.lex.apertureprops.util.LaserPortalHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.util.LaserPortalHelper", remap = false)
abstract class LaserPortalMixin {
    @Inject(method = "findTraversal", at = @At("HEAD"), cancellable = true)
    private static void sableprops$traceAperture(World world, Vector3d start, Vector3d end, Vector3d direction,
        PortalEntity skip, CallbackInfoReturnable<LaserPortalHelper.PortalTraversal> info) {
        PropPortals.BeamEntry hit = PropPortals.beamEntry(world, start, end, skip);
        info.setReturnValue(hit == null ? null : new LaserPortalHelper.PortalTraversal(Collections.singletonList(hit.portal), hit.point));
    }

    @Inject(method = "computePortalExit", at = @At("HEAD"), cancellable = true)
    private static void sableprops$transformBeam(PortalEntity entry, Vector3d point, Vector3d direction,
        CallbackInfoReturnable<LaserPortalHelper.PortalExit> info) {
        PortalEntity exit = entry.getOtherPortal().orElse(null);
        if (exit != null) {
            Vector3d out = entry.teleportVector(new Vec3(direction)).to3d().func_72432_b();
            info.setReturnValue(new LaserPortalHelper.PortalExit(PropPortals.beamExit(entry, exit, point), out));
        }
    }
}
