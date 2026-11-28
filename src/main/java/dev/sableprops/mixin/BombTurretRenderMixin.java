package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropPose;
import dev.sableprops.TurretAim;
import dev.sableprops.client.PropRendering;
import net.mcreator.portalmodmod.turret.BombTurretEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.common.sorted.turret.TurretState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.client.renderer.BombTurretRenderer", remap = false)
abstract class BombTurretRenderMixin {
    @Redirect(method = "render(Lnet/mcreator/portalmodmod/turret/BombTurretEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V",
        at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/turret/TurretState;isStanding()Z"))
    private boolean sableprops$skipAnimatedTip(TurretState state, @Coerce TurretEntity turret, float yaw, float partialTick,
        MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        return PhysicsProps.active(turret) || state.isStanding();
    }

    @Inject(method = "renderLaser", at = @At("HEAD"), cancellable = true)
    private void sableprops$noLaserWhenDisabled(@Coerce TurretEntity turret, float partialTick, MatrixStack matrix, CallbackInfo info) {
        if (!turret.getState().isStanding()) {
            info.cancel();
        }
    }

    @ModifyVariable(method = "renderLaser", at = @At("STORE"), index = 8)
    private Vector3d sableprops$rotateLaserLens(Vector3d lens, BombTurretEntity turret, float partialTick, MatrixStack matrix) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        if (pose == null) {
            return lens;
        }
        double yaw = Math.toRadians(turret.drawnHeadYaw(partialTick));
        Vector3d local = new Vector3d(Math.sin(yaw) * 0.228125, 0.4375, -Math.cos(yaw) * 0.228125);
        return TurretAim.relativePoint(turret.func_213302_cg() * 0.5, pose.rotation, local);
    }

    @Redirect(method = "renderLaser", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/mcreator/portalmodmod/client/renderer/BombTurretRenderer;at(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$traceFromRenderedFeet(Entity turret, float partialTick) {
        PropPose pose = PropRendering.pose(turret, partialTick);
        return pose == null ? PropPose.vanillaFeet(turret, partialTick) : PropRendering.feet(turret, pose, partialTick);
    }

    @Redirect(method = "renderLaser", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/util/math/vector/Vector3d;func_186678_a(D)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$traceWithinWeaponRange(Vector3d direction, double scale, BombTurretEntity turret,
        float partialTick, MatrixStack matrix) {
        return direction.func_186678_a(PhysicsProps.active(turret) ? Math.max(0, turret.viewDistance) : scale);
    }
}
