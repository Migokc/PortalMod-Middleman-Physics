package dev.sableprops.mixin;

import dev.sableprops.PropSimulation;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.portalmod.common.sorted.button.SuperButtonBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SuperButtonBlock.class, remap = false)
abstract class SuperButtonMixin {
    @Inject(method = "isBeingPressed", at = @At("RETURN"), cancellable = true)
    private void sableprops$detectBody(World world, BlockPos position, CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ()) {
            BlockState state = world.func_180495_p(position);
            if (state.func_177230_c() instanceof SuperButtonBlock) {
                SuperButtonBlock button = (SuperButtonBlock) state.func_177230_c();
                if (PropSimulation.pressesButton(world, button.getTrigger(state, position))) {
                    info.setReturnValue(true);
                }
            }
        }
    }
}
