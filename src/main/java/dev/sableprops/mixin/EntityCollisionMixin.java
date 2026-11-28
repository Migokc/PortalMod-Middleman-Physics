package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import dev.sableprops.PanelMotion;
import dev.sableprops.Sculpture;
import java.util.stream.Stream;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.ReuseableStream;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Entity.class, remap = false)
abstract class EntityCollisionMixin {
    @Unique private Vector3d sableprops$moveStart;
    @Unique private float sableprops$fallBeforeMove;
    @Unique private boolean sableprops$groundedBeforeMove;

    @Inject(method = "func_213315_a", at = @At("HEAD"))
    private void sableprops$recordPanelContact(MoverType type, Vector3d incoming, CallbackInfo info) {
        Entity entity = (Entity) (Object) this;
        sableprops$moveStart = entity.func_213303_ch();
        sableprops$fallBeforeMove = entity.field_70143_R;
        sableprops$groundedBeforeMove = entity.func_233570_aj_();
    }

    @Inject(method = "func_213315_a", at = @At("RETURN"))
    private void sableprops$applyPanelGel(MoverType type, Vector3d incoming, CallbackInfo info) {
        Entity entity = (Entity) (Object) this;
        if (type != MoverType.SHULKER && (ModList.get().isLoaded("portalmod_mod") || Sculpture.present(entity.field_70170_p))) {
            PanelMotion.applyGelContact(entity, incoming, sableprops$moveStart, sableprops$fallBeforeMove, sableprops$groundedBeforeMove);
            PanelMotion.settleRider(entity, sableprops$moveStart);
        }
    }

    @Redirect(method = "func_184231_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/block/Block;func_180658_a(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;F)V"))
    private void sableprops$softenGelLanding(Block block, World world, BlockPos pos, Entity entity, float distance) {
        if (!(ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world)) || !PanelMotion.onRepulsionLanding(entity)) {
            block.func_180658_a(world, pos, entity, distance);
        }
    }

    @Redirect(method = "func_213315_a", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/block/BlockState;isAir(Lnet/minecraft/world/IBlockReader;Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean sableprops$playStepsOnCoating(BlockState state, IBlockReader reader, BlockPos pos) {
        return state.isAir(reader, pos) && PanelMotion.gelStep((Entity) (Object) this) == null
            && dev.sableprops.HydraulicPiston.stepSound((Entity)(Object)this)==null;
    }

    @ModifyArg(method = "func_213315_a", index = 1, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_180429_a(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)V"))
    private BlockState sableprops$gelStepSound(BlockState state) {
        BlockState coating = PanelMotion.gelStep((Entity) (Object) this);
        BlockState piston=dev.sableprops.HydraulicPiston.stepSound((Entity)(Object)this);
        return coating != null ? coating : piston != null ? piston : state;
    }

    // Add moving shapes before vanilla chooses between the single-axis and multi-axis solvers.
    @ModifyVariable(method = "func_223307_a", at = @At("HEAD"), argsOnly = true, index = 5)
    private static ReuseableStream<VoxelShape> sableprops$includePanelsInSweep(ReuseableStream<VoxelShape> shapes,
        Entity entity, Vector3d motion, AxisAlignedBB bounds, World world, ISelectionContext context) {
        if (!(ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world))) {
            return shapes;
        }
        Stream<VoxelShape> panels = PanelMotion.movementCollisionStream(world, bounds.func_216361_a(motion), context.getEntity());
        return panels == null ? shapes : new ReuseableStream<>(Stream.concat(shapes.func_212761_a(), panels));
    }

    @Inject(method = "func_70108_f", at = @At("HEAD"), cancellable = true)
    private void sableprops$avoidDuplicatePush(Entity other, CallbackInfo info) {
        Entity self = (Entity) (Object) this;
        boolean a = PhysicsProps.active(self);
        boolean b = PhysicsProps.active(other);
        if (a && (b || PhysicsProps.standsOn(other.func_174813_aQ(), self.func_174813_aQ()))
            || b && PhysicsProps.standsOn(self.func_174813_aQ(), other.func_174813_aQ())) {
            info.cancel();
        }
    }

    @Redirect(method = "func_213298_c", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_226665_a__(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Z"))
    private boolean sableprops$excludePropsFromPlayerPoseCheck(World world, Entity entity, AxisAlignedBB bounds) {
        if (entity instanceof PlayerEntity) {
            return world.func_234865_b_(entity, bounds, candidate -> !PhysicsProps.active(candidate));
        }
        return world.func_226665_a__(entity, bounds);
    }
}
