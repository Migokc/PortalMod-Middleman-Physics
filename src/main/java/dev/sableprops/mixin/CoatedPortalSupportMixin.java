package dev.sableprops.mixin;

import dev.sableprops.PanelGelPortals;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PortalEntity.class, remap = false, priority = 800)
abstract class CoatedPortalSupportMixin {
    @ModifyArg(method = "survives", index = 2, at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalPlacer;getCollision(Lnet/minecraft/world/World;Lnet/minecraft/util/Direction;Lnet/portalmod/core/math/Vec3;Lnet/portalmod/core/math/Mat4;Z)Lnet/minecraft/util/math/shapes/VoxelShape;"))
    private Vec3 sableprops$checkOriginalSupport(Vec3 position) {
        PortalEntity portal = (PortalEntity) (Object) this;
        double offset = portal.getPersistentData().func_74769_h("SablePropsPanelGelOffset");
        return offset == 0 ? position : position.sub(new Vec3(portal.getNormal()).mul(offset));
    }

    @ModifyArg(method = "survives", index = 1, at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalPlacer;portalCollides(Lnet/minecraft/util/Direction;Lnet/minecraft/util/math/AxisAlignedBB;Lnet/minecraft/util/math/shapes/VoxelShape;)Z"))
    private AxisAlignedBB sableprops$checkOriginalBounds(AxisAlignedBB bounds) {
        PortalEntity portal = (PortalEntity) (Object) this;
        double offset = portal.getPersistentData().func_74769_h("SablePropsPanelGelOffset");
        return offset == 0 ? bounds : bounds.func_191194_a(new Vector3d(portal.getNormal()).func_186678_a(-offset));
    }

    @Inject(method = "getBlocksBehind", at = @At("RETURN"), cancellable = true)
    private void sableprops$includeCoatedSupports(CallbackInfoReturnable<List<BlockPos>> info) {
        if (ModList.get().isLoaded("portalmod_mod")) {
            PortalEntity portal = (PortalEntity) (Object) this;
            Set<BlockPos> supports = new LinkedHashSet<>(info.getReturnValue());
            PanelGelPortals.addOwners(portal.field_70170_p, portal, supports);
            info.setReturnValue(new ArrayList<>(supports));
        }
    }
}
