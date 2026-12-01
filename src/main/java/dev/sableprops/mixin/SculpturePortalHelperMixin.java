package dev.sableprops.mixin;

import dev.sableprops.SculpturePortalHelpers;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.portalmod.core.math.Vec3;
import org.lex.apertureprops.entity.PortalPlacementHelperEntity;
import org.lex.apertureprops.slant.SlopePortals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.entity.PortalPlacementHelperEntity", remap = false)
abstract class SculpturePortalHelperMixin implements SculpturePortalHelpers.Mount {
    @Unique private static final String SABLEPROPS_MOUNT = "SablePropsSculptureMount";
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_HELPER_MOUNT = EntityDataManager.func_187226_a(
        PortalPlacementHelperEntity.class, DataSerializers.field_192734_n);

    @Unique private PortalPlacementHelperEntity sableprops$self() {
        return (PortalPlacementHelperEntity) (Object) this;
    }

    @Inject(method = "func_70088_a", at = @At("RETURN"))
    private void sableprops$defineMount(CallbackInfo info) {
        sableprops$self().func_184212_Q().func_187214_a(SABLEPROPS_HELPER_MOUNT, new CompoundNBT());
    }

    @Override
    public CompoundNBT sableprops$helperMount() {
        return sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_HELPER_MOUNT);
    }

    @Override
    public void sableprops$helperMount(CompoundNBT mount) {
        sableprops$self().func_184212_Q().func_187227_b(SABLEPROPS_HELPER_MOUNT, mount);
    }

    @Inject(method = "getMountSlopeSurface", at = @At("HEAD"), cancellable = true)
    private void sableprops$sculptureSurface(CallbackInfoReturnable<SlopePortals.Surface> info) {
        PortalPlacementHelperEntity helper = sableprops$self();
        CompoundNBT mount = sableprops$helperMount();
        if (mount.func_74764_b("Side")) {
            info.setReturnValue(SculpturePortalHelpers.surface(helper.field_70170_p, helper.getAnchor(), mount));
        }
    }

    @Inject(method = "hasMount", at = @At("HEAD"), cancellable = true)
    private void sableprops$validateSculptureMount(CallbackInfoReturnable<Boolean> info) {
        PortalPlacementHelperEntity helper = sableprops$self();
        CompoundNBT mount = sableprops$helperMount();
        if (mount.func_74764_b("Side")) {
            info.setReturnValue(SculpturePortalHelpers.surface(helper.field_70170_p, helper.getAnchor(), mount) != null);
        }
    }

    @Inject(method = "func_70071_h_", at = @At("HEAD"))
    private void sableprops$followSculpture(CallbackInfo info) {
        PortalPlacementHelperEntity helper = sableprops$self();
        if (!sableprops$helperMount().func_74764_b("Side")) {
            return;
        }
        SlopePortals.Surface surface = helper.getMountSlopeSurface();
        if (surface != null) {
            Vec3 position = surface.center.clone().add(surface.normal.clone().mul(.01));
            helper.func_70107_b(position.x, position.y, position.z);
        }
    }

    @Inject(method = "func_213281_b", at = @At("RETURN"))
    private void sableprops$saveMount(CompoundNBT tag, CallbackInfo info) {
        if (sableprops$helperMount().func_74764_b("Side")) {
            tag.func_218657_a(SABLEPROPS_MOUNT, sableprops$helperMount());
        }
    }

    @Inject(method = "func_70037_a", at = @At("RETURN"))
    private void sableprops$loadMount(CompoundNBT tag, CallbackInfo info) {
        sableprops$helperMount(tag.func_74775_l(SABLEPROPS_MOUNT));
    }
}
