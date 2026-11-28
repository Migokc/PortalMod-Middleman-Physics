package dev.sableprops;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/**
 * Bridges Glacier laser-interactive props into ApertureProps laser raycasts.
 * ApertureProps' emitter only recognises its own RedirectionCubeEntity, so
 * Glacier cubes get wrapped in an adapter that translates to their APIs.
 * Simulated props compute directions, surface points and clips against the
 * physics pose rather than Glacier's yaw-only model space.
 */
public final class GlacierLaser {
    private static final Class<?> REDIRECTION = type("net.portalmod.common.sorted.cube.glacier.RedirectionCube");
    private static final Class<?> REFLECTIVE = type("net.portalmod.common.sorted.cube.glacier.ReflectiveGlassCube");
    private static final Class<?> PASS_THROUGH = type("net.portalmod.common.sorted.cube.glacier.AbstractLaserPassThroughCube");
    private static final Class<?> COPY_CUBE = type("net.portalmod.common.sorted.cube.glacier.CopyCubeBase");

    private static final Method DIRECTION = method(REDIRECTION, "getLaserDirectionVector");
    private static final Method OUTPUT = method(REDIRECTION, "getLaserOutputPosition", Vector3d.class);
    private static final Method MARK_ACTIVE = method(REDIRECTION, "markActive");
    private static final Method REFLECT = method(REFLECTIVE, "reflectLaserDirection", Vector3d.class, Vector3d.class);
    private static final Method SURFACE = method(REFLECTIVE, "getLaserSurfaceStart", Vector3d.class, Vector3d.class);
    private static final Method MARK_PASSING = method(PASS_THROUGH, "markLaserPassingThrough");
    private static final Method COPIED_REDIRECTION = method(COPY_CUBE, "isCopiedRedirectionCubeProfile");
    private static final Method COPIED_REFLECTIVE = method(COPY_CUBE, "isCopiedReflectiveGlassCubeProfile");
    private static final Method COPY_DIRECTION = method(COPY_CUBE, "getLaserDirectionVector");
    private static final Method COPY_OUTPUT = method(COPY_CUBE, "getLaserOutputPosition", Vector3d.class);
    private static final Method COPY_REFLECT = method(COPY_CUBE, "reflectCopiedReflectiveGlassDirection", Vector3d.class, Vector3d.class);
    private static final Method COPY_SURFACE = method(COPY_CUBE, "getCopiedReflectiveGlassSurfaceStart", Vector3d.class, Vector3d.class);
    private static final Method COPY_MARK = method(COPY_CUBE, "markRedirectionCopyActive");

    private static final Class<?> REFLECTION_GEL = type("net.glacier.common.sorted.gel.ReflectionGelBlock");
    private static final Method COAT = method(type("net.moregels.common.coat.GelCoats"), "get", Entity.class);
    private static final Method COAT_IS = method(type("net.moregels.common.coat.CoatBehaviours"), "is",
        net.minecraft.block.Block.class, net.minecraft.util.ResourceLocation.class);
    private static final Method CONFIG_WHITELIST = method(type("net.glacier.GlacierConfig"),
        "isLaserReflectingWhitelisted", net.minecraft.util.ResourceLocation.class);
    private static final Method CONFIG_BLACKLIST = method(type("net.glacier.GlacierConfig"),
        "isLaserReflectingBlacklisted", net.minecraft.util.ResourceLocation.class);

    // Body-local front: the physics frame is yawed 180° vs entity facing
    // (Rotations.upright uses 180 - yaw), so the laser face is local -Z.
    private static final Vector3d FRONT = new Vector3d(0, 0, -1);

    private static final Map<Entity, GlacierLaserAdapter> ADAPTERS = new WeakHashMap<>();

    private GlacierLaser() {
    }

    public static boolean active() {
        return AddonSupport.loaded("glacier") && AddonSupport.apertureProps() && REDIRECTION != null;
    }

