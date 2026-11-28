package dev.sableprops;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;

public final class CarryRouting {
    public static final double MAX_DISTANCE = 4.0;
    public static final double MAX_SEARCH_DISTANCE = MAX_DISTANCE + CarryMotion.MAX_EXTRA_RANGE;
    public static final int MAX_PORTALS = 8;
    static final double HOLD_DISTANCE = 1.5;

    private CarryRouting() {}

    public static Vector3d transformCenter(Vector3d center, List<PortalEntity> route) {
        Vec3 point = new Vec3(center);
        for (PortalEntity entry : route) {
            point = entry.teleportPoint(point);
        }
        return point.to3d();
    }

    public static double distance(Vector3d holder, Vector3d body, List<PortalEntity> route) {
        Vector3d unfolded = unfold(body, route);
        return unfolded == null ? Double.POSITIVE_INFINITY : holder.func_72438_d(unfolded);
    }

    static Vector3d unfold(Vector3d point, List<PortalEntity> route) {
        for (int i = route.size() - 1; i >= 0; i--) {
            PortalEntity exit = route.get(i).getOtherPortal().orElse(null);
            if (exit == null) {
                return null;
            }
            point = exit.teleportPoint(new Vec3(point)).to3d();
        }
        return point;
    }

    static double separatingSpeed(Vector3d eye, Vector3d body, Vector3d holderVelocity, Vector3d bodyVelocity,
        List<PortalEntity> route) {
        for (int i = route.size() - 1; i >= 0; i--) {
            PortalEntity exit = route.get(i).getOtherPortal().orElse(null);
            if (exit == null) {
                return 0;
            }
            body = exit.teleportPoint(new Vec3(body)).to3d();
            bodyVelocity = exit.teleportVector(new Vec3(bodyVelocity)).to3d();
        }
        return bodyVelocity.func_178788_d(holderVelocity).func_72430_b(body.func_178788_d(eye).func_72432_b());
    }

    static List<PortalEntity> routeToHeldBody(World world, Entity holder, Vector3d body, double halfHeight) {
        Vector3d eye = aimOrigin(holder, halfHeight);
        List<PortalEntity> route = trace(world, eye, eye.func_178787_e(holder.func_70040_Z().func_186678_a(MAX_SEARCH_DISTANCE)),
            portal -> true);
        int closest = 0;
        double shortest = eye.func_72438_d(body);
        for (int i = 1; i <= route.size(); i++) {
            double distance = distance(eye, body, route.subList(0, i));
            if (distance < shortest) {
                closest = i;
                shortest = distance;
            }
        }
        return route.subList(0, closest);
    }

    static Vector3d aimOrigin(Entity holder, double halfHeight) {
        return holder.func_174824_e(1).func_72441_c(0, halfHeight - 0.4, 0);
    }

    public static boolean directlyReachable(World world, Entity holder, Vector3d body) {
        Vector3d eye = holder.func_174824_e(1);
        return eye.func_72436_e(body) <= MAX_SEARCH_DISTANCE * MAX_SEARCH_DISTANCE
            && world.func_217299_a(new RayTraceContext(eye, body, RayTraceContext.BlockMode.COLLIDER,
                RayTraceContext.FluidMode.NONE, holder)).func_216346_c() == RayTraceResult.Type.MISS
            && trace(world, eye, body, portal -> true).isEmpty();
    }

    public static List<PortalEntity> trace(World world, Vector3d from, Vector3d to, Predicate<PortalEntity> filter) {
        List<PortalEntity> route = new ArrayList<>();
        for (int i = 0; i < MAX_PORTALS; i++) {
            PortalEntity entry = PropPortals.crossing(PortalEntity.getOpenPortals(world,
                new AxisAlignedBB(from, to).func_186662_g(0.08),
                portal -> PropPortals.linkedHere(world, portal) && filter.test(portal)), from, to);
            if (entry == null) {
                break;
            }
            route.add(entry);
            PortalEntity exit = entry.getOtherPortal().get();
            Vector3d contact = from.func_178787_e(to.func_178788_d(from).func_186678_a(PropPortals.planeFraction(entry, from, to)));
            from = PropPortals.keepInFront(exit, entry.teleportPoint(new Vec3(contact)).to3d());
            to = entry.teleportPoint(new Vec3(to)).to3d();
        }
        return route;
    }

    public static Vector3d throughHorizontalContact(World world, Vector3d start, Vector3d target, AxisAlignedBB grip,
        Predicate<PortalEntity> filter) {
        Vector3d look = target.func_178788_d(start).func_72432_b();
        AxisAlignedBB reach = grip.func_72314_b(0, grip.func_216360_c(), 0);
        for (PortalEntity portal : PortalEntity.getOpenPortals(world, reach,
            candidate -> PropPortals.linkedHere(world, candidate) && filter.test(candidate))) {
            Vector3d normal = PropPortals.normal(portal);
            if (Math.abs(normal.field_72448_b) < .95 || look.func_72430_b(normal) > -.45) {
                continue;
            }
            double depth = PropPortals.depth(portal, target);
            if (PropPortals.depth(portal, start) <= 0) {
                continue;
            }
            Vector3d contact = target.func_178788_d(normal.func_186678_a(depth));
            Vector3d up = portal.getSourceBasis().getY().to3d();
            Vector3d right = up.func_72431_c(normal);
            Vector3d center = grip.func_189972_c();
            Vector3d offset = center.func_178788_d(portal.func_213303_ch());
            double leading = depth - offset.func_72430_b(normal) + PortalFit.span(grip, normal) * .5;
            if (depth < leading
                && Math.abs(offset.func_72430_b(right)) + PortalFit.span(grip, right) * .5 <= .50
                && Math.abs(offset.func_72430_b(up)) + PortalFit.span(grip, up) * .5 <= 1
                && PropPortals.aligned(portal, contact)) {
                // Measure depth from first contact with the hull. Blend back to the ordinary aim behind the plane.
                double advance = Math.max(0, leading + Math.min(0, depth) * .5);
                if (advance > 0) {
                    return target.func_178788_d(normal.func_186678_a(advance));
                }
            }
        }
        return target;
    }

    static <T> List<T> between(List<T> bodyRoute, List<T> aimRoute, UnaryOperator<T> linked) {
        int common = 0;
        while (common < bodyRoute.size() && common < aimRoute.size() && bodyRoute.get(common).equals(aimRoute.get(common))) {
            common++;
        }
        List<T> path = new ArrayList<>();
        for (int i = bodyRoute.size() - 1; i >= common; i--) {
            path.add(linked.apply(bodyRoute.get(i)));
        }
        path.addAll(aimRoute.subList(common, aimRoute.size()));
        return path;
    }

    public static <T> boolean pullsBackThrough(List<T> previous, List<T> aimed, List<T> extended) {
        int size = aimed.size();
        return size < previous.size() && extended.size() > size
            && previous.subList(0, size).equals(aimed)
            && previous.subList(0, size + 1).equals(extended.subList(0, size + 1));
    }

    public static <T> void moveHolderThrough(List<T> route, T entry, T exit) {
        if (!route.isEmpty() && route.get(0).equals(entry)) {
            route.remove(0);
        } else {
            route.add(0, exit);
        }
    }

    static <T> void movePropThrough(List<T> route, T entry, T exit) {
        int last = route.size() - 1;
        if (last >= 0 && route.get(last).equals(exit)) {
            route.remove(last);
        } else {
            route.add(entry);
        }
    }
}
