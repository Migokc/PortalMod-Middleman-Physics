package dev.sableprops;

import java.util.Optional;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.lex.apertureprops.entity.RedirectionCubeEntity;
import org.lex.apertureprops.registry.ModEntities;

/**
 * Unspawned RedirectionCubeEntity standing in for a reflection-gel block face.
 * ApertureProps' emitter only reflects when the segment picks a redirect
 * entity, so a gel-coated block hit is presented as one: its spy box clips the
 * beam just before the block hit point, captures the incoming ray, and the
 * redirect direction is the mirror reflection across the hit face.
 */
public final class ReflectionGelAdapter extends RedirectionCubeEntity {
    private static final double HALF = 0.05;

    private final Vector3d hitPoint;
    private final Vector3d normal;
    private Vector3d rayStart;
    private Vector3d rayEnd;

    public ReflectionGelAdapter(World world, Vector3d hitPoint, Direction normal) {
        this(world, hitPoint, Vector3d.func_237491_b_(normal.func_176730_m()));
    }

    public ReflectionGelAdapter(World world, Vector3d hitPoint, Vector3d normal) {
        super(ModEntities.REDIRECTION_CUBE.get(), world);
        this.hitPoint = hitPoint;
        this.normal = normal.func_72432_b();
        func_70107_b(hitPoint.field_72450_a, hitPoint.field_72448_b, hitPoint.field_72449_c);
    }

    private Vector3d reflected() {
        if (rayStart == null || rayEnd == null) {
            return null;
        }
        Vector3d dir = rayEnd.func_178788_d(rayStart).func_72432_b();
        Vector3d n = normal;
        double dot = dir.func_72430_b(n);
        if (dot >= 0) {
            n = n.func_186678_a(-1);
        }
        return dir.func_178788_d(n.func_186678_a(2 * dir.func_72430_b(n)));
    }

    @Override
    public Vector3d getRedirectDirection() {
        Vector3d reflected = reflected();
        GlacierLaser.debug("gel adapter redirect reflected=" + reflected);
        return reflected == null ? super.getRedirectDirection() : reflected;
    }

    @Override
    public AxisAlignedBB func_174813_aQ() {
        return new SpyBox(this, new AxisAlignedBB(
            hitPoint.field_72450_a - HALF, hitPoint.field_72448_b - HALF, hitPoint.field_72449_c - HALF,
            hitPoint.field_72450_a + HALF, hitPoint.field_72448_b + HALF, hitPoint.field_72449_c + HALF));
    }

    @Override
    public boolean func_70097_a(net.minecraft.util.DamageSource source, float amount) {
        return false;
    }

    private static final class SpyBox extends AxisAlignedBB {
        private final ReflectionGelAdapter owner;

        SpyBox(ReflectionGelAdapter owner, AxisAlignedBB base) {
            super(base.field_72340_a, base.field_72338_b, base.field_72339_c,
                base.field_72336_d, base.field_72337_e, base.field_72334_f);
            this.owner = owner;
        }

        @Override
        public Optional<Vector3d> func_216365_b(Vector3d from, Vector3d to) {
            Optional<Vector3d> hit = super.func_216365_b(from, to);
            if (hit.isPresent()) {
                owner.rayStart = from;
                owner.rayEnd = to;
            }
            return hit;
        }

        @Override
        public Vector3d func_189972_c() {
            // Restart clear of the block face: off the plane by the normal and
            // outside the spy box along the reflected ray, so the next segment
            // neither re-hits the gel block nor re-clips this adapter.
            Vector3d reflected = owner.reflected();
            Vector3d dir = reflected == null
                ? owner.normal
                : reflected.func_72432_b();
            Vector3d n = owner.normal;
            return owner.hitPoint
                .func_178787_e(n.func_186678_a(0.03))
                .func_178787_e(dir.func_186678_a(HALF + 0.01));
        }
    }
}
