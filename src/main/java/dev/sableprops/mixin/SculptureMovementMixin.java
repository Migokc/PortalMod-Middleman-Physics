package dev.sableprops.mixin;

import dev.sableprops.SculptureCollision;
import dev.sableprops.SculptureContactAccess;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Entity.class, remap = false, priority = 1100)
abstract class SculptureMovementMixin implements SculptureContactAccess {
    @Shadow private Vector3d func_213306_e(Vector3d motion) { throw new AssertionError(); }
    @Unique private SculptureCollision.Result sableprops$movingContact;
    @Unique private SculptureCollision.Result sableprops$lastContact;
    @Unique private int sableprops$reportedContactErrors;

    @Override
    public SculptureCollision.Result sableprops$contact() {
        return sableprops$lastContact;
    }

    @Inject(method = "func_213315_a", at = @At("HEAD"))
    private void sableprops$beginMove(MoverType type, Vector3d motion, CallbackInfo info) {
        sableprops$movingContact = null;
    }

    @Redirect(method = "func_213315_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_213306_e(Lnet/minecraft/util/math/vector/Vector3d;)Lnet/minecraft/util/math/vector/Vector3d;"))
    private Vector3d sableprops$moveWithContact(Entity entity, Vector3d motion) {
        SculptureCollision.Result contact = SculptureCollision.move(entity, motion, this::func_213306_e);
        if (contact == null) {
            return func_213306_e(motion);
        }
        sableprops$movingContact = contact;
        return contact.motion;
    }

    @Inject(method = "func_213315_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_226268_ag_()Lnet/minecraft/util/math/BlockPos;"))
    private void sableprops$applyManifold(MoverType type, Vector3d motion, CallbackInfo info) {
        SculptureCollision.Result contact = sableprops$movingContact;
        if (contact != null) {
            Entity entity = (Entity) (Object) this;
            entity.field_70123_F = contact.wallX || contact.wallZ;
            entity.field_70124_G = contact.vertical;
            entity.func_230245_c_(contact.grounded);
            if (contact.grounded) {
                entity.field_70143_R = 0;
            }
        }
    }

    @Redirect(method = "func_213315_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_213293_j(DDD)V"))
    private void sableprops$retainUnblockedVelocity(Entity entity, double x, double y, double z) {
        SculptureCollision.Result contact = sableprops$movingContact;
        Vector3d before = entity.func_213322_ci();
        entity.func_213293_j(contact != null && !contact.wallX ? before.field_72450_a : x, y,
            contact != null && !contact.wallZ ? before.field_72449_c : z);
    }

    @Inject(method = "func_213315_a", at = @At("RETURN"))
    private void sableprops$endMove(MoverType type, Vector3d motion, CallbackInfo info) {
        sableprops$lastContact = sableprops$movingContact;
        Entity entity = (Entity) (Object) this;
        if (sableprops$lastContact != null && entity instanceof net.minecraft.entity.player.PlayerEntity
            && sableprops$reportedContactErrors < 3) {
            Vector3d difference = entity.func_174813_aQ().func_189972_c()
                .func_178788_d(sableprops$lastContact.bounds.func_189972_c());
            double mismatch = difference.func_189985_c();
            if (sableprops$lastContact.unresolvedOverlap || mismatch > 1e-6 && mismatch < 1) {
                sableprops$reportedContactErrors++;
                org.apache.logging.log4j.LogManager.getLogger("SculptureContact").warn(
                    "Contact mismatch: client={}, overlap={}, externalCorrection={}, movement={}, stepHeight={}",
                    entity.field_70170_p.field_72995_K, sableprops$lastContact.unresolvedOverlap, difference,
                    sableprops$lastContact.motion, entity.field_70138_W);
            }
        }
    }
}
