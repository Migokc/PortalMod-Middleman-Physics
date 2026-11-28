package dev.sableprops.mixin;

import dev.sableprops.GelCoating;
import dev.sableprops.GelType;
import dev.sableprops.MoreGelsCoat;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropSimulation;
import dev.sableprops.PropPose;
import dev.sableprops.Rotations;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.util.ModUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TestElementEntity.class, remap = false, priority = 999)
abstract class TestElementMixin implements PropAccess {
    @Unique private static final ThreadLocal<Boolean> SABLEPROPS_DROP_GENTLE = ThreadLocal.withInitial(() -> false);
    @Unique private static final String SABLEPROPS_POSE = "SablePropsPose";
    @Unique private static final String SABLEPROPS_GEL = "SablePropsGel";
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_SNAPSHOT = EntityDataManager.func_187226_a(
        TestElementEntity.class, DataSerializers.field_192734_n);
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_COATING = EntityDataManager.func_187226_a(
        TestElementEntity.class, DataSerializers.field_192734_n);

    @Unique private PropPose sableprops$previousPose;
    @Unique private PropPose sableprops$currentPose;
    @Unique private Quaternion sableprops$savedRotation;
    @Unique private CompoundNBT sableprops$gelData;
    @Unique private GelCoating sableprops$gel = GelCoating.EMPTY;
    @Unique private long sableprops$lastSplat = Long.MIN_VALUE;
    @Unique private boolean sableprops$dataReady;
    @Unique private int sableprops$releaseWatch;
    @Unique private Vector3d sableprops$releaseVelocity;
    @Unique private CompoundNBT sableprops$lastPoseData;
    @Unique private int sableprops$poseDbgTicks;
    @Unique private int sableprops$poseDbgUpdates;
    @Unique private int sableprops$renderDbgCalls;
    @Unique private int sableprops$renderDbgSnaps;

    @Inject(method = "func_70088_a", at = @At("RETURN"))
    private void sableprops$definePose(CallbackInfo info) {
        sableprops$self().func_184212_Q().func_187214_a(SABLEPROPS_SNAPSHOT, new CompoundNBT());
        sableprops$self().func_184212_Q().func_187214_a(SABLEPROPS_COATING, new CompoundNBT());
        sableprops$dataReady = true;
    }

