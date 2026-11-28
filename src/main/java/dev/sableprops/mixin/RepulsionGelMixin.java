package dev.sableprops.mixin;

import dev.sableprops.GelHelper;
import dev.sableprops.GelSettings;
import dev.sableprops.PhysicsProps;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.gel.IGelAffected;
import net.portalmod.common.sorted.gel.RepulsionGelBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RepulsionGelBlock.class, remap = false)
abstract class RepulsionGelMixin {
    @Inject(method = "calculateBounce", at = @At("HEAD"), cancellable = true)
    private static void sableprops$useBodyContacts(World world, BlockState state, BlockPos pos, Entity entity, CallbackInfo info) {
        if (PhysicsProps.active(entity)) {
            info.cancel();
        }
    }

    @Redirect(method = "calculateBounce", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/gel/RepulsionGelBlock;verticalBounce(Lnet/minecraft/entity/Entity;F)V"))
    private static void sableprops$tuneVerticalBounce(Entity entity, float speed, World world, BlockState state,
        BlockPos pos, Entity rider) {
        GelSettings settings = GelHelper.at(world, pos);
        IGelAffected affected = (IGelAffected) entity;
        boolean landing = entity.func_233570_aj_() && affected.getLastNeutralHeight() - entity.func_226278_cu_() > .25;
        RepulsionGelBlock.verticalBounce(entity, (float) (speed * (landing ? settings.reboundMultiplier() : settings.jumpMultiplier())));
    }

    @Redirect(method = "horizontalBounce", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private static void sableprops$tuneWallBounce(Entity entity, Vector3d launch, BlockPos pos, Entity rider, Direction face) {
        double multiplier = GelHelper.at(entity.field_70170_p, pos).reboundMultiplier();
        entity.func_213317_d(face.func_176740_k() == Direction.Axis.X
            ? launch.func_216372_d(multiplier, 1, 1) : launch.func_216372_d(1, 1, multiplier));
    }
}
