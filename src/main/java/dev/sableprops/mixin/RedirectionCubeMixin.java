package dev.sableprops.mixin;

import dev.sableprops.PropAccess;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import org.lex.apertureprops.entity.RedirectionCubeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.entity.RedirectionCubeEntity", remap = false)
abstract class RedirectionCubeMixin {
    @Inject(method = "getRedirectDirection", at = @At("HEAD"), cancellable = true)
    private void sableprops$rotateLaser(CallbackInfoReturnable<Vector3d> info) {
        Object self = this;
        if (self instanceof PropAccess && ((PropAccess) self).sableprops$active()) {
            Vector3f direction = new Vector3f(0, 0, -1);
            direction.func_214905_a(((PropAccess) self).sableprops$rotation());
            info.setReturnValue(new Vector3d(direction.func_195899_a(), direction.func_195900_b(), direction.func_195902_c()));
        }
    }
}
