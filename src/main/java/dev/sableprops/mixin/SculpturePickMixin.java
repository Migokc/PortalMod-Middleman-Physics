package dev.sableprops.mixin;

import dev.sableprops.HydraulicPiston;
import dev.sableprops.Sculpture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, remap = false)
abstract class SculpturePickMixin {
    @Inject(method = "func_213324_a", at = @At("RETURN"), cancellable = true)
    private void sableprops$pickSculpture(double reach, float partial, boolean fluids, CallbackInfoReturnable<RayTraceResult> info) {
        Entity view = (Entity) (Object) this;
        boolean sculptures = Sculpture.present(view.field_70170_p);
        boolean pistons = view instanceof PlayerEntity && HydraulicPiston.present(view.field_70170_p);
        if (reach <= 0 || !sculptures && !pistons) {
            return;
        }
        Vector3d start = view.func_174824_e(partial);
        Vector3d end = start.func_178787_e(view.func_70676_i(partial).func_186678_a(reach));
        RayTraceResult hit = info.getReturnValue();
        double limit = hit.func_216346_c() == RayTraceResult.Type.MISS ? 1.000001 : start.func_72438_d(hit.func_216347_e()) / reach;
        Sculpture.Hit sculpture = sculptures ? (view instanceof PlayerEntity ? Sculpture.traceEditable((PlayerEntity) view, start, end, limit) : Sculpture.trace(view.field_70170_p, start, end, limit)) : null;
        if (sculpture != null) {
            info.setReturnValue(sculpture);
            limit = start.func_72438_d(sculpture.func_216347_e()) / reach;
        }
        if (pistons) {
            BlockRayTraceResult foot = HydraulicPiston.traceFoot(view.field_70170_p, start, end, reach * reach * limit * limit);
            if (foot != null) {
                info.setReturnValue(foot);
            }
        }
    }
}
