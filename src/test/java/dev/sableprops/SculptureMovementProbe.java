package dev.sableprops;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import net.minecraft.entity.Entity;
import net.minecraft.util.ReuseableStream;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

final class SculptureMovementProbe {
    static void check() {
        for (float incline : new float[]{0, 15, 30, 45, 60}) {
            Quaternion rotation = new Quaternion(new Vector3f(0, 1, 0), 31, true);
            rotation.func_195890_a(new Quaternion(new Vector3f(0, 0, 1), incline, true));
            PanelFrame frame = new PanelFrame(Vector3d.field_186680_a, rotation, new AxisAlignedBB(-50, -.25, -50, 50, 0, 50));
            SculptureHull hull = frame.hull();
            List<SculptureHull> hulls = Collections.singletonList(hull);
            AxisAlignedBB body = standing(frame, .0001);
            Function<Vector3d, Vector3d> world = input -> {
                if (!SculptureCollision.active()) {
                    throw new AssertionError("Vanilla world queries must exclude Sculpture witness shapes throughout movement");
                }
                return input;
            };
            for (int tick = 0; tick < 360; tick++) {
                double angle = Math.toRadians(tick * 7);
                Vector3d input = new Vector3d(Math.cos(angle) * .061, -.08, Math.sin(angle) * .061);
                SculptureCollision.Result result = SculptureCollision.reconcile(hulls, body, input, true, true, world);
                if (result.motion.field_72450_a != input.field_72450_a || result.motion.field_72449_c != input.field_72449_c
                    || result.wallX || result.wallZ || !result.grounded) {
                    throw new AssertionError("Full movement pipeline lost diagonal velocity or support: incline=" + incline + " tick=" + tick);
                }
                body = result.bounds;
                if (hull.overlaps(body, 1e-7) || !hull.queryBoxes(body).isEmpty()) {
                    throw new AssertionError("Movement validation and movement solving disagree at a resting surface");
                }
                if (hull.queryBoxes(body.func_72317_d(0, -.02, 0)).isEmpty()) {
                    throw new AssertionError("Exact validation must still reject penetration below the Sculpture surface");
                }
            }
        }
        checkWorldWall();
        checkLowCeiling();
        checkContextCleanup();
        checkMinecraftHooks();
        checkThinSculptureStep();
        checkOverlappingGroundContact();
        checkCrouchEdges();
    }

    private static void checkCrouchEdges() {
        for (float angle : new float[]{0, 5, 15, 30, 45, 60, 89, 90, 135}) {
            PanelFrame frame = new PanelFrame(Vector3d.field_186680_a, Vector3f.field_229181_d_.func_229187_a_(angle),
                new AxisAlignedBB(-2.5, 0, -2.5, 2.5, 1, 2.5));
            SculptureHull hull = frame.hull();
            for (int side : new int[]{-1, 1}) {
                Vector3d normal = hull.axes[3].func_186678_a(side), tangent = hull.axes[5];
                double radius = .3 * (Math.abs(normal.field_72450_a) + Math.abs(normal.field_72449_c));
                Vector3d point = hull.center.func_178787_e(normal.func_186678_a(2.5 + radius - 2e-5));
                AxisAlignedBB body = new AxisAlignedBB(point.field_72450_a - .3, 1.00001, point.field_72449_c - .3,
                    point.field_72450_a + .3, 2.50001, point.field_72449_c + .3);
                AxisAlignedBB probe = body.func_72317_d(0, -.6, 0);
                Vector3d input = normal.func_186678_a(.03).func_178787_e(tangent.func_186678_a(.03)).func_72441_c(0, -.08, 0);
                Vector3d allowed = hull.clipHorizontal(probe, input);
                if (allowed == null || Math.abs(allowed.func_72430_b(tangent) - .03) > 1e-8
                    || allowed.func_72430_b(normal) > 3e-5 || allowed.field_72448_b != input.field_72448_b
                    || !hull.overlaps(probe.func_191194_a(allowed.func_216372_d(1, 0, 1)), 1e-7)) {
                    throw new AssertionError("Crouch clipping must slide continuously and retain support: yaw=" + angle + " move=" + allowed);
                }
            }
        }
    }

