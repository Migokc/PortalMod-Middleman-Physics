package dev.sableprops.mixin;

import dev.sableprops.Sculpture;
import dev.sableprops.SculptureCollision;
import java.util.function.BiPredicate;
import net.minecraft.block.BlockState;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientPlayerEntity.class, remap = false)
abstract class SculpturePushOutMixin {
    @Redirect(method = "func_205027_h", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_242405_a(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/function/BiPredicate;)Z"))
    private boolean sableprops$ordinaryBlockEscape(World world, Entity entity, AxisAlignedBB column,
        BiPredicate<BlockState, BlockPos> filter) {
        if (!Sculpture.present(world)) {
            return world.func_242405_a(entity, column, filter);
        }
        // Vanilla probes a whole block column, including uphill space outside
        // the player's footprint. Precise Sculpture movement owns that contact;
        // this separate escape check must still handle ordinary blocks/panels.
        return SculptureCollision.withoutSculptureShapes(() -> world.func_242405_a(entity, column, filter));
    }
}
