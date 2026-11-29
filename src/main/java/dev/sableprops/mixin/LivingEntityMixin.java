package dev.sableprops.mixin;

import dev.sableprops.GelSettings;
import dev.sableprops.GelType;
import dev.sableprops.MovingCoatings;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PanelMotion;
import dev.sableprops.PropGravity;
import dev.sableprops.Sculpture;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IWorldReader;
import net.portalmod.common.entities.TestElementEntity;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, remap = false)
abstract class LivingEntityMixin {
    @Unique private dev.sableprops.VanillaPropGels.Motion sableprops$vanillaCoatMotion;

    @Inject(method = "func_213352_e", at = @At("HEAD"))
    private void sableprops$startCoatedTravel(Vector3d input, CallbackInfo info) {
        sableprops$vanillaCoatMotion = dev.sableprops.VanillaPropGels.begin((LivingEntity) (Object) this);
    }

    @Inject(method = "func_213352_e", at = @At("RETURN"))
    private void sableprops$finishCoatedTravel(Vector3d input, CallbackInfo info) {
        dev.sableprops.VanillaPropGels.finish((LivingEntity) (Object) this, sableprops$vanillaCoatMotion);
        sableprops$vanillaCoatMotion = null;
    }
    @Unique private Vector3d sableprops$rampNormal;
    @Unique private Vector3d sableprops$rampStart;
    @Unique private Vector3d sableprops$rampMotion;
    @Unique private float sableprops$groundDamping;
    @Unique private boolean sableprops$gelRamp;
    @Unique private GelSettings sableprops$propulsion = GelSettings.DEFAULT;

    @Inject(method = "func_70664_aZ", at = @At("RETURN"))
    private void sableprops$firstGelJump(CallbackInfo info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        PanelMotion.gelJump(entity, ModList.get().isLoaded("portalmod_mod") || Sculpture.present(entity.field_70170_p));
    }

    @Inject(method = "func_213352_e", at = @At("HEAD"), cancellable = true)
    private void sableprops$skipVanillaTravel(Vector3d input, CallbackInfo info) {
        Object self = this;
        if (self instanceof TestElementEntity && PhysicsProps.active((TestElementEntity) self)) {
            TestElementEntity prop = (TestElementEntity) self;
            if (!prop.func_184218_aH() && !prop.field_70145_X) {
                info.cancel();
                return;
            }
        }
        LivingEntity entity = (LivingEntity) self;
        sableprops$gelRamp = false;
        boolean panels = ModList.get().isLoaded("portalmod_mod") || Sculpture.present(entity.field_70170_p);
        if (sableprops$canLaunch(entity) && entity.func_213322_ci().field_72448_b <= .12) {
            sableprops$propulsion = PanelMotion.propulsionSettings(entity, panels);
            sableprops$rampNormal = panels && !entity.func_225608_bj_() ? PanelMotion.propulsionSlope(entity) : null;
            sableprops$gelRamp = sableprops$rampNormal != null;
            if (!sableprops$gelRamp && panels && !entity.func_225608_bj_()) {
                sableprops$rampNormal = PanelMotion.panelSlope(entity);
            }
            sableprops$rampStart = sableprops$rampNormal == null ? null : entity.func_213303_ch();
        }
    }