    /**
     * Glacier cubes become adapters so ApertureProps lasers can drive them.
     * Pass-through cubes are removed outright: they must be invisible to the
     * beam, otherwise ApertureProps' redirect targeting grabs them.
     */
    public static List<Entity> adapt(List<Entity> found) {
        if (!active()) {
            return found;
        }
        List<Entity> adapted = null;
        for (int i = 0; i < found.size(); i++) {
            Entity entity = found.get(i);
            int kind = kind(entity);
            if (kind == 0) {
                if (adapted != null) {
                    adapted.add(entity);
                }
                continue;
            }
            if (adapted == null) {
                adapted = new ArrayList<>(found.subList(0, i));
            }
            if (kind != 3) {
                adapted.add(ADAPTERS.computeIfAbsent(entity, GlacierLaserAdapter::new));
            }
        }
        return adapted == null ? found : adapted;
    }

    /** 0 = not a glacier laser cube, 1 = redirector, 2 = reflector, 3 = pass-through. */
    static int kind(Entity entity) {
        if (REDIRECTION != null && REDIRECTION.isInstance(entity)) {
            return 1;
        }
        if (REFLECTIVE != null && REFLECTIVE.isInstance(entity)) {
            return 2;
        }
        if (COPY_CUBE != null && COPY_CUBE.isInstance(entity)) {
            if (callBoolean(COPIED_REDIRECTION, entity)) {
                return 1;
            }
            if (callBoolean(COPIED_REFLECTIVE, entity)) {
                return 2;
            }
        }
        if (PASS_THROUGH != null && PASS_THROUGH.isInstance(entity)) {
            return 3;
        }
        if (reflectingCoat(entity)) {
            return 2;
        }
        return 0;
    }

    /** A prop whose coat is a reflecting gel acts like a reflective cube. */
    static boolean reflectingCoat(Entity entity) {
        Object gel = staticCall(COAT, entity);
        return gel instanceof net.minecraft.block.Block && isReflectionGel((net.minecraft.block.Block) gel);
    }

    /** Kind-2 entities that are not native reflective cubes — gel-coated props. */
    public static boolean isCoatedReflector(Entity entity) {
        return kind(entity) == 2 && REFLECTIVE != null && !REFLECTIVE.isInstance(entity)
            && (COPY_CUBE == null || !COPY_CUBE.isInstance(entity));
    }

    /**
     * Whether a block should mirror a laser, mirroring Glacier's
     * shouldLaserReflect: datapack/config blacklist wins, then whitelists,
     * then the reflection gel itself.
     */
    public static boolean shouldReflectBlock(World world, BlockPos pos) {
        if (world == null || pos == null) {
            return false;
        }
        return shouldReflectMaterial(world.func_180495_p(pos));
    }

    public static boolean shouldReflectMaterial(net.minecraft.block.BlockState state) {
        net.minecraft.block.Block block = state.func_177230_c();
        if (GlacierFields.reflects(state)) return true;
        if (block == null) {
            return false;
        }
        Object name = block.getRegistryName();
        if (callBool(CONFIG_BLACKLIST, name)
            || hasBlockTag(block, "glacier:laser_reflecting_blacklist")
            || hasBlockTag(block, "glacier:laser_reflecting/blacklist")) {
            return false;
        }
        if (isReflectionGel(block)) {
            return true;
        }
        return Boolean.TRUE.equals(callBool(CONFIG_WHITELIST, name))
            || hasBlockTag(block, "glacier:laser_reflecting_whitelist")
            || hasBlockTag(block, "glacier:laser_reflecting/whitelist");
    }

    /** The reflection behavior shared by Glacier and More Gels coatings. */
    public static boolean isReflectionGel(net.minecraft.block.Block block) {
        if (block == null) {
            return false;
        }
        if (REFLECTION_GEL != null && REFLECTION_GEL.isInstance(block)) {
            return true;
        }
        Object name = block.getRegistryName();
        return "glacier:reflection_gel".equals(String.valueOf(name))
            || callBool(COAT_IS, block, new net.minecraft.util.ResourceLocation("glacier", "reflection_gel"));
    }

    public static boolean sculptureReflects(Sculpture.Hit hit) {
        net.minecraft.block.Block coating = Sculpture.gelAt(hit);
        return coating != null && shouldReflectMaterial(coating.func_176223_P())
            || shouldReflectMaterial(hit.tile.displayMaterial(hit.square));
    }

