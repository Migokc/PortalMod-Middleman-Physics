package dev.sableprops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

/** One controller for a complete Entity.move, including its vanilla step attempt. */
public final class SculptureCollision {
    static final double SKIN = 1e-5;
    static final double MIN_WALK_UP = Math.cos(Math.toRadians(80));
    private static final double EPSILON = 1e-9;
    private static final ThreadLocal<Boolean> WORLD_ONLY = new ThreadLocal<>();

    private SculptureCollision() {}

    public static boolean active() {
        return Boolean.TRUE.equals(WORLD_ONLY.get());
    }

    public static boolean withoutSculptureShapes(BooleanSupplier query) {
        Boolean previous = WORLD_ONLY.get();
        WORLD_ONLY.set(true);
        try {
            return query.getAsBoolean();
        } finally {
            if (previous == null) {
                WORLD_ONLY.remove();
            } else {
                WORLD_ONLY.set(previous);
            }
        }
    }

    public static Result move(Entity entity, Vector3d requested, Function<Vector3d, Vector3d> vanilla) {
        if (active() || PhysicsProps.active(entity) || entity.field_70145_X) {
            return null;
        }
        AxisAlignedBB body = entity.func_174813_aQ();
        double stepHeight = SculptureStepHeight.of(entity);
        List<PanelFrame> frames = PanelMotion.sculptureFrames(entity.field_70170_p, entity,
            body.func_216361_a(requested).func_186662_g(.001),
            body.func_186662_g(requested.func_72433_c() + Math.max(.65, stepHeight + SKIN)));
        if (frames.isEmpty()) {
            return null;
        }
        List<SculptureHull> hulls = new ArrayList<>(frames.size());
        for (PanelFrame frame : frames) {
            hulls.add(frame.hull());
        }
        Result result = reconcile(hulls, body, requested, entity instanceof LivingEntity || entity instanceof net.minecraft.entity.item.ItemEntity, entity.func_233570_aj_(),
            stepHeight, vanilla);
        result.unresolvedOverlap = overlaps(hulls, result.bounds, .0001);
        return result;
    }

    public static Vector3d crouchEdge(Entity entity, Vector3d requested, Vector3d vanilla) {
        AxisAlignedBB body = entity.func_174813_aQ();
        double depth = SculptureStepHeight.of(entity);
        List<PanelFrame> frames = PanelMotion.sculptureFrames(entity.field_70170_p, entity,
            body.func_216361_a(requested), body.func_216361_a(requested).func_186662_g(Math.max(.65, depth)));
        boolean supported = false;
        for (PanelFrame frame : frames) {
            supported |= Double.isFinite(frame.hull().support(body, body.field_72338_b - depth,
                body.field_72338_b + SKIN * 2, MIN_WALK_UP));
        }
        if (!supported) return vanilla;
        AxisAlignedBB probe = body.func_72317_d(0, -depth, 0);
        Vector3d closest = vanilla;
        double distance = vanilla.func_72436_e(requested);
        for (PanelFrame frame : frames) {
            SculptureHull hull = frame.hull();
            if (hull.overlaps(probe.func_191194_a(requested.func_216372_d(1, 0, 1)), SKIN)) return requested;
            Vector3d candidate = hull.clipHorizontal(probe, requested);
            if (candidate != null && candidate.func_72436_e(requested) < distance) {
                closest = candidate;
                distance = candidate.func_72436_e(requested);
            }
        }
        return closest;
    }

    static Result reconcile(List<SculptureHull> hulls, AxisAlignedBB body, Vector3d requested, boolean walking,
        boolean wasGrounded, Function<Vector3d, Vector3d> vanilla) {
        return reconcile(hulls, body, requested, walking, wasGrounded, .6, vanilla);
    }

