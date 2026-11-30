package dev.sableprops.mixin;

import dev.sableprops.MovingGelSignals;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=World.class,remap=false)
abstract class MovingGelPowerMixin {
    @Inject(method="func_175651_c",at=@At("RETURN"),cancellable=true)
    private void sableprops$movingReactionPower(BlockPos pos,Direction side,CallbackInfoReturnable<Integer> info) {
        int power=MovingGelSignals.power((World)(Object)this,pos);
        if(power>info.getReturnValue()) info.setReturnValue(power);
    }
}
