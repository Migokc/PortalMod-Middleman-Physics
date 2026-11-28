package dev.sableprops.gametest.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only failure after Glacier entered its pose scope. */
@Mixin(value=Entity.class,remap=false)
abstract class OrbitPoseThrowMixin {
    @Inject(method="func_213298_c",at=@At(value="INVOKE",target="Lnet/minecraft/entity/Entity;func_213321_d(Lnet/minecraft/entity/Pose;)Lnet/minecraft/util/math/AxisAlignedBB;"))
    private void failPoseQuery(Pose pose,CallbackInfoReturnable<Boolean> info) {
        if(((net.minecraftforge.common.extensions.IForgeEntity)(Object)this).getPersistentData().func_74767_n("SableScopeThrow"))
            throw new IllegalStateException("OrbitPoseTestException");
    }
}
