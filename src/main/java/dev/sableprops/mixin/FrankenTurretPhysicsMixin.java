package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import dev.sableprops.PropSimulation;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.entities.TestElementEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "ua.axolotl.portalmodadditions.sorted.turret.frankenturret.FrankenTurretCube", remap = false)
abstract class FrankenTurretPhysicsMixin {
    @Shadow private void setHasBeenHeld(boolean value) { throw new AssertionError(); }
    @Unique private boolean sableprops$wasHeld;
    @Unique private long sableprops$resumeAt;
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_HOP = EntityDataManager.func_187226_a(
        sableprops$entityClass(), DataSerializers.field_192734_n);
    @Unique private static final Object SABLEPROPS_IDLE = sableprops$idleState();

    @Unique private TestElementEntity sableprops$self() {
        return (TestElementEntity) (Object) this;
    }

    @Unique private static Class<? extends Entity> sableprops$entityClass() {
        try {
            return Class.forName("ua.axolotl.portalmodadditions.sorted.turret.frankenturret.FrankenTurretCube")
                .asSubclass(Entity.class);
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException(missing);
        }
    }

    @Unique private static Object sableprops$idleState() {
        try {
            return Class.forName("ua.axolotl.portalmodadditions.sorted.turret.frankenturret.FrankenTurretCubeState")
                .getField("IDLE").get(null);
        } catch (ReflectiveOperationException unavailable) {
            return null;
        }
    }

    @Inject(method = "func_70088_a", at = @At("RETURN"))
    private void sableprops$defineHop(CallbackInfo info) {
        sableprops$self().func_184212_Q().func_187214_a(SABLEPROPS_HOP, new CompoundNBT());
    }

    @Unique private long sableprops$nextHop() {
        return sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_HOP).func_74763_f("Until");
    }

    @Inject(method = "func_70071_h_", at = @At("HEAD"))
    private void sableprops$releaseCooldown(CallbackInfo info) {
        TestElementEntity cube = sableprops$self();
        if (!PhysicsProps.active(cube)) {
            return;
        }
        boolean held = cube.isPickedUp() || cube.func_184187_bx() != null;
        long now = cube.field_70170_p.func_82737_E();
        if (sableprops$wasHeld && !held) {
            sableprops$resumeAt = now + 20;
        }
        sableprops$wasHeld = held;
        if (!cube.field_70170_p.field_72995_K && !held && now >= sableprops$resumeAt) {
            setHasBeenHeld(false);
        }
    }

    @ModifyVariable(method = "tickWander", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean sableprops$walkOnBottom(boolean held) {
        TestElementEntity cube = sableprops$self();
        return held || PhysicsProps.active(cube) && (cube.field_70170_p.func_82737_E() < sableprops$resumeAt
            || !PropSimulation.bottomSupported(cube));
    }

    @Inject(method = "doStep", at = @At("HEAD"), cancellable = true)
    private void sableprops$spaceHops(CallbackInfoReturnable<Boolean> info) {
        TestElementEntity cube = sableprops$self();
        if (PhysicsProps.active(cube) && (cube.field_70170_p.func_82737_E() < sableprops$nextHop()
            || !PropSimulation.bottomSupported(cube))) {
            info.setReturnValue(true);
        }
    }

    @Redirect(method = "doStep", at = @At(value = "INVOKE",
        target = "Lua/axolotl/portalmodadditions/sorted/turret/frankenturret/FrankenTurretCube;func_213293_j(DDD)V"))
    private void sableprops$hopOnce(@Coerce TestElementEntity cube, double x, double y, double z) {
        Vector3d motion = new Vector3d(x, y, z);
        if (PhysicsProps.active(cube)) {
            if (!PropSimulation.bottomSupported(cube)) {
                return;
            }
            CompoundNBT hop = new CompoundNBT();
            hop.func_74772_a("Until", cube.field_70170_p.func_82737_E() + 40);
            cube.func_184212_Q().func_187227_b(SABLEPROPS_HOP, hop);
            motion = PropSimulation.hopVelocity(cube, motion);
            PropSimulation.applyBodyVelocity(cube, motion);
        }
        cube.func_213317_d(motion);
    }

    @ModifyVariable(method = "doStep", at = @At("STORE"), ordinal = 0)
    private float sableprops$lookAheadInPhysicsDirection(float vanillaAngle) {
        TestElementEntity cube = sableprops$self();
        if (!PhysicsProps.active(cube)) return vanillaAngle;
        Vector3d forward = PropSimulation.bodyDirection(cube, new Vector3d(0, 0, 1));
        return (float) Math.atan2(-forward.field_72450_a, forward.field_72449_c);
    }

    @Inject(method = "getCubeState", at = @At("HEAD"), cancellable = true)
    private void sableprops$restBetweenHops(CallbackInfoReturnable<Object> info) {
        TestElementEntity cube = sableprops$self();
        if (SABLEPROPS_IDLE != null && PhysicsProps.active(cube)
            && !sableprops$wasHeld && !cube.isPickedUp() && cube.func_184187_bx() == null
            && cube.field_70170_p.func_82737_E() >= sableprops$resumeAt
            && cube.field_70170_p.func_82737_E() < sableprops$nextHop()
            && cube.field_70170_p.func_82737_E() >= sableprops$nextHop() - 30) {
            info.setReturnValue(SABLEPROPS_IDLE);
        }
    }
}
