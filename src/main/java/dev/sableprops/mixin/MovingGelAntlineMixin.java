package dev.sableprops.mixin;
import dev.sableprops.MovingGelSignals;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.portalmod.common.sorted.antline.AntlineBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(value=AntlineBlock.class,remap=false)
abstract class MovingGelAntlineMixin {
    @Redirect(method="getConnectionType",require=0,at=@At(value="INVOKE",target="Lnet/minecraft/world/World;func_180495_p(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"))
    private static BlockState sableprops$reactionConnection(World world,BlockPos pos) {
        return MovingGelSignals.antlineState(world,pos,world.func_180495_p(pos));
    }
    @Redirect(method={"recursiveSignalChain","sideUpdate"},require=0,at=@At(value="INVOKE",target="Lnet/minecraft/world/World;func_180495_p(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"))
    private BlockState sableprops$reactionSource(World world,BlockPos pos) {
        return MovingGelSignals.antlineState(world,pos,world.func_180495_p(pos));
    }
}