    static Result reconcile(List<SculptureHull> hulls, AxisAlignedBB body, Vector3d requested, boolean walking,
        boolean wasGrounded, double stepHeight, Function<Vector3d, Vector3d> vanilla) {
        Result contact = solve(hulls, body, requested, walking);
        if (walking && requested.field_72448_b <= .12 && (wasGrounded || contact.grounded || overlaps(hulls, body, 1e-7))) {
            contact = step(hulls, body, requested, contact, Math.max(0, stepHeight));
        }
        if (walking && wasGrounded && requested.field_72448_b <= .12) {
            AxisAlignedBB destination = body.func_191194_a(contact.motion);
            double drop = Math.min(Math.max(0, stepHeight), .12 + Math.hypot(requested.field_72450_a, requested.field_72449_c) * 3);
            double floor = support(hulls, destination, destination.field_72338_b - drop, destination.field_72338_b + SKIN * 2, MIN_WALK_UP);
            if (Double.isFinite(floor) && floor < destination.field_72338_b - SKIN * 2) {
                contact = contact.withMotion(body, contact.motion.func_72441_c(0, floor + SKIN - destination.field_72338_b, 0));
            }
        }
        WORLD_ONLY.set(true);
        try {
            Vector3d candidate = contact.motion;
            List<Vector3d> wallNormals=new ArrayList<>(contact.wallNormals);
            boolean worldX = false, worldZ = false, worldGround = false, worldVertical = false;
            for (int pass = 0; pass < 3; pass++) {
                // The complete vanilla path includes ordinary-block step attempts.
                Vector3d allowed = vanilla.apply(candidate);
                worldX |= Math.abs(allowed.field_72450_a - candidate.field_72450_a) > EPSILON;
                worldZ |= Math.abs(allowed.field_72449_c - candidate.field_72449_c) > EPSILON;
                boolean changedY = Math.abs(allowed.field_72448_b - candidate.field_72448_b) > EPSILON;
                worldVertical |= changedY;
                worldGround |= changedY && candidate.field_72448_b < 0;
                Result checked = solve(hulls, body, allowed, walking);
                if (contact.stepped) {
                    checked = step(hulls, body, allowed, checked, Math.max(0, stepHeight));
                }
                wallNormals.addAll(checked.wallNormals);
                contact.wallX |= checked.wallX;
                contact.wallZ |= checked.wallZ;
                contact.vertical |= checked.vertical;
                if (checked.motion.func_72436_e(allowed) < 1e-18) {
                    candidate = allowed;
                    break;
                }
                candidate = checked.motion;
            }
            Vector3d worldCheck = vanilla.apply(candidate);
            if (worldCheck.func_72436_e(candidate) > 1e-18) {
                // A floor and a low real ceiling can demand incompatible vertical
                // corrections. Find the furthest path satisfying both constraints.
                double from = 0, to = 1;
                Vector3d accepted = feasible(hulls, body, new Vector3d(0, requested.field_72448_b, 0), walking, vanilla);
                if (accepted == null) {
                    accepted = Vector3d.field_186680_a;
                }
                for (int step = 0; step < 18; step++) {
                    double fraction = (from + to) * .5;
                    Vector3d trial = new Vector3d(requested.field_72450_a * fraction, requested.field_72448_b,
                        requested.field_72449_c * fraction);
                    Vector3d allowed = feasible(hulls, body, trial, walking, vanilla);
                    if (allowed == null) {
                        to = fraction;
                    } else {
                        from = fraction;
                        accepted = allowed;
                    }
                }
                candidate = accepted;
                worldX |= Math.abs(candidate.field_72450_a - requested.field_72450_a) > EPSILON;
                worldZ |= Math.abs(candidate.field_72449_c - requested.field_72449_c) > EPSILON;
                worldVertical = true;
            }
            contact.wallX |= worldX;
            contact.wallZ |= worldZ;
            contact.vertical |= worldVertical;
            if (!contact.wallX && Math.abs(candidate.field_72450_a - requested.field_72450_a) < EPSILON) {
                candidate = new Vector3d(requested.field_72450_a, candidate.field_72448_b, candidate.field_72449_c);
            }
            if (!contact.wallZ && Math.abs(candidate.field_72449_c - requested.field_72449_c) < EPSILON) {
                candidate = new Vector3d(candidate.field_72450_a, candidate.field_72448_b, requested.field_72449_c);
            }
            // Vanilla landing callbacks compare Y exactly. Splitting a move at
            // a wall can round an otherwise unchanged vertical displacement.
            if (Math.abs(candidate.field_72448_b - requested.field_72448_b) < EPSILON) {
                candidate = new Vector3d(candidate.field_72450_a, requested.field_72448_b, candidate.field_72449_c);
            }
            AxisAlignedBB end = body.func_191194_a(candidate);
            double floor = support(hulls, end, end.field_72338_b - .002, end.field_72338_b + SKIN * 2, MIN_WALK_UP);
            boolean grounded = worldGround || Double.isFinite(floor) && Math.abs(floor - end.field_72338_b) < .002;
            Result result=new Result(candidate, contact.wallX, contact.wallZ, contact.vertical || grounded, grounded, end);
            result.wallNormals=wallNormals;
            result.worldWallX=worldX;result.worldWallZ=worldZ;result.worldVertical=worldVertical;
            return result;
        } finally {
            WORLD_ONLY.remove();
        }
    }

