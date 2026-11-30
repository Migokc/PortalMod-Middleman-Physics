package dev.sableprops.mixin;
import dev.sableprops.MovingGelSignals;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="net.moregels.common.gelentity.GelHooks",remap=false)
abstract class MoreGelsReactionAntlineMixin {
    @Inject(method="antlineState",at=@At("RETURN"),cancellable=true,require=0)
    private static void sableprops$transformedReactionSource(IBlockReader world,BlockPos pos,CallbackInfoReturnable<BlockState> info) {
        if(world instanceof World) info.setReturnValue(MovingGelSignals.antlineState((World)world,pos,info.getReturnValue()));
    }
}