    // Bind optical policy to this thread's ray hit. More Gels replaces world
    // state lookups, so their call sites cannot identify a painted square.
    private static final ThreadLocal<Sculpture.Hit> SCULPTURE_HIT = new ThreadLocal<>();

    public static void noteSculptureHit(net.minecraft.util.math.BlockRayTraceResult result) {
        if (result instanceof Sculpture.Hit) SCULPTURE_HIT.set((Sculpture.Hit) result);
        else SCULPTURE_HIT.remove();
    }

    /** The state at the last-sculpture-hit pos is reflective when that square carries reflection gel. */
    public static boolean sculptureHitReflects(net.minecraft.block.BlockState state) {
        Sculpture.Hit hit = SCULPTURE_HIT.get();
        return hit != null && state.func_177230_c() instanceof Sculpture && sculptureReflects(hit);
    }

    /**
     * Mirror a beam direction off the last sculpture hit's exact surface
     * normal, or return null when the hit was not a sculpture. Glacier's own
     * reflectDirection only knows the six cardinal faces, which misfires on
     * rotated sculpture surfaces and sends the beam into the body.
     */
    public static Vector3d sculptureReflection(Vector3d direction) {
        Sculpture.Hit hit = SCULPTURE_HIT.get();
        if (hit == null) {
            return null;
        }
        Vector3d normal = hit.worldNormal();
        return direction.func_178788_d(normal.func_186678_a(2 * direction.func_72430_b(normal)));
    }

    public static Vector3d sculptureReflectionStart(Vector3d point, Vector3d direction) {
        Sculpture.Hit hit = SCULPTURE_HIT.get();
        if (hit == null) return null;
        Vector3d normal = hit.worldNormal();
        if (direction.func_72430_b(normal) < 0) normal = normal.func_186678_a(-1);
        return point.func_178787_e(normal.func_186678_a(.005)).func_178787_e(direction.func_186678_a(.0025));
    }

    private static boolean hasBlockTag(net.minecraft.block.Block block, String id) {
        try {
            net.minecraft.tags.ITag<net.minecraft.block.Block> tag =
                net.minecraft.tags.BlockTags.func_199896_a().func_199910_a(new net.minecraft.util.ResourceLocation(id));
            return tag != null && tag.func_230235_a_(block);
        } catch (RuntimeException missing) {
            return false;
        }
    }

    private static boolean callBool(Method method, Object... args) {
        try {
            return method != null && Boolean.TRUE.equals(method.invoke(null, args));
        } catch (ReflectiveOperationException failed) {
            return false;
        }
    }

    public static PropPose pose(Entity entity) {
        return entity instanceof PropAccess && ((PropAccess) entity).sableprops$active()
            ? ((PropAccess) entity).sableprops$renderPose(1) : null;
    }

    /** The direction the laser should travel after interacting with the cube. */
    public static Vector3d direction(Entity target, Vector3d incoming, Vector3d hit) {
        PropPose pose = pose(target);
        switch (kind(target)) {
            case 1:
                if (pose != null) {
                    return PropGeometry.rotate(pose.rotation, FRONT);
                }
                Vector3d out = (Vector3d) call(DIRECTION, target);
                if (out == null && COPY_CUBE != null && COPY_CUBE.isInstance(target)) {
                    out = (Vector3d) call(COPY_DIRECTION, target);
                }
                return out == null ? incoming : out;
            case 2:
                if (pose != null && incoming != null && hit != null) {
                    return reflect(pose, target, incoming, hit);
                }
                Vector3d reflected = REFLECTIVE != null && REFLECTIVE.isInstance(target)
                    ? (Vector3d) call(REFLECT, target, incoming, hit)
                    : (Vector3d) call(COPY_REFLECT, target, incoming, hit);
                return reflected == null ? reflectVanilla(target, incoming, hit) : reflected;
            default:
                return incoming;
        }
    }