    private static boolean overlaps(List<SculptureHull> hulls, AxisAlignedBB body, double tolerance) {
        for (SculptureHull hull : hulls) {
            if (hull.overlaps(body, tolerance)) {
                return true;
            }
        }
        return false;
    }

    private static Result step(List<SculptureHull> hulls, AxisAlignedBB body, Vector3d requested, Result blocked, double height) {
        boolean overlapping = false;
        for (SculptureHull hull : hulls) {
            overlapping |= hull.overlaps(body, 1e-7);
        }
        if (height <= 0 || !overlapping && !blocked.wallX && !blocked.wallZ) {
            return blocked;
        }
        // Vanilla's step attempt never sees the removed Sculpture shapes. Perform
        // the same up-across-down path against the exact hull before world clipping.
        Vector3d up = verticalClip(hulls, body, height + SKIN);
        if (up.field_72448_b <= 0) {
            return blocked;
        }
        AxisAlignedBB raised = body.func_191194_a(up);
        for (SculptureHull hull : hulls) {
            if (hull.overlaps(raised, 1e-7)) {
                return blocked;
            }
        }
        Vector3d across = solve(hulls, raised, new Vector3d(requested.field_72450_a, 0, requested.field_72449_c), false).motion;
        Vector3d down = verticalClip(hulls, raised.func_191194_a(across),
            requested.field_72448_b - up.field_72448_b - across.field_72448_b);
        Vector3d result = new Vector3d(across.field_72450_a, up.field_72448_b + across.field_72448_b + down.field_72448_b,
            across.field_72449_c);
        AxisAlignedBB end = body.func_191194_a(result);
        if (result.field_72448_b > height + SKIN * 2) {
            return blocked;
        }
        for (SculptureHull hull : hulls) {
            if (hull.overlaps(end, 1e-7)) {
                return blocked;
            }
        }
        double before = blocked.motion.field_72450_a * blocked.motion.field_72450_a
            + blocked.motion.field_72449_c * blocked.motion.field_72449_c;
        double after = result.field_72450_a * result.field_72450_a + result.field_72449_c * result.field_72449_c;
        if (after <= before + 1e-12 && !(overlapping && result.field_72448_b > 0)) {
            return blocked;
        }
        double floor = support(hulls, end, end.field_72338_b - .002, end.field_72338_b + SKIN * 2, MIN_WALK_UP);
        Result stepped = new Result(result, Math.abs(result.field_72450_a - requested.field_72450_a) > EPSILON,
            Math.abs(result.field_72449_c - requested.field_72449_c) > EPSILON, true, Double.isFinite(floor), end);
        stepped.stepped = true;
        return stepped;
    }

    private static Vector3d verticalClip(List<SculptureHull> hulls, AxisAlignedBB body, double amount) {
        Vector3d motion = new Vector3d(0, amount, 0);
        double time = 1;
        for (SculptureHull hull : hulls) {
            SculptureHull.Hit hit = hull.sweep(body, motion);
            if (hit != null) {
                double closing = Math.abs(motion.func_72430_b(hit.normal));
                time = Math.min(time, Math.max(0, hit.time - SKIN / Math.max(1e-12, closing)));
            }
        }
        return motion.func_186678_a(time);
    }

