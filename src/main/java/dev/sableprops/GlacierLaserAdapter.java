package dev.sableprops;

import java.util.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import org.lex.apertureprops.entity.RedirectionCubeEntity;

/**
 * Unspawned stand-in that lets ApertureProps lasers drive Glacier laser cubes.
 * The emitter recognises RedirectionCubeEntity by type, so the adapter borrows
 * that identity while forwarding its shape and interactions to the real cube.
 * Its bounding box is a spy that captures the segment ray, which is what lets
 * reflective cubes see the incoming direction.
 */
public final class GlacierLaserAdapter extends RedirectionCubeEntity {
    private final Entity target;
    private Vector3d rayStart;
    private Vector3d rayEnd;
    private Vector3d hitPoint;
    private Vector3d outgoing;

    @SuppressWarnings("unchecked")
    GlacierLaserAdapter(Entity target) {
        super((EntityType<RedirectionCubeEntity>) (EntityType<?>) target.func_200600_R(), target.field_70170_p);
        this.target = target;
    }

    private Vector3d rayDirection() {
        return rayStart == null || rayEnd == null ? null
            : rayEnd.func_178788_d(rayStart).func_72432_b();
    }

    private Vector3d outgoing() {
        if (outgoing == null) {
            outgoing = GlacierLaser.direction(target, rayDirection(), hitPoint);
        }
        return outgoing;
    }

    @Override
    public Vector3d getRedirectDirection() {
        Vector3d direction = outgoing();
        if (direction != null) {
            GlacierLaser.touch(target);
            return direction;
        }
        return super.getRedirectDirection();
    }

    @Override
    public AxisAlignedBB func_174813_aQ() {
        AxisAlignedBB box = target instanceof PropAccess && ((PropAccess) target).sableprops$active()
            && ((PropAccess) target).sableprops$renderPose(1) != null
                ? PropGeometry.rayBox(target, ((PropAccess) target).sableprops$renderPose(1))
                : target.func_174813_aQ();
        return new SpyBox(this, box);
    }

    @Override
    public Vector3d func_213303_ch() {
        return target.func_213303_ch();
    }

    @Override
    public boolean func_70097_a(DamageSource source, float amount) {
        return target.func_70097_a(source, amount);
    }

    @Override
    public boolean func_70089_S() {
        return target.func_70089_S();
    }

    @Override
    public int func_145782_y() {
        return target.func_145782_y();
    }

    private static final class SpyBox extends AxisAlignedBB {
        private final GlacierLaserAdapter owner;
        private final AxisAlignedBB base;

        SpyBox(GlacierLaserAdapter owner, AxisAlignedBB base) {
            super(base.field_72340_a, base.field_72338_b, base.field_72339_c,
                base.field_72336_d, base.field_72337_e, base.field_72334_f);
            this.owner = owner;
            this.base = base;
        }

        @Override
        public Optional<Vector3d> func_216365_b(Vector3d from, Vector3d to) {
            Optional<Vector3d> hit = owner.target instanceof PropAccess
                && ((PropAccess) owner.target).sableprops$active()
                ? GlacierLaser.clip(owner.target, from, to)
                : base.func_216365_b(from, to);
            if (hit.isPresent()) {
                owner.rayStart = from;
                owner.rayEnd = to;
                owner.hitPoint = hit.get();
                owner.outgoing = null;
            }
            return hit;
        }

        @Override
        public Vector3d func_189972_c() {
            Vector3d out = owner.outgoing() == null ? null
                : GlacierLaser.output(owner.target, owner.outgoing(), owner.hitPoint);
            return out == null ? super.func_189972_c() : out;
        }
    }
}
