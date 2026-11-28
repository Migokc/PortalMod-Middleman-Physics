package dev.sableprops.mixin;

import dev.sableprops.client.SculptureInput;
import net.minecraft.client.multiplayer.PlayerController;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=PlayerController.class,remap=false)
abstract class DecorationBreakCooldownMixin {
    @Inject(method="func_187103_a",at=@At("RETURN"))
    private void sableprops$protectRevealedDecoration(BlockPos pos,CallbackInfoReturnable<Boolean> info) {
        if(info.getReturnValueZ()) SculptureInput.realBlockBroken();
    }
}