    private static Vector3d feasible(List<SculptureHull> hulls, AxisAlignedBB body, Vector3d request, boolean walking,
        Function<Vector3d, Vector3d> vanilla) {
        Vector3d clipped = solve(hulls, body, request, walking).motion;
        Vector3d allowed = vanilla.apply(clipped);
        return allowed.func_72436_e(clipped) < 1e-18 ? allowed : null;
    }

    public static Result contact(Entity entity) {
        if (!(entity instanceof SculptureContactAccess)) {
            return null;
        }
        Result result = ((SculptureContactAccess) entity).sableprops$contact();
        return result != null && result.bounds.func_189972_c().func_72436_e(entity.func_174813_aQ().func_189972_c()) < 1e-12 ? result : null;
    }

    public static Vector3d clipHeldVisual(Entity entity,PropPose pose,Vector3d from,Vector3d to) {
        Vector3d move=to.func_178788_d(from);
        if(move.func_189985_c()<1e-12) return to;
        AxisAlignedBB body=PropGeometry.worldBounds(PropGeometry.localBox(entity),from.func_72441_c(0,entity.func_213302_cg()*.5,0),pose.rotation);
        AxisAlignedBB area=body.func_216361_a(move).func_186662_g(.001);
        List<SculptureHull> hulls=new ArrayList<>();
        withoutSculptureShapes(()-> {
            try(java.util.stream.Stream<net.minecraft.util.math.shapes.VoxelShape> shapes=entity.field_70170_p.func_241457_a_(entity,area,(state,pos)->true)) {
                shapes.forEach(shape->{for(AxisAlignedBB box:shape.func_197756_d())
                    hulls.add(new PanelFrame(Vector3d.field_186680_a,new net.minecraft.util.math.vector.Quaternion(0,0,0,1),box).hull());});
            }
            return true;
        });
        for(PanelFrame frame:PanelMotion.sculptureFrames(entity.field_70170_p,entity,area,area)) hulls.add(frame.hull());
        for(AxisAlignedBB wall:GlacierPhysics.zoneWalls(entity,body,move))
            hulls.add(new PanelFrame(Vector3d.field_186680_a,new net.minecraft.util.math.vector.Quaternion(0,0,0,1),wall).hull());
        return from.func_178787_e(solve(hulls,body,move,false).motion);
    }

    static Vector3d clip(PanelFrame frame, AxisAlignedBB body, Vector3d motion) {
        return solve(Collections.singletonList(frame.hull()), body, motion, false).motion;
    }

    static Vector3d clipWalker(PanelFrame frame, AxisAlignedBB body, Vector3d motion) {
        return solve(Collections.singletonList(frame.hull()), body, motion, true).motion;
    }

    static Result solve(List<SculptureHull> hulls, AxisAlignedBB body, Vector3d input, boolean walking) {
        Vector3d moved = Vector3d.field_186680_a, remaining = input;
        List<Vector3d> wallNormals=new ArrayList<>();
        boolean wallX = false, wallZ = false, vertical = false, ground = false;
        for (int iteration = 0; iteration < 8 && remaining.func_189985_c() > 1e-22; iteration++) {
            SculptureHull.Hit first = null;
            for (SculptureHull hull : hulls) {
                SculptureHull.Hit hit = hull.sweep(body.func_191194_a(moved), remaining);
                if (hit != null && (first == null || hit.time < first.time)) {
                    first = hit;
                }
            }
            if (first == null) {
                moved = moved.func_178787_e(remaining);
                break;
            }
            double into = remaining.func_72430_b(first.normal);
            double time = Math.max(0, first.time - SKIN / Math.max(1e-12, -into));
            moved = moved.func_178787_e(remaining.func_186678_a(time));
            remaining = remaining.func_186678_a(1 - time);
            if (into >= -1e-12) {
                break;
            }
            boolean floor = walking && first.normal.field_72448_b > MIN_WALK_UP;
            vertical |= Math.abs(first.normal.field_72448_b) > EPSILON;
            ground |= first.normal.field_72448_b > MIN_WALK_UP;
            if (floor) {
                remaining = remaining.func_72441_c(0, -remaining.func_72430_b(first.normal) / first.normal.field_72448_b, 0);
            } else {
                wallNormals.add(first.normal);
                wallX |= Math.abs(first.normal.field_72450_a) > EPSILON;
                wallZ |= Math.abs(first.normal.field_72449_c) > EPSILON;
                remaining = remaining.func_178788_d(first.normal.func_186678_a(remaining.func_72430_b(first.normal)));
            }
        }
        // Entity.move clears velocity with exact !=, not a geometric epsilon.
        double x = moved.field_72450_a, z = moved.field_72449_c;
        if (walking && !wallX || Math.abs(x - input.field_72450_a) < 1e-12) {
            x = input.field_72450_a;
        }
        if (walking && !wallZ || Math.abs(z - input.field_72449_c) < 1e-12) {
            z = input.field_72449_c;
        }
        Vector3d motion = new Vector3d(x, moved.field_72448_b, z);
        Result result=new Result(motion, wallX, wallZ, vertical, ground, body.func_191194_a(motion));
        result.wallNormals=wallNormals;return result;
    }

