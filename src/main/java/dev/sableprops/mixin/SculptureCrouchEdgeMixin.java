package dev.sableprops.mixin;

import dev.sableprops.PropGravity;
import dev.sableprops.SculptureCollision;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerEntity.class, remap = false)
abstract class SculptureCrouchEdgeMixin {
    @Shadow protected abstract boolean func_226565_dV_();
    @Shadow private boolean func_242375_q() { throw new AssertionError(); }
    @Unique private Vector3d sableprops$edgeRequested;

    @Inject(method = "func_225514_a_", at = @At("HEAD"))
    private void sableprops$rememberEdgeInput(Vector3d motion, MoverType type, CallbackInfoReturnable<Vector3d> info) {
        sableprops$edgeRequested = motion;
    }

    @Inject(method = "func_225514_a_", at = @At("RETURN"), cancellable = true)
    private void sableprops$continuousSculptureEdge(Vector3d motion, MoverType type, CallbackInfoReturnable<Vector3d> info) {
        Vector3d requested = sableprops$edgeRequested;
        Vector3d vanilla = info.getReturnValue();
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (requested == null || requested.field_72450_a == vanilla.field_72450_a && requested.field_72449_c == vanilla.field_72449_c
            || type != MoverType.SELF && type != MoverType.PLAYER || player.field_71075_bZ.field_75100_b
            || !func_226565_dV_() || !func_242375_q() || SculptureCollision.active()
            || PropGravity.direction(player) != Direction.DOWN) {
            return;
        }
        // Vanilla remains the fallback for support from ordinary blocks/panels.
        // A Sculpture can improve that result along its actual diagonal edge.
        info.setReturnValue(SculptureCollision.crouchEdge(player, requested, vanilla));
    }
}