    private static void checkThinSculptureStep() {
        PanelFrame step = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(.4, 0, -2, 2, 1.0 / 16, 2));
        AxisAlignedBB body = new AxisAlignedBB(-.3, 0, -.3, .3, 1.8, .3);
        AxisAlignedBB floor = new AxisAlignedBB(-5, -1, -5, 5, 0, 5);
        Vector3d input = new Vector3d(.2, -.08, .03);
        SculptureCollision.Result result = SculptureCollision.reconcile(Collections.singletonList(step.hull()), body,
            input, true, true, ordinaryBlock(body, floor));
        if (result.motion.field_72450_a != input.field_72450_a || result.motion.field_72449_c != input.field_72449_c
            || Math.abs(result.motion.field_72448_b - 1.0 / 16) > .0001 || !result.grounded) {
            throw new AssertionError("A grounded entity must step onto a one-pixel Sculpture using its normal step allowance: " + result.motion);
        }
        for (double allowance : new double[]{0, 1.0 / 32, 1.0 / 16, .6, 1}) {
            SculptureCollision.Result scaled = SculptureCollision.reconcile(Collections.singletonList(step.hull()), body,
                input, true, true, allowance, ordinaryBlock(body, floor));
            if (allowance < 1.0 / 16 ? scaled.motion.field_72450_a >= input.field_72450_a
                : scaled.motion.field_72450_a != input.field_72450_a) {
                throw new AssertionError("Sculpture steps must obey the actual per-entity allowance: " + allowance);
            }
        }
        PanelFrame tall = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(.4, 0, -2, 2, .65, 2));
        SculptureCollision.Result blocked = SculptureCollision.reconcile(Collections.singletonList(tall.hull()), body,
            input, true, true, .6, ordinaryBlock(body, floor));
        if (blocked.motion.field_72450_a >= input.field_72450_a || blocked.motion.field_72448_b > .6) {
            throw new AssertionError("A Sculpture taller than the step height must block walking");
        }
        for (double gap : new double[]{.03, .08}) {
            PanelFrame ceiling = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
                new AxisAlignedBB(-2, body.field_72337_e + gap, -2, 2, body.field_72337_e + gap + .2, 2));
            SculptureCollision.Result under = SculptureCollision.reconcile(java.util.Arrays.asList(step.hull(), ceiling.hull()), body,
                input, true, true, .6, ordinaryBlock(body, floor));
            if (ceiling.hull().overlaps(under.bounds, 1e-7)
                || (gap < 1.0 / 16 ? under.motion.field_72450_a >= input.field_72450_a
                    : under.motion.field_72450_a != input.field_72450_a)) {
                throw new AssertionError("Stepping onto a thin Sculpture must respect headroom: " + gap);
            }
        }
        for (int angle : new int[]{15, 30, 45}) {
            PanelFrame angled = new PanelFrame(Vector3d.field_186680_a,
                new Quaternion(new Vector3f(0, 0, 1), angle, true), new AxisAlignedBB(.4, 0, -2, 2, 1.0 / 16, 2));
            SculptureCollision.Result entry = SculptureCollision.reconcile(Collections.singletonList(angled.hull()), body,
                input, true, true, .6, ordinaryBlock(body, floor));
            if (entry.motion.field_72450_a != input.field_72450_a || entry.motion.field_72449_c != input.field_72449_c
                || entry.motion.field_72448_b > .6001 || angled.hull().overlaps(entry.bounds, 1e-7) || !entry.grounded) {
                throw new AssertionError("Diagonal entry onto a thin angled Sculpture must step cleanly without pushing: angle="
                    + angle + " motion=" + entry.motion);
            }
        }
    }

    private static void checkOverlappingGroundContact() {
        PanelFrame frame = new PanelFrame(Vector3d.field_186680_a,
            new Quaternion(new Vector3f(0, 0, 1), 35, true), new AxisAlignedBB(-10, -.25, -10, 10, 0, 10));
        AxisAlignedBB body = standing(frame, -.001);
        Vector3d input = new Vector3d(0, -.08, 0);
        SculptureCollision.Result result = SculptureCollision.reconcile(Collections.singletonList(frame.hull()), body,
            input, true, false, java.util.function.Function.identity());
        if (result.motion.field_72450_a != 0 || result.motion.field_72449_c != 0 || result.motion.field_72448_b < 0
            || frame.hull().overlaps(result.bounds, 1e-7) || !result.grounded) {
            throw new AssertionError("A small existing overlap must recover support vertically without a lateral impulse: " + result.motion);
        }
        body = result.bounds;
        for (int tick = 0; tick < 120; tick++) {
            result = SculptureCollision.reconcile(Collections.singletonList(frame.hull()), body, input,
                true, true, .6, java.util.function.Function.identity());
            if (result.motion.field_72450_a != 0 || result.motion.field_72449_c != 0
                || Math.abs(result.motion.field_72448_b) > .0001 || !result.grounded) {
                throw new AssertionError("Recovered angled contact must remain settled without repeated corrective nudges");
            }
            body = result.bounds;
        }
    }

    private static AxisAlignedBB standing(PanelFrame frame, double clearance) {
        Vector3d normal = frame.hull().axes[4];
        double radius = .3 * Math.abs(normal.field_72450_a) + .9 * Math.abs(normal.field_72448_b)
            + .3 * Math.abs(normal.field_72449_c);
        Vector3d center = normal.func_186678_a(radius + clearance);
        return new AxisAlignedBB(center.field_72450_a - .3, center.field_72448_b - .9, center.field_72449_c - .3,
            center.field_72450_a + .3, center.field_72448_b + .9, center.field_72449_c + .3);
    }

    private static Function<Vector3d, Vector3d> ordinaryBlock(AxisAlignedBB body, AxisAlignedBB block) {
        return input -> Entity.func_223310_a(input, body,
            new ReuseableStream<>(java.util.stream.Stream.of(VoxelShapes.func_197881_a(block))));
    }

    private static void checkWorldWall() {
        PanelFrame floor = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(-5, -.25, -5, 5, 0, 5));
        AxisAlignedBB body = standing(floor, .0001);
        AxisAlignedBB wall = new AxisAlignedBB(.35, -1, -2, .6, 3, 2);
        Vector3d input = new Vector3d(.1, -.08, .04);
        SculptureCollision.Result result = SculptureCollision.reconcile(Collections.singletonList(floor.hull()), body,
            input, true, true, ordinaryBlock(body, wall));
        if (!result.wallX || result.wallZ || !result.grounded || result.motion.field_72449_c != input.field_72449_c
            || wall.func_72326_a(result.bounds)) {
            throw new AssertionError("Real-block wall collision must stop its axis without clearing the tangent velocity");
        }
    }

    private static void checkLowCeiling() {
        PanelFrame ramp = new PanelFrame(Vector3d.field_186680_a, new Quaternion(new Vector3f(0, 0, 1), 30, true),
            new AxisAlignedBB(-5, -.25, -5, 5, 0, 5));
        AxisAlignedBB body = standing(ramp, .0001);
        AxisAlignedBB ceiling = new AxisAlignedBB(-5, body.field_72337_e + .03, -5, 5, body.field_72337_e + .3, 5);
        SculptureCollision.Result result = SculptureCollision.reconcile(Collections.singletonList(ramp.hull()), body,
            new Vector3d(.2, -.08, .04), true, true, ordinaryBlock(body, ceiling));
        if (ceiling.func_72326_a(result.bounds) || ramp.hull().overlaps(result.bounds, 1e-7)
            || result.motion.field_72450_a <= 0 || result.motion.field_72450_a >= .2) {
            throw new AssertionError("A low ordinary ceiling must limit uphill progress without penetrating either surface");
        }
    }

    private static void checkContextCleanup() {
        PanelFrame floor = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(-2, -.25, -2, 2, 0, 2));
        RuntimeException sentinel = new RuntimeException("expected test callback failure");
        try {
            SculptureCollision.reconcile(Collections.singletonList(floor.hull()), standing(floor, .0001),
                new Vector3d(.03, -.08, .02), true, true, motion -> { throw sentinel; });
            throw new AssertionError("Expected the callback failure");
        } catch (RuntimeException error) {
            if (error != sentinel) {
                throw error;
            }
        }
        if (SculptureCollision.active()) {
            throw new AssertionError("World-only collision context leaked after a failed movement query");
        }
    }

    private static void checkMinecraftHooks() {
        org.objectweb.asm.tree.ClassNode entity = new org.objectweb.asm.tree.ClassNode();
        try (java.io.InputStream bytes = Entity.class.getResourceAsStream("/net/minecraft/entity/Entity.class")) {
            new org.objectweb.asm.ClassReader(bytes).accept(entity, 0);
        } catch (java.io.IOException error) {
            throw new AssertionError("Cannot inspect the packaged Minecraft movement implementation", error);
        }
        org.objectweb.asm.tree.MethodNode move = entity.methods.stream().filter(method -> method.name.equals("func_213315_a"))
            .findFirst().orElseThrow(() -> new AssertionError("Missing Entity.move target"));
        for (String target : new String[]{"func_213306_e", "func_226268_ag_", "func_213293_j"}) {
            boolean found = false;
            for (org.objectweb.asm.tree.AbstractInsnNode instruction : move.instructions) {
                if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode) {
                    org.objectweb.asm.tree.MethodInsnNode call = (org.objectweb.asm.tree.MethodInsnNode) instruction;
                    found |= call.owner.equals("net/minecraft/entity/Entity") && call.name.equals(target);
                }
            }
            if (!found) {
                throw new AssertionError("The Sculpture controller's Minecraft movement hook disappeared: " + target);
            }
        }
    }
}
