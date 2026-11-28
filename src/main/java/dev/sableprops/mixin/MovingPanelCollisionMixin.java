package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import dev.sableprops.Sculpture;
import java.util.Collections;
import java.util.Iterator;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapeSpliterator;
import net.minecraft.world.ICollisionReader;
import net.minecraft.world.World;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VoxelShapeSpliterator.class, remap = false)
abstract class MovingPanelCollisionMixin {
    @Shadow @Final private Entity field_234868_a_;
    @Shadow @Final private AxisAlignedBB field_234869_b_;
    @Shadow @Final private ICollisionReader field_234874_g_;
    @Shadow @Final private BiPredicate<BlockState, BlockPos> field_241458_i_;
    @Unique private Iterator<VoxelShape> sableprops$movingPlates;

    @Inject(method = "func_234878_a_", at = @At("HEAD"), cancellable = true)
    private void sableprops$includeMovingPanelPlates(Consumer<? super VoxelShape> output, CallbackInfoReturnable<Boolean> info) {
        if (sableprops$movingPlates == null) {
            World world = field_234874_g_ instanceof World ? (World) field_234874_g_
                : field_234868_a_ == null ? null : field_234868_a_.field_70170_p;
            sableprops$movingPlates = world != null && (ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world))
                ? PanelMotion.collisions(world, field_234869_b_, field_241458_i_, field_234868_a_) : Collections.emptyIterator();
        }
        if (sableprops$movingPlates.hasNext()) {
            output.accept(sableprops$movingPlates.next());
            info.setReturnValue(true);
        }
    }
}
