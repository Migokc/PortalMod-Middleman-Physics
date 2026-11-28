package dev.sableprops.mixin;

import dev.sableprops.PanelGelPortals;
import dev.sableprops.LinkedPanelPortals;
import dev.sableprops.Sculpture;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.World;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalPlacer;
import net.portalmod.core.math.Vec3;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PortalPlacer.class, remap = false, priority = 1100)
abstract class CoatedPortalPlacerMixin {
    @Inject(method = "placePortal(Lnet/minecraft/world/World;Lnet/portalmod/common/sorted/portal/PortalEnd;Ljava/lang/String;Ljava/util/UUID;Lnet/portalmod/core/math/Vec3;Lnet/minecraft/util/Direction;Lnet/minecraft/util/Direction;ZZ[Lnet/minecraft/util/Direction;Lnet/minecraft/entity/player/ServerPlayerEntity;)Lnet/portalmod/common/sorted/portal/PortalEntity;",
        at = @At("HEAD"), cancellable = true)
    private static void sableprops$placeOnLinkedFace(World world, PortalEnd end, String hue, UUID gun, Vec3 hit,
        Direction face, Direction up, boolean override, boolean overwrite, Direction[] look, ServerPlayerEntity player,
        CallbackInfoReturnable<PortalEntity> info) {
        if (ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world)) {
            LinkedPanelPortals.Face surface = LinkedPanelPortals.target(world, hit.to3d(), face);
            if (surface != null) {
                info.setReturnValue(LinkedPanelPortals.place(world, surface, hit.to3d(), up, end, hue, gun));
            }
        }
    }
    @Redirect(method = "lambda$placePortal$1", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalEntity;func_213303_ch()Lnet/minecraft/util/math/vector/Vector3d;"))
    private static Vector3d sableprops$fitAgainstCoatedPortals(PortalEntity portal) {
        double offset = portal.getPersistentData().func_74769_h("SablePropsPanelGelOffset");
        return portal.func_213303_ch().func_178788_d(new Vector3d(portal.getNormal()).func_186678_a(offset));
    }

    @Redirect(method = "placePortal(Lnet/minecraft/world/World;Lnet/portalmod/common/sorted/portal/PortalEnd;Ljava/lang/String;Ljava/util/UUID;Lnet/portalmod/core/math/Vec3;Lnet/minecraft/util/Direction;Lnet/minecraft/util/Direction;ZZ[Lnet/minecraft/util/Direction;Lnet/minecraft/entity/player/ServerPlayerEntity;)Lnet/portalmod/common/sorted/portal/PortalEntity;",
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/portal/PortalPlacer;portalCollides(Lnet/minecraft/util/Direction;Lnet/minecraft/util/math/AxisAlignedBB;Lnet/minecraft/util/math/shapes/VoxelShape;)Z"))
    private static boolean sableprops$checkApertureOverlap(Direction face, AxisAlignedBB bounds, VoxelShape blocks, World world,
        PortalEnd end, String hue, UUID gun, Vec3 hit, Direction shotFace, Direction up, boolean override, boolean overwrite,
        Direction[] look, ServerPlayerEntity player) {
        if (PortalPlacer.portalCollides(face, bounds, blocks)) {
            return true;
        }
        Vector3d normal = Vector3d.func_237491_b_(face.func_176730_m());
        Vector3d vertical = Vector3d.func_237491_b_(up.func_176730_m());
        Vector3d center = bounds.func_189972_c().func_178788_d(normal.func_186678_a(.03125 - .001));
        if (override || !(ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world))) {
            return false;
        }
        double offset = ModList.get().isLoaded("portalmod_mod") ? PanelGelPortals.offset(world, center, normal, vertical) : 0;
        return !Double.isFinite(offset)
            || PanelGelPortals.occupied(world, center.func_178787_e(normal.func_186678_a(offset)), normal, vertical, gun, end);
    }

    @Redirect(method = "placePortal(Lnet/minecraft/world/World;Lnet/portalmod/common/sorted/portal/PortalEnd;Ljava/lang/String;Ljava/util/UUID;Lnet/portalmod/core/math/Vec3;Lnet/minecraft/util/Direction;Lnet/minecraft/util/Direction;ZZ[Lnet/minecraft/util/Direction;Lnet/minecraft/entity/player/ServerPlayerEntity;)Lnet/portalmod/common/sorted/portal/PortalEntity;",
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/portal/PortalEntity;func_70107_b(DDD)V"))
    private static void sableprops$placeOnCoating(PortalEntity portal, double x, double y, double z, World world, PortalEnd end,
        String hue, UUID gun, Vec3 hit, Direction face, Direction up, boolean override, boolean overwrite, Direction[] look,
        ServerPlayerEntity player) {
        Vector3d center = new Vector3d(x, y, z);
        Vector3d normal = Vector3d.func_237491_b_(face.func_176730_m());
        Vector3d vertical = Vector3d.func_237491_b_(up.func_176730_m());
        double offset = ModList.get().isLoaded("portalmod_mod") ? PanelGelPortals.offset(world, center, normal, vertical) : 0;
        if (Double.isFinite(offset) && offset != 0) {
            portal.getPersistentData().func_74780_a("SablePropsPanelGelOffset", offset);
            center = center.func_178787_e(normal.func_186678_a(offset));
        }
        if (ModList.get().isLoaded("portalmod_mod") && PanelGelPortals.onCoating(world, center, normal, vertical)) {
            portal.getPersistentData().func_74757_a("SablePropsGelMount", true);
        }
        portal.func_70107_b(center.field_72450_a, center.field_72448_b, center.field_72449_c);
    }
}
