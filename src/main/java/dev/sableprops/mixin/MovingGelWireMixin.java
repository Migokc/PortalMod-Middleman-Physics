package dev.sableprops.mixin;
import dev.sableprops.MovingGelSignals;
import net.minecraft.world.IBlockReader;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.block.RedstoneWireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=RedstoneWireBlock.class,remap=false)
abstract class MovingGelWireMixin {
    @Inject(method="canConnectTo(Lnet/minecraft/block/BlockState;Lnet/minecraft/world/IBlockReader;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/Direction;)Z",at=@At("HEAD"),cancellable=true)
    private static void sableprops$reactionWire(BlockState state,IBlockReader world,BlockPos pos,Direction side,CallbackInfoReturnable<Boolean> info) {
        if(MovingGelSignals.present(world,pos)) info.setReturnValue(true);
    }
}
