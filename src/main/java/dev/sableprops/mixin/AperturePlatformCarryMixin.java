package dev.sableprops.mixin;
import dev.sableprops.PhysicsProps;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets={"org.lex.apertureprops.piston.PistonPanelCollider","org.lex.apertureprops.heavyduty.HeavyDutyCollider"},remap=false)
abstract class AperturePlatformCarryMixin {
    @Inject(method="canCarry",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$nativeShellCarriesProp(Entity entity,CallbackInfoReturnable<Boolean> info) {
        if(PhysicsProps.active(entity)) info.setReturnValue(false);
    }
}
