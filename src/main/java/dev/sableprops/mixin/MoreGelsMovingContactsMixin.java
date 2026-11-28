package dev.sableprops.mixin;

import dev.sableprops.MovingCoatings;
import dev.sableprops.PropGravity;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"net.moregels.common.GelContact", "net.moregels.common.GelNearby",
    "net.moregels.common.gelentity.GelLook"}, remap = false)
abstract class MoreGelsMovingContactsMixin {
    @Inject(method = "find(Lnet/minecraft/entity/LivingEntity;DLjava/util/function/Predicate;)Ljava/util/Map;",
        at = @At("RETURN"), cancellable = true, require = 0)
    private static void sableprops$findMovingFaces(LivingEntity entity, double distance, Predicate<BlockState> matches,
        CallbackInfoReturnable<Map<Direction, Double>> info) {
        Map<Direction, Double> moving = MovingCoatings.directions(entity, distance, matches);
        if (!moving.isEmpty()) {
            Map<Direction, Double> contacts = new EnumMap<>(Direction.class);
            contacts.putAll(info.getReturnValue());
            moving.forEach((side, score) -> contacts.merge(side, score, Math::min));
            info.setReturnValue(contacts);
        }
    }

    @Inject(method = "any(Lnet/minecraft/world/World;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/function/Predicate;)Z",
        at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$nearMovingGel(World world, AxisAlignedBB area, Predicate<BlockState> matches,
        CallbackInfoReturnable<Boolean> info) {
        if (MovingCoatings.nearby(world, area, matches)) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "underfoot(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)Lnet/minecraft/block/Block;",
        at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$movingGelUnderfoot(World world, Entity entity, CallbackInfoReturnable<Block> info) {
        BlockState state = MovingCoatings.underfoot(entity, PropGravity.direction(entity));
        if (state != null) {
            info.setReturnValue(state.func_177230_c());
        }
    }
}
