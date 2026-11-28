package dev.sableprops;

import java.util.Set;
import net.mcreator.portalmodmod.worldportal.WorldPortalGeometry;
import net.mcreator.portalmodmod.worldportal.WorldPortalPair;
import net.mcreator.portalmodmod.worldportal.WorldPortals;
import net.mcreator.portalmodmod.worldportal.WorldPortalTravel;
import net.minecraft.entity.Entity;
import net.portalmod.common.entities.TestElementEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

public final class WorldPropPortals {
    private WorldPropPortals() {}

    public static void holderCrossed(TestElementEntity entity, WorldPortalGeometry from, WorldPortalGeometry to) {
        if (!entity.field_70170_p.field_72995_K) {
            PropSimulation.holderCrossedWorldPortal(entity, route(entity.field_70170_p, from, to));
        }
    }

    static Route crossing(World world, Vector3d from, Vector3d to) {
        WorldPortalTravel.Crossing hit = WorldPortalTravel.nearestCrossing(WorldPortals.in(world), from, to);
        return hit == null ? null : new Route(hit.pair, hit.end, hit.exit());
    }

    static Route route(World world, WorldPortalGeometry from, WorldPortalGeometry to) {
        for (WorldPortalPair pair : WorldPortals.in(world)) {
            if (pair.isActive() && ((from == pair.primary && to == pair.secondary) || (from == pair.secondary && to == pair.primary))) {
                return new Route(pair, from, to);
            }
        }
        return null;
    }

    static Route aim(Entity holder, Vector3d reportedFeet) {
        Vector3d eye = holder.func_174824_e(1).func_72441_c(0, -0.4, 0);
        Vector3d tip = eye.func_178787_e(holder.func_70040_Z().func_186678_a(1.5));
        Route route = crossing(holder.field_70170_p, eye, tip);
        return route != null && route.point(tip).func_72436_e(reportedFeet) <= 0.7 * 0.7 ? route : null;
    }

    static void openings(World world, Vector3d center, Vector3d next, AxisAlignedBB hull, Route approach, Route lastExit,
        boolean loose, Set<BlockPos> openings) {
        double reach = 1 + Math.max(hull.func_216364_b(), Math.max(hull.func_216360_c(), hull.func_216362_d()))
            + center.func_72438_d(next);
        AxisAlignedBB nearBody = hull.func_216361_a(next.func_178788_d(center)).func_186662_g(0.75);
        for (WorldPortalPair pair : WorldPortals.in(world)) {
            if (!pair.isActive()) {
                continue;
            }
            addOpening(pair, pair.primary, center, next, nearBody, reach, approach, lastExit, loose, openings);
            addOpening(pair, pair.secondary, center, next, nearBody, reach, approach, lastExit, loose, openings);
        }
    }

    private static void addOpening(WorldPortalPair pair, WorldPortalGeometry end, Vector3d center, Vector3d next,
        AxisAlignedBB nearBody, double reach, Route approach, Route lastExit, boolean loose, Set<BlockPos> openings) {
        Vector3d local = end.toLocal(center);
        if (Math.abs(local.field_72449_c) > reach || !end.contains(local.field_72450_a, local.field_72448_b)) {
            return;
        }
        double side = local.field_72449_c < 0 ? -1 : 1;
        boolean leaving = lastExit != null && lastExit.to == end;
        boolean entering = (loose || approach != null && approach.from == end)
            && pair.enterableFrom(end, side) && (end.toLocal(next).field_72449_c - local.field_72449_c) * side <= 1e-5;
        if (!leaving && !entering) {
            return;
        }
        Vector3d normal = end.vec(end.normal);
        AxisAlignedBB backing = end.box().func_216361_a(normal.func_186678_a(-side * reach)).func_186662_g(0.51);
        if (!backing.func_72326_a(nearBody)) {
            return;
        }
        BlockPos.func_239581_a_(backing.func_191500_a(nearBody)).forEach(pos -> {
            Vector3d cell = end.toLocal(Vector3d.func_237489_a_(pos));
            if (Math.abs(cell.field_72450_a) < end.width / 2 + 0.499
                && Math.abs(cell.field_72448_b) < end.height / 2 + 0.499
                && -side * cell.field_72449_c > -0.499 && -side * cell.field_72449_c <= reach) {
                openings.add(pos.func_185334_h());
            }
        });
    }

    static final class Route {
        private final WorldPortalPair pair;
        private final WorldPortalGeometry from;
        private final WorldPortalGeometry to;

        private Route(WorldPortalPair pair, WorldPortalGeometry from, WorldPortalGeometry to) {
            this.pair = pair;
            this.from = from;
            this.to = to;
        }

        boolean active(World world) {
            return pair.isActive() && pair.other(from) == to && pair.other(to) == from && WorldPortals.in(world).contains(pair);
        }

        boolean same(Route other) {
            return other != null && other.from == from && other.to == to;
        }

        Route reverse() {
            return new Route(pair, to, from);
        }

        double hit(Vector3d start, Vector3d end) {
            return pair.enterableAlong(from, start, end) ? from.rayHit(start, end) : -1;
        }

        Vector3d point(Vector3d point) {
            return from.transformPoint(point, to);
        }

        Vector3d vector(Vector3d vector) {
            return from.transformVector(vector, to);
        }

        Vector3d destination(Vector3d center, Vector3d velocity) {
            Vector3d point = point(center);
            Vector3d normal = to.vec(to.normal);
            double side = Math.copySign(1, vector(velocity).func_72430_b(normal));
            double depth = to.toLocal(point).field_72449_c * side;
            return depth >= 0.01 ? point : point.func_178787_e(normal.func_186678_a(side * (0.01 - depth)));
        }

        Quaternion rotation() {
            return Rotations.fromAxes(vector(new Vector3d(1, 0, 0)), vector(new Vector3d(0, 1, 0)), vector(new Vector3d(0, 0, 1)));
        }

        boolean nearExit(Vector3d center) {
            Vector3d local = to.toLocal(center);
            return Math.abs(local.field_72449_c) < 1.25 && to.contains(local.field_72450_a, local.field_72448_b);
        }

        void announce(Entity entity) {
            WorldPortalTravel.announce(entity, pair, from);
        }
    }
}