    private static double support(List<SculptureHull> hulls, AxisAlignedBB body, double min, double max, double up) {
        double top = Double.NEGATIVE_INFINITY;
        for (SculptureHull hull : hulls) {
            top = Math.max(top, hull.support(body, min, max, up));
        }
        return top;
    }

    static double supportHeight(PanelFrame frame, AxisAlignedBB body, double below, double above) {
        return frame.hull().support(body, body.field_72338_b - below, body.field_72338_b + above, MIN_WALK_UP);
    }

    static double pathSupportHeight(PanelFrame frame, AxisAlignedBB body, Vector3d horizontal, double min, double max) {
        SculptureHull hull = frame.hull();
        double height = hull.support(body.func_191194_a(horizontal), min, max, MIN_WALK_UP);
        if (Double.isFinite(height) || horizontal.func_189985_c() < 1e-12) {
            return height;
        }
        height = hull.support(body, min, max, MIN_WALK_UP);
        if (!Double.isFinite(height)) {
            return height;
        }
        double from = 0, to = 1;
        for (int i = 0; i < 16; i++) {
            double fraction = (from + to) * .5;
            double sample = hull.support(body.func_191194_a(horizontal.func_186678_a(fraction)), min, max, MIN_WALK_UP);
            if (Double.isFinite(sample)) {
                from = fraction;
                height = Math.max(height, sample);
            } else {
                to = fraction;
            }
        }
        return height;
    }

    public static final class Result {
        public final Vector3d motion;
        public final boolean grounded;
        public final AxisAlignedBB bounds;
        public boolean wallX, wallZ, vertical;
        public boolean unresolvedOverlap;
        boolean stepped;
        private List<Vector3d> wallNormals=Collections.emptyList();
        private boolean worldWallX,worldWallZ,worldVertical;

        public Vector3d velocity(Vector3d before,Vector3d vanilla) {
            if(wallNormals.isEmpty()) return new Vector3d(!wallX?before.field_72450_a:vanilla.field_72450_a,vanilla.field_72448_b,!wallZ?before.field_72449_c:vanilla.field_72449_c);
            Vector3d slide=before;
            for(Vector3d normal:wallNormals) {
                double into=slide.func_72430_b(normal);
                if(into<0) slide=slide.func_178788_d(normal.func_186678_a(into));
            }
            return new Vector3d(worldWallX?vanilla.field_72450_a:slide.field_72450_a,
                worldVertical||grounded?vanilla.field_72448_b:slide.field_72448_b,
                worldWallZ?vanilla.field_72449_c:slide.field_72449_c);
        }

        Result(Vector3d motion, boolean wallX, boolean wallZ, boolean vertical, boolean grounded, AxisAlignedBB bounds) {
            this.motion = motion;
            this.wallX = wallX;
            this.wallZ = wallZ;
            this.vertical = vertical;
            this.grounded = grounded;
            this.bounds = bounds;
        }

        private Result withMotion(AxisAlignedBB body, Vector3d motion) {
            Result copy = new Result(motion, wallX, wallZ, vertical, grounded, body.func_191194_a(motion));
            copy.stepped = stepped;
            copy.wallNormals=wallNormals;copy.worldWallX=worldWallX;copy.worldWallZ=worldWallZ;copy.worldVertical=worldVertical;
            return copy;
        }
    }
}