    @Redirect(method = "func_233633_a_", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/LivingEntity;func_213315_a(Lnet/minecraft/entity/MoverType;Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private void sableprops$moveOnRamp(LivingEntity entity, MoverType type, Vector3d movement) {
        if (sableprops$rampNormal == null) {
            entity.func_213315_a(type, movement);
            return;
        }
        sableprops$rampMotion = movement;
        entity.func_213315_a(type, PanelMotion.climbSlope(entity, movement, sableprops$rampNormal));
        PanelMotion.followDownhillSlope(entity, sableprops$rampNormal, sableprops$rampStart, movement);
    }

    @Redirect(method = "func_213352_e", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/block/BlockState;getSlipperiness(Lnet/minecraft/world/IWorldReader;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;)F"))
    private float sableprops$frictionlessCoating(BlockState state, IWorldReader world, BlockPos pos, Entity entity) {
        if (!ModList.get().isLoaded("portalmodadditions")) {
            return state.getSlipperiness(world, pos, entity);
        }
        BlockState coating = MovingCoatings.underfoot(entity, PropGravity.direction(entity));
        return coating != null && GelType.surface(coating.func_177230_c()) == GelType.FRICTIONLESS
            ? 1f : state.getSlipperiness(world, pos, entity);
    }

    @ModifyVariable(method = "func_213352_e", at = @At("STORE"), index = 9,
        slice = @Slice(from = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/BlockState;getSlipperiness(Lnet/minecraft/world/IWorldReader;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;)F"),
            to = @At(value = "INVOKE",
                target = "Lnet/minecraft/entity/LivingEntity;func_233633_a_(Lnet/minecraft/util/math/vector/Vector3d;F)Lnet/minecraft/util/math/vector/Vector3d;")))
    private float sableprops$retainPropulsionMomentum(float damping, Vector3d input) {
        boolean steering = input.field_72450_a * input.field_72450_a + input.field_72449_c * input.field_72449_c > 1e-8;
        if (sableprops$propulsion.tunesPropulsion() && steering) {
            // Ground drag would cancel small acceleration settings before they reach the speed cap.
            damping += (1 - damping) * sableprops$propulsion.strength;
        }
        sableprops$groundDamping = damping;
        return damping;
    }

    @Redirect(method = "func_213352_e", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/LivingEntity;func_233633_a_(Lnet/minecraft/util/math/vector/Vector3d;F)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$keepRampAcceleration(LivingEntity entity, Vector3d input, float friction) {
        if (sableprops$rampNormal != null) {
            entity.func_230245_c_(true);
        }
        if (!sableprops$propulsion.tunesPropulsion()) {
            return entity.func_233633_a_(input, friction);
        }
        Vector3d steering = input.func_178785_b(-entity.field_70177_z * ((float) Math.PI / 180));
        Vector3d motion = entity.func_213322_ci();
        double acceleration = entity.func_233570_aj_()
            ? entity.func_70689_ay() * .21600002f / (friction * friction * friction) : entity.field_70747_aH;
        Vector3d regular = motion.func_178787_e(steering.func_186678_a(acceleration / Math.max(1, input.func_72433_c())));
        // Inclines change contact geometry and launch direction, not the gel's
        // acceleration, drag or speed limit. Use the same helper path as flat gel.
        double normalLimit = acceleration / Math.max(.015, 1 - .91 * friction);
        Vector3d accelerated = sableprops$propulsion.adjustedPropulsion(regular, motion, steering, normalLimit);
        entity.func_213317_d(motion.func_178787_e(accelerated.func_178788_d(regular)));
        return entity.func_233633_a_(input, friction);
    }

    @Inject(method = "func_213352_e", at = @At("RETURN"))
    private void sableprops$leavePropulsionRamp(Vector3d input, CallbackInfo info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        dev.sableprops.SculptureCollision.Result contact = dev.sableprops.SculptureCollision.contact(entity);
        if (contact != null && sableprops$rampStart != null) {
            if (entity.func_213322_ci().field_72448_b <= .12) {
                entity.func_230245_c_(contact.grounded);
                if (!contact.grounded && sableprops$gelRamp && !entity.field_70123_F) {
                    Vector3d horizontal = entity.func_213303_ch().func_178788_d(sableprops$rampStart).func_216372_d(1, 0, 1);
                    Vector3d launch = PanelMotion.rampVelocity(horizontal, sableprops$rampNormal);
                    if (launch.field_72448_b > 0) {
                        entity.func_213317_d(launch);
                    }
                }
            }
            // Ground and wall flags already came from the same Sculpture manifold.
            // The panel-only post-correction must not reinterpret that movement.
            sableprops$rampStart = null;
        }
        if (sableprops$rampStart != null) {
            Vector3d displacement = entity.func_213303_ch().func_178788_d(sableprops$rampStart);
            Vector3d horizontal = displacement.func_216372_d(1, 0, 1);
            Vector3d inputMotion = sableprops$rampMotion != null ? sableprops$rampMotion : horizontal;
            Vector3d requested = inputMotion.func_216372_d(1, 0, 1);
            if (entity.func_213322_ci().field_72448_b <= .12) {
                boolean supported = PanelMotion.propulsionSlope(entity) != null || PanelMotion.panelSlope(entity) != null;
                if (supported) {
                    entity.func_230245_c_(true);
                    if (entity.field_70123_F) {
                        Vector3d motion = entity.func_213322_ci();
                        Vector3d retained = PanelMotion.slopeGroundVelocity(motion, inputMotion, horizontal, sableprops$groundDamping);
                        entity.func_213317_d(retained);
                    }
                } else if (sableprops$gelRamp && (!entity.field_70123_F
                    || horizontal.func_72438_d(requested) < 1e-6)) {
                    Vector3d launch = PanelMotion.rampVelocity(horizontal, sableprops$rampNormal);
                    if (launch.field_72448_b > 0) {
                        entity.func_213317_d(launch);
                        entity.func_230245_c_(false);
                    }
                }
            }
        }
        sableprops$rampMotion = null;
        sableprops$rampStart = null;
        sableprops$rampNormal = null;
        sableprops$propulsion = GelSettings.DEFAULT;
    }

    @Unique
    private static boolean sableprops$canLaunch(LivingEntity entity) {
        return !entity.func_70090_H() && !entity.func_180799_ab() && !entity.func_184613_cA() && !entity.func_189652_ae()
            && (!(entity instanceof PlayerEntity) || !((PlayerEntity) entity).field_71075_bZ.field_75100_b);
    }
}