    /** Where the outgoing laser resumes from. */
    public static Vector3d output(Entity target, Vector3d outgoing, Vector3d hit) {
        PropPose pose = pose(target);
        if (pose != null && outgoing != null) {
            Vector3d n = direction_or(outgoing);
            if (kind(target) == 2) {
                return hit == null ? null : hit.func_178787_e(outgoing.func_72432_b().func_186678_a(0.002));
            }
            Vector3d surf = surface(pose, target, outgoing);
            // Nudge past the surface so the next segment does not re-clip the cube.
            return surf == null || n == null ? surf : surf.func_178787_e(n.func_186678_a(0.002));
        }
        switch (kind(target)) {
            case 1:
                Vector3d out = (Vector3d) call(OUTPUT, target, outgoing);
                if (out == null && COPY_CUBE != null && COPY_CUBE.isInstance(target)) {
                    out = (Vector3d) call(COPY_OUTPUT, target, outgoing);
                }
                return out;
            case 2:
                // Reflective surface start is the hit nudged along the beam,
                // matching ReflectiveGlassCube.getLaserSurfaceStart.
                if (hit != null) {
                    Vector3d n = direction_or(outgoing);
                    return n == null ? hit : hit.func_178787_e(n.func_186678_a(0.002));
                }
                return null;
            case 3:
                // Pass-through: resume just past the far face so the beam
                // continues as if the cube were not there.
                Vector3d n = direction_or(outgoing);
                if (n == null) {
                    return null;
                }
                AxisAlignedBB box = target.func_174813_aQ();
                Vector3d center = box.func_189972_c();
                double reach = (box.field_72336_d - box.field_72340_a)
                    + (box.field_72337_e - box.field_72338_b)
                    + (box.field_72334_f - box.field_72339_c) + 2;
                Vector3d exit = box.func_216365_b(center.func_178787_e(n.func_186678_a(reach)), center)
                    .orElse(center);
                return exit.func_178787_e(n.func_186678_a(0.002));
            default:
                return null;
        }
    }

    /** Clip a beam segment against the cube, physics-aware for simulated props. */
    public static Optional<Vector3d> clip(Entity target, Vector3d start, Vector3d end) {
        PropPose pose = pose(target);
        if (pose != null) {
            return PropGeometry.clip(PropGeometry.localBox(target), PropGeometry.pivot(target, pose),
                pose.rotation, start, end);
        }
        return target.func_174813_aQ().func_216365_b(start, end);
    }

    public static void touch(Entity target) {
        switch (kind(target)) {
            case 1:
                if (REDIRECTION.isInstance(target)) {
                    call(MARK_ACTIVE, target);
                } else {
                    call(COPY_MARK, target);
                }
                break;
            case 3:
                call(MARK_PASSING, target);
                break;
            default:
                break;
        }
    }

    /** The cube's laser-facing direction in world space for a simulated prop. */
    public static Vector3d physicsFront(Entity target, PropPose pose) {
        return PropGeometry.rotate(pose.rotation, FRONT);
    }

    /** Surface point of the oriented prop box along a direction. */
    public static Vector3d surface(PropPose pose, Entity target, Vector3d direction) {
        Vector3d dir = direction_or(direction);
        if (dir == null) {
            return null;
        }
        AxisAlignedBB local = PropGeometry.localBox(target);
        Vector3d pivot = PropGeometry.pivot(target, pose);
        double reach = local.func_216364_b() + local.func_216360_c() + local.func_216362_d() + 2;
        return PropGeometry.clip(local, pivot, pose.rotation,
            pivot.func_178787_e(dir.func_186678_a(reach)), pivot).orElse(null);
    }