    @Inject(method = "func_70071_h_", at = @At("RETURN"))
    private void sableprops$sampleClientPose(CallbackInfo info) {
        TestElementEntity entity = sableprops$self();
        if(!dev.sableprops.ModSettings.physics(entity.field_70170_p)) {
            sableprops$previousPose=sableprops$currentPose=null; return;
        }
        if (!entity.field_70170_p.field_72995_K) {
            if (sableprops$releaseWatch > 0) {
                sableprops$releaseWatch--;
                org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] postReleaseTick"
                    + sableprops$releaseWatch + ": vel=" + entity.func_213322_ci()
                    + " passenger=" + entity.func_184218_aH() + " pos=" + entity.func_213303_ch());
            }
            if (!PhysicsProps.active(entity) && entity.func_70090_H()) {
                sableprops$washGel();
            }
            return;
        }
        CompoundNBT poseData = entity.func_184212_Q().func_187225_a(SABLEPROPS_SNAPSHOT);
        if (poseData != sableprops$lastPoseData) {
            sableprops$lastPoseData = poseData;
            sableprops$poseDbgUpdates++;
        }
        if (++sableprops$poseDbgTicks % 100 == 0) {
            org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] poseSync: ticks="
                + sableprops$poseDbgTicks + " dataUpdates=" + sableprops$poseDbgUpdates
                + " renderCalls=" + sableprops$renderDbgCalls + " epochSnaps=" + sableprops$renderDbgSnaps);
        }
        sableprops$previousPose = sableprops$currentPose;
        sableprops$currentPose = PhysicsProps.inTube(entity) ? null
            : PropPose.decode(poseData);
        if (sableprops$currentPose == null || entity.isPickedUp()) {
            return;
        }
        Vector3d feet = sableprops$currentPose.feet;
        Vector3d previous = sableprops$previousPose == null || sableprops$previousPose.epoch != sableprops$currentPose.epoch
            ? feet : sableprops$previousPose.feet;
        entity.func_70107_b(feet.field_72450_a, feet.field_72448_b, feet.field_72449_c);
        entity.field_70142_S = entity.field_70169_q = previous.field_72450_a;
        entity.field_70137_T = entity.field_70167_r = previous.field_72448_b;
        entity.field_70136_U = entity.field_70166_s = previous.field_72449_c;
    }

    @Inject(method = "onHolderTeleport", at = @At("HEAD"))
    private void sableprops$onHolderTeleport(PortalEntity entry, PortalEntity exit, CallbackInfo info) {
        PropSimulation.recordHolderPortal(sableprops$self(), entry);
    }

    @Inject(method = "onHolderTeleportPacket", at = @At("HEAD"))
    private void sableprops$onHolderTeleportPacket(CallbackInfo info) {
        PropSimulation.noteHolderPortalPacket(sableprops$self());
    }

    @Inject(method = "func_184210_p", at = @At("HEAD"))
    private void sableprops$initializeReleasePosition(CallbackInfo info) {
        TestElementEntity entity = sableprops$self();
        if(!dev.sableprops.ModSettings.physics(entity.field_70170_p)) return;
        StackTraceElement[] trace = Thread.currentThread().getStackTrace();
        StringBuilder callers = new StringBuilder();
        for (int i = 2; i < Math.min(5, trace.length); i++) {
            callers.append(" <- ").append(trace[i].getClassName()).append('.').append(trace[i].getMethodName());
        }
        org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] stopRiding: remote="
            + entity.field_70170_p.field_72995_K + " vehicle=" + entity.func_184187_bx() + callers);
        if (!entity.field_70170_p.field_72995_K) {
            sableprops$releaseWatch = 4;
        }
        if (!entity.field_70170_p.field_72995_K && entity.serverOldPos == null
            && entity.isPickedUp() && PhysicsProps.supports(entity)) {
            entity.serverOldPos = new Vec3(entity.func_213303_ch());
        }
    }

    @Inject(method = "dropHeldEntities", at = @At("HEAD"))
    private static void sableprops$logDropHeld(net.minecraft.entity.player.PlayerEntity player,
        boolean launch, boolean gentle, net.minecraft.item.ItemStack stack, CallbackInfo info) {
        SABLEPROPS_DROP_GENTLE.set(gentle);
        StringBuilder list = new StringBuilder();
        for (net.minecraft.entity.Entity e : player.func_184188_bt()) {
            list.append(" [").append(e.func_145782_y()).append(']')
                .append(e.getClass().getSimpleName());
        }
        org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] dropHeldEntities: remote="
            + player.field_70170_p.field_72995_K + " launch=" + launch + " gentle=" + gentle
            + " passengers=" + player.func_184188_bt().size() + list);
    }

    @Inject(method = "dropHeldEntities", at = @At("RETURN"))
    private static void sableprops$logDropHeldEnd(net.minecraft.entity.player.PlayerEntity player,
        boolean launch, boolean gentle, net.minecraft.item.ItemStack stack, CallbackInfo info) {
        StringBuilder speeds = new StringBuilder();
        for (TestElementEntity e : player.field_70170_p.func_175647_a(TestElementEntity.class,
            player.func_174813_aQ().func_186662_g(32), entity -> true)) {
            speeds.append(" [").append(e.func_145782_y()).append("] vel=").append(e.func_213322_ci());
        }
        org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] dropHeldEnd: remote="
            + player.field_70170_p.field_72995_K + speeds);
        SABLEPROPS_DROP_GENTLE.set(false);
    }

    @Redirect(method = "dropHeldEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"), require = 0)
    private static void sableprops$logDropVelocity(net.minecraft.entity.Entity entity, Vector3d velocity) {
        if (entity instanceof TestElementEntity && !entity.field_70170_p.field_72995_K) {
            org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] dropVel: " + velocity);
        }
        entity.func_213317_d(velocity);
    }

    @Redirect(method = "func_184210_p", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/entities/TestElementEntity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private void sableprops$releaseWithBodyMomentum(TestElementEntity entity, Vector3d momentum) {
        Vector3d carryVelocity = entity.field_70170_p.field_72995_K ? null : PropSimulation.carryVelocity(entity);
        Vector3d applied = carryVelocity == null ? momentum : carryVelocity;
        entity.func_213317_d(applied);
        sableprops$releaseVelocity = !dev.sableprops.ModSettings.physics(entity.field_70170_p) || SABLEPROPS_DROP_GENTLE.get() ? null : applied;
    }

    @Inject(method = "func_184210_p", at = @At("RETURN"))
    private void sableprops$restoreReleaseMomentum(CallbackInfo info) {
        TestElementEntity entity = sableprops$self();
        if (sableprops$releaseVelocity != null
            && entity.func_213322_ci().func_72433_c() < 1.0E-4) {
            // Glacier's cube drop stabilizer (or another mod) wiped the release
            // velocity after dismount; restore the momentum we applied.
            entity.func_213317_d(sableprops$releaseVelocity);
        }
    }

    @Override
    public Vector3d sableprops$releaseVelocity() {
        return sableprops$releaseVelocity;
    }

    @Override
    public void sableprops$clearReleaseVelocity() {
        sableprops$releaseVelocity = null;
    }

    @Inject(method = "func_213281_b", at = @At("RETURN"))
    private void sableprops$savePose(CompoundNBT nbt, CallbackInfo info) {
        GelCoating coating = dev.sableprops.ModSettings.physics(sableprops$self().field_70170_p)?sableprops$coating()
            : GelCoating.decode(sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_COATING));
        if (coating.gel != GelType.NONE) {
            nbt.func_218657_a(SABLEPROPS_GEL, coating.encode());
        }
        if (sableprops$savedRotation == null) {
            return;
        }
        Quaternion rotation = sableprops$savedRotation;
        CompoundNBT pose = new CompoundNBT();
        pose.func_74776_a("X", rotation.func_195889_a());
        pose.func_74776_a("Y", rotation.func_195891_b());
        pose.func_74776_a("Z", rotation.func_195893_c());
        pose.func_74776_a("W", rotation.func_195894_d());
        nbt.func_218657_a(SABLEPROPS_POSE, pose);
    }

    @Inject(method = "func_70037_a", at = @At("RETURN"))
    private void sableprops$loadPose(CompoundNBT nbt, CallbackInfo info) {
        sableprops$self().func_184212_Q().func_187227_b(SABLEPROPS_COATING, nbt.func_74775_l(SABLEPROPS_GEL));
        if (nbt.func_150297_b(SABLEPROPS_POSE, 10)) {
            CompoundNBT pose = nbt.func_74775_l(SABLEPROPS_POSE);
            sableprops$savedRotation = Rotations.normalized(pose.func_74760_g("X"), pose.func_74760_g("Y"),
                pose.func_74760_g("Z"), pose.func_74760_g("W"));
        } else {
            sableprops$savedRotation = null;
        }
    }

    @Override
    public boolean sableprops$active() {
        return dev.sableprops.ModSettings.physics(sableprops$self().field_70170_p) && sableprops$dataReady
            && sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_SNAPSHOT).func_74764_b("e");
    }

    @Override
    public Quaternion sableprops$rotation() {
        TestElementEntity entity = sableprops$self();
        if (entity.field_70170_p.field_72995_K) {
            PropPose pose = sableprops$renderPose(1);
            return pose == null ? Rotations.upright(entity.field_70177_z) : new Quaternion(pose.rotation);
        }
        return sableprops$savedRotation == null ? Rotations.upright(entity.field_70177_z)
            : new Quaternion(sableprops$savedRotation);
    }

    @Override
    public Quaternion sableprops$renderRotation(float partialTick) {
        PropPose pose = sableprops$renderPose(partialTick);
        return pose == null ? Rotations.upright(sableprops$self().field_70177_z) : pose.rotation;
    }

    @Override
    public PropPose sableprops$renderPose(float partialTick) {
        if (!sableprops$active()) {
            return null;
        }
        PropPose latest = sableprops$currentPose;
        if (latest == null) {
            latest = PropPose.decode(sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_SNAPSHOT));
        }
        sableprops$renderDbgCalls++;
        if (sableprops$previousPose != null && latest != null
            && sableprops$previousPose.epoch != latest.epoch) {
            sableprops$renderDbgSnaps++;
        }
        return sableprops$previousPose == null || latest == null ? latest
            : sableprops$previousPose.interpolate(latest, partialTick);
    }

    @Override
    public void sableprops$publish(PropPose pose) {
        if (pose != null) {
            sableprops$savedRotation = new Quaternion(pose.rotation);
        }
        sableprops$self().func_184212_Q().func_187227_b(SABLEPROPS_SNAPSHOT, pose == null ? new CompoundNBT() : pose.encode());
    }

    @Redirect(method = "fizzleTick", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/entities/TestElementEntity;func_213317_d(Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private void sableprops$keepVerticalDrift(TestElementEntity entity, Vector3d drift) {
        if (PhysicsProps.supports(entity)) {
            drift = drift.func_72441_c(0, entity.func_213322_ci().field_72448_b, 0);
        }
        entity.func_213317_d(drift);
    }

    @Override
    public GelCoating sableprops$coating() {
        if(!dev.sableprops.ModSettings.physics(sableprops$self().field_70170_p)) return GelCoating.EMPTY;
        if (!sableprops$dataReady) {
            return sableprops$gel;
        }
        CompoundNBT data = sableprops$self().func_184212_Q().func_187225_a(SABLEPROPS_COATING);
        if (data != sableprops$gelData) {
            sableprops$gelData = data;
            sableprops$gel = GelCoating.decode(data);
        }
        return sableprops$gel;
    }

    @Override
    public void sableprops$applyGel(GelType gel, int rgb) {
        TestElementEntity entity = sableprops$self();
        if (entity.field_70170_p.field_72995_K || !PhysicsProps.supports(entity) || entity.isFizzling()) {
            return;
        }
        long tick = entity.field_70170_p.func_82737_E();
        GelCoating previous = sableprops$coating();
        // Group a continuous stream into splats, as the tube does for painted blocks.
        if (previous.gel == gel && previous.rgb == rgb && sableprops$lastSplat != Long.MIN_VALUE
            && tick - sableprops$lastSplat < 20) {
            return;
        }
        GelCoating coating = new GelCoating(gel, rgb, entity.field_70170_p.field_73012_v.nextLong());
        sableprops$setCoating(coating);
        PropSimulation.shareGelCoating(entity, coating);
    }

    @Override
    public void sableprops$washGel() {
        sableprops$washGel(false);
    }

    @Override
    public void sableprops$washGelFromTube() {
        sableprops$washGel(true);
    }

    @Unique
    private void sableprops$washGel(boolean tubeWater) {
        TestElementEntity entity = sableprops$self();
        if (entity.field_70170_p.field_72995_K) {
            return;
        }
        MoreGelsCoat.wash(entity);
        if (sableprops$coating().gel != GelType.NONE) {
            sableprops$setCoating(GelCoating.EMPTY, tubeWater);
            PropSimulation.shareGelCoating(entity, GelCoating.EMPTY);
        }
    }

    @Override
    public void sableprops$setCoating(GelCoating coating) {
        sableprops$setCoating(coating, false);
    }

    @Unique
    private void sableprops$setCoating(GelCoating coating, boolean tubeWater) {
        TestElementEntity entity = sableprops$self();
        GelCoating previous = sableprops$coating();
        sableprops$lastSplat = entity.field_70170_p.func_82737_E();
        entity.func_184212_Q().func_187227_b(SABLEPROPS_COATING,
            coating.gel == GelType.NONE ? new CompoundNBT() : coating.encode());
        if (!entity.field_70170_p.field_72995_K && (previous.gel != coating.gel || previous.rgb != coating.rgb)) {
            if (tubeWater) {
                entity.func_184185_a(SoundEvents.field_187547_bF, .4f, 1.4f);
            } else {
                entity.func_184185_a(coating.gel == GelType.NONE ? SoundInit.GEL_COLLECT.get() : SoundInit.GEL_PLACE.get(),
                    1, ModUtil.randomSlightSoundPitch());
            }
        }
    }

    @Unique
    private TestElementEntity sableprops$self() {
        return (TestElementEntity) (Object) this;
    }
}
