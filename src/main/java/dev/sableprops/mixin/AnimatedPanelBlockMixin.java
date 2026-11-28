package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.AnimatedPanelBlock", remap = false)
abstract class AnimatedPanelBlockMixin {
    @Inject(method = "func_220071_b", at = @At("RETURN"), cancellable = true)
    private void sableprops$useHousingDuringMotion(BlockState state, IBlockReader reader, BlockPos pos,
        ISelectionContext context, CallbackInfoReturnable<VoxelShape> info) {
        World world = reader instanceof World ? (World) reader : context.getEntity() == null ? null : context.getEntity().field_70170_p;
        if (world != null && !info.getReturnValue().func_197766_b()
            && PanelMotion.active(world, ((AnimatedPanelBlock) (Object) this).getPanelOrigin(state, pos))) {
            info.setReturnValue(VoxelShapes.func_197868_b());
        }
    }
}