    /** Mirror reflection across the prop's nearest oriented face normal. */
    public static Vector3d reflect(PropPose pose, Entity target, Vector3d incoming, Vector3d hit) {
        Quaternion inverse = new Quaternion(-pose.rotation.func_195889_a(), -pose.rotation.func_195891_b(),
            -pose.rotation.func_195893_c(), pose.rotation.func_195894_d());
        AxisAlignedBB local = PropGeometry.localBox(target);
        Vector3d pivot = PropGeometry.pivot(target, pose);
        Vector3d point = PropGeometry.rotate(inverse, hit.func_178788_d(pivot)).func_178788_d(local.func_189972_c());
        Vector3d dir = PropGeometry.rotate(inverse, incoming.func_72432_b());
        double hx = local.func_216364_b() * .5, hy = local.func_216360_c() * .5, hz = local.func_216362_d() * .5;
        double dx = Math.abs(Math.abs(point.field_72450_a) - hx);
        double dy = Math.abs(Math.abs(point.field_72448_b) - hy);
        double dz = Math.abs(Math.abs(point.field_72449_c) - hz);
        Vector3d normal;
        if (dx <= dy && dx <= dz) {
            normal = new Vector3d(Math.signum(point.field_72450_a), 0, 0);
        } else if (dy <= dz) {
            normal = new Vector3d(0, Math.signum(point.field_72448_b), 0);
        } else {
            normal = new Vector3d(0, 0, Math.signum(point.field_72449_c));
        }
        Vector3d reflected = dir.func_178788_d(normal.func_186678_a(2 * dir.func_72430_b(normal)));
        return PropGeometry.rotate(pose.rotation, reflected).func_72432_b();
    }

    /** Axis-aligned nearest-face reflection for coated props without a physics pose. */
    private static Vector3d reflectVanilla(Entity target, Vector3d incoming, Vector3d hit) {
        AxisAlignedBB box = target.func_174813_aQ();
        if (box == null || incoming == null) {
            return incoming;
        }
        Vector3d rel = (hit == null ? target.func_213303_ch() : hit).func_178788_d(box.func_189972_c());
        double hx = (box.field_72336_d - box.field_72340_a) * .5;
        double hy = (box.field_72337_e - box.field_72338_b) * .5;
        double hz = (box.field_72334_f - box.field_72339_c) * .5;
        double dx = Math.abs(Math.abs(rel.field_72450_a) - hx);
        double dy = Math.abs(Math.abs(rel.field_72448_b) - hy);
        double dz = Math.abs(Math.abs(rel.field_72449_c) - hz);
        Vector3d normal;
        if (dx <= dy && dx <= dz) {
            normal = new Vector3d(Math.signum(rel.field_72450_a), 0, 0);
        } else if (dy <= dz) {
            normal = new Vector3d(0, Math.signum(rel.field_72448_b), 0);
        } else {
            normal = new Vector3d(0, 0, Math.signum(rel.field_72449_c));
        }
        Vector3d dir = incoming.func_72432_b();
        return dir.func_178788_d(normal.func_186678_a(2 * dir.func_72430_b(normal)));
    }

    private static Vector3d direction_or(Vector3d direction) {
        return direction == null || direction.func_189985_c() < 1e-6 ? null : direction.func_72432_b();
    }

    // TODO remove debug logging once laser compat is verified in-game.
    // Hot-path messages (every raycast) stay behind -Dsableprops.laserdebug;
    // println on the server thread can stall an integrated server when the
    // console pipe backs up, which also breaks hosted connections.
    private static final boolean DEBUG = Boolean.getBoolean("sableprops.laserdebug");
    private static volatile long debugRareAt;

    public static void debug(String message) {
        if (DEBUG) {
            System.out.println("[SablePropsLaser] " + message);
        }
    }

    public static void debugRare(String message) {
        long now = System.currentTimeMillis();
        if (now - debugRareAt < 2000) {
            return;
        }
        debugRareAt = now;
        System.out.println("[SablePropsLaser] " + message);
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException missing) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name, Class<?>... args) {
        try {
            return owner == null ? null : owner.getMethod(name, args);
        } catch (ReflectiveOperationException missing) {
            return null;
        }
    }

    private static Object call(Method method, Entity entity, Object... args) {
        try {
            return method == null ? null : method.invoke(entity, args);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }

    private static Object staticCall(Method method, Object... args) {
        try {
            return method == null ? null : method.invoke(null, args);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }

    private static boolean callBoolean(Method method, Entity entity) {
        Object value = call(method, entity);
        return value instanceof Boolean && (Boolean) value;
    }
}
