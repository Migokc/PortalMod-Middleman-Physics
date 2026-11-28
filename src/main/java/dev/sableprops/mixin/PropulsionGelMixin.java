package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.portalmod.common.sorted.gel.PropulsionGelBlock;
import net.portalmod.core.init.BlockInit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = PropulsionGelBlock.class, remap = false)
abstract class PropulsionGelMixin {
    @Redirect(method = "onPreTick", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/block/BlockState;func_177230_c()Lnet/minecraft/block/Block;"))
    private static Block sableprops$includePanelCoating(BlockState state, LivingEntity entity) {
        Block block = state.func_177230_c();
        return block instanceof PropulsionGelBlock || !PanelMotion.onPropulsion(entity) ? block : BlockInit.PROPULSION_GEL.get();
    }

    @Redirect(method = "onPreTick", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/gel/PropulsionGelBlock;actuallyOnSpeedGel(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/entity/Entity;)Z"))
    private static boolean sableprops$confirmPanelContact(BlockPos pos, BlockState state, Entity entity) {
        return state.func_177230_c() instanceof PropulsionGelBlock && PropulsionGelBlock.actuallyOnSpeedGel(pos, state, entity)
            || PanelMotion.onPropulsion((LivingEntity) entity);
    }
}
