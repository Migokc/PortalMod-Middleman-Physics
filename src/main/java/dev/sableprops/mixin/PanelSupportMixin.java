package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import net.mcreator.portalmodmod.block.PanelPlateSupportBlock;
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
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelPlateSupportBlock", remap = false)
abstract class PanelSupportMixin {
    @Inject(method = "func_220071_b", at = @At("HEAD"), cancellable = true)
    private void sableprops$removeSettledPlateDuringMotion(BlockState state, IBlockReader reader, BlockPos pos,
        ISelectionContext context, CallbackInfoReturnable<VoxelShape> info) {
        World world = reader instanceof World ? (World) reader : context.getEntity() == null ? null : context.getEntity().field_70170_p;
        BlockPos home = pos.func_177982_a(
            state.func_177229_b(PanelPlateSupportBlock.PANEL_X) - PanelPlateSupportBlock.MAX_OFFSET,
            state.func_177229_b(PanelPlateSupportBlock.PANEL_Y) - PanelPlateSupportBlock.MAX_OFFSET,
            state.func_177229_b(PanelPlateSupportBlock.PANEL_Z) - PanelPlateSupportBlock.MAX_OFFSET);
        if (world != null && PanelMotion.active(world, home)) {
            info.setReturnValue(VoxelShapes.func_197880_a());
        }
    }
}
