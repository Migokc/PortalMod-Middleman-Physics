package dev.sableprops;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPredicate;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.turret.HitType;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;

public final class TurretPortalSight {
    private static final double PORTAL_SURFACE_MARGIN = .015;

    private TurretPortalSight() {}

    public static List<Segment> trace(TurretEntity turret, Vector3d from, Vector3d target) {
        List<Segment> segments = new ArrayList<>();
        PortalEntity skip = null;
        for (int traversed = 0; traversed <= CarryRouting.MAX_PORTALS; traversed++) {
            Vector3d direction = target.func_178788_d(from).func_72432_b();
            PropPortals.BeamEntry traversal = traversed == CarryRouting.MAX_PORTALS ? null
                : PropPortals.beamEntry(turret.field_70170_p, from, target, skip);
            if (traversal == null || !PropPortals.linkedHere(turret.field_70170_p, traversal.portal)) {
                Pair<HitType, Vector3d> hit = turret.traceAsFarAsPossible(from, target);
                segments.add(new Segment(from, hit.getSecond(), hit.getFirst()));
                break;
            }
            PortalEntity entry = traversal.portal;
            Vector3d surface = traversal.point;
            Vector3d before = surface.func_178788_d(direction.func_186678_a(PORTAL_SURFACE_MARGIN));
            Pair<HitType, Vector3d> hit = from.func_72438_d(surface) <= PORTAL_SURFACE_MARGIN
                ? Pair.of(HitType.CLEAR, surface) : turret.traceAsFarAsPossible(from, before);
            if (hit.getFirst() == HitType.SOLID || hit.getFirst() == HitType.TRANSPARENT) {
                segments.add(new Segment(from, hit.getSecond(), hit.getFirst()));
                break;
            }
            segments.add(new Segment(from, surface, hit.getFirst()));
            skip = entry.getOtherPortal().get();
            from = PropPortals.beamExit(entry, skip, surface);
            target = entry.teleportPoint(new Vec3(target)).to3d();
        }
        return segments;
    }

    public static Aim aim(TurretEntity turret, Vector3d from, Vector3d forward, Vector3d target) {
        return aim(turret, from, forward, target, nearbyEntrances(turret, from, forward));
    }

    private static Aim aim(TurretEntity turret, Vector3d from, Vector3d forward, Vector3d target, List<PortalEntity> entrances) {
        Aim best = checkedAim(turret, from, forward, target, target, false);
        for (PortalEntity entry : entrances) {
            PortalEntity exit = entry.getOtherPortal().get();
            if (PropPortals.depth(exit, target) <= 0) {
                continue;
            }
            Vector3d apparent = exit.teleportPoint(new Vec3(target)).to3d();
            Aim through = checkedAim(turret, from, forward, target, apparent, true);
            if (through != null && (best == null || through.betterThan(best))) {
                best = through;
            }
        }
        return best;
    }

    private static Aim checkedAim(TurretEntity turret, Vector3d from, Vector3d forward, Vector3d target, Vector3d apparent,
        boolean viaPortal) {
        if (!TurretAim.inView(from, forward, apparent, turret.viewDistance)) {
            return null;
        }
        List<Segment> segments = trace(turret, from, apparent);
        Segment last = segments.get(segments.size() - 1);
        if (viaPortal != (segments.size() > 1) || last.hit == HitType.SOLID
            || last.hit != HitType.TRANSPARENT && last.to.func_72436_e(target) > .001) {
            return null;
        }
        return new Aim(apparent, last.hit, from.func_72436_e(apparent), segments);
    }

    public static LivingEntity acquire(TurretEntity turret, Vector3d from, Vector3d forward) {
        if (turret.viewDistance <= 0) {
            return null;
        }
        double range = turret.viewDistance;
        List<PortalEntity> entrances = nearbyEntrances(turret, from, forward);
        Set<LivingEntity> candidates = new HashSet<>(nearbyTargets(turret, from, range));
        for (PortalEntity portal : entrances) {
            PortalEntity exit = portal.getOtherPortal().get();
            candidates.addAll(nearbyTargets(turret, exit.func_213303_ch(), range));
        }
        LivingEntity target = null;
        Aim best = null;
        for (LivingEntity candidate : candidates) {
            Aim path = aim(turret, from, forward, TurretAim.target(candidate), entrances);
            if (path != null && (best == null || path.betterThan(best))) {
                target = candidate;
                best = path;
            }
        }
        return target;
    }

    private static List<LivingEntity> nearbyTargets(TurretEntity turret, Vector3d point, double range) {
        return turret.field_70170_p.func_217374_a(LivingEntity.class, new EntityPredicate().func_221014_c().func_221012_a(entity ->
            TurretEntity.TARGETS.test(entity) && !turret.func_184191_r(entity)), turret,
            new AxisAlignedBB(point, point).func_186662_g(range));
    }

    private static List<PortalEntity> nearbyEntrances(TurretEntity turret, Vector3d from, Vector3d forward) {
        double range = turret.viewDistance;
        if (range <= 0) {
            return Collections.emptyList();
        }
        return PortalEntity.getOpenPortals(turret.field_70170_p, new AxisAlignedBB(from, from).func_186662_g(range),
            portal -> PropPortals.linkedHere(turret.field_70170_p, portal) && PropPortals.depth(portal, from) > 0
                && portal.func_213303_ch().func_178788_d(from).func_72430_b(forward) > -1.2);
    }

    public static Entity blockingProp(TurretEntity turret, Segment segment) {
        Entity closest = null;
        double distance = segment.from.func_72436_e(segment.to);
        for (Entity candidate : turret.field_70170_p.func_72839_b(turret,
            new AxisAlignedBB(segment.from, segment.to).func_186662_g(1))) {
            if (!PhysicsProps.active(candidate) && !(candidate instanceof net.portalmod.common.sorted.cube.Cube)) {
                continue;
            }
            PropPose pose = PhysicsProps.active(candidate) ? ((PropAccess) candidate).sableprops$renderPose(1) : null;
            Vector3d hit = (pose == null ? candidate.func_174813_aQ().func_216365_b(segment.from, segment.to)
                : PropGeometry.clip(PropGeometry.localBox(candidate), PropGeometry.pivot(candidate, pose), pose.rotation,
                    segment.from, segment.to)).orElse(null);
            if (hit != null && segment.from.func_72436_e(hit) < distance) {
                distance = segment.from.func_72436_e(hit);
                closest = candidate;
            }
        }
        return closest;
    }

    public static final class Segment {
        public final Vector3d from;
        public final Vector3d to;
        public final HitType hit;

        private Segment(Vector3d from, Vector3d to, HitType hit) {
            this.from = from;
            this.to = to;
            this.hit = hit;
        }
    }

    public static final class Aim {
        public final Vector3d apparent;
        public final HitType hit;
        public final List<Segment> segments;
        private final double distance;

        private Aim(Vector3d apparent, HitType hit, double distance, List<Segment> segments) {
            this.apparent = apparent;
            this.hit = hit;
            this.distance = distance;
            this.segments = segments;
        }

        private boolean betterThan(Aim other) {
            return (hit == HitType.TRANSPARENT) == (other.hit == HitType.TRANSPARENT)
                ? distance < other.distance : hit != HitType.TRANSPARENT;
        }
    }
}
