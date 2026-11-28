package dev.sableprops;

import java.util.List;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.portalmod.common.sorted.cube.Cube;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.core.init.ParticleInit;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.util.ModUtil;

final class TurretBurst {
    static final int DURATION = 3 * (int) NativeSpace.TICKS_PER_SECOND;
    private static final double CONE_COSINE = TurretAim.VIEW_COSINE + 0.02;
    private static final ResourceLocation DEFECTIVE = new ResourceLocation("portalmodadditions", "defective_turret");
    private static final ResourceLocation INCENDIARY = new ResourceLocation("glacier", "incendiary_turret");

    private TurretBurst() {}

    static Vector3d direction(Quaternion rotation, Random random) {
        double forward = CONE_COSINE + random.nextDouble() * (1 - CONE_COSINE);
        double radius = Math.sqrt(1 - forward * forward);
        double roll = random.nextDouble() * (2 * Math.PI);
        return PropGeometry.rotate(rotation, new Vector3d(Math.cos(roll) * radius, Math.sin(roll) * radius, -forward))
            .func_72432_b();
    }

    static void fire(ServerWorld world, TurretEntity turret, Vector3d muzzle, Vector3d direction, int elapsed) {
        ResourceLocation type = turret.func_200600_R().getRegistryName();
        boolean armed = turret.canShoot() && !DEFECTIVE.equals(type);
        if (elapsed % 4 == 0) {
            turret.func_184185_a(armed ? SoundInit.TURRET_FIRE.get() : SoundInit.TURRET_FIRE_FAIL.get(), 4.5F,
                ModUtil.randomSlightSoundPitch());
        }
        if (!armed || turret.viewDistance <= 0) {
            return;
        }
        if (!turret.getInfiniteAmmo()) {
            turret.setAmmo(turret.getAmmo() - 1);
        }
        Vector3d limit = muzzle.func_178787_e(direction.func_186678_a(turret.viewDistance));
        List<TurretPortalSight.Segment> segments = TurretPortalSight.trace(turret, muzzle, limit);
        Entity hit = null;
        Vector3d impactDirection = direction;
        double distance = muzzle.func_72436_e(segments.get(0).to);
        for (TurretPortalSight.Segment segment : segments) {
            double nearest = segment.from.func_72436_e(segment.to);
            for (Entity candidate : world.func_72839_b(turret, new AxisAlignedBB(segment.from, segment.to).func_186662_g(0.1))) {
                boolean target = candidate instanceof LivingEntity && TurretEntity.TARGETS.test((LivingEntity) candidate);
                if (!target && !(candidate instanceof Cube) && !PhysicsProps.active(candidate)) {
                    continue;
                }
                PropPose pose = PhysicsProps.active(candidate) ? ((PropAccess) candidate).sableprops$renderPose(1) : null;
                AxisAlignedBB box = pose == null ? candidate.func_174813_aQ() : PropGeometry.rayBox(candidate, pose);
                Vector3d point = box.func_216365_b(segment.from, segment.to).orElse(null);
                if (point != null && segment.from.func_72436_e(point) < nearest) {
                    nearest = segment.from.func_72436_e(point);
                    hit = candidate;
                }
            }
            if (hit != null) {
                if (segment == segments.get(0)) {
                    distance = nearest;
                }
                impactDirection = segment.to.func_178788_d(segment.from).func_72432_b();
                break;
            }
        }
        if (hit instanceof LivingEntity && TurretEntity.TARGETS.test((LivingEntity) hit)) {
            LivingEntity target = (LivingEntity) hit;
            if (!target.func_184585_cz()) {
                target.field_70172_ad = 0;
                if (target.func_70097_a(TurretEntity.damageSource(turret), TurretEntity.BULLET_DAMAGE)) {
                    if (INCENDIARY.equals(type)) {
                        target.func_70015_d(3);
                    }
                    target.func_233627_a_(TurretEntity.BULLET_KNOCKBACK, -impactDirection.field_72450_a, -impactDirection.field_72449_c);
                }
            }
        } else if (hit != null) {
            hit.func_184185_a(SoundInit.CUBE_HIT.get(), 0.75F, ModUtil.randomSoundPitch());
        }
        world.func_195598_a(ParticleInit.TURRET_SPARK.get(), muzzle.field_72450_a, muzzle.field_72448_b, muzzle.field_72449_c,
            1, 0, 0, 0, 0);
        double visible = Math.min(3, Math.sqrt(distance));
        for (double length = 0.5; length < visible; length += 0.75) {
            Vector3d point = muzzle.func_178787_e(direction.func_186678_a(length));
            world.func_195598_a(ParticleTypes.field_197614_g, point.field_72450_a, point.field_72448_b, point.field_72449_c,
                1, 0, 0, 0, 0);
        }
    }
}
