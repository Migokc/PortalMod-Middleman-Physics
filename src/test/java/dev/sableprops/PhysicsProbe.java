package dev.sableprops;

import cc.modlabs.box3d.global.Box3D;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sableprops.client.GelNoise;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ReuseableStream;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.portalmod.common.sorted.panel.PanelState;
import org.bytedeco.javacpp.PointerScope;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

final class PhysicsProbe {
    public static void main(String[] args) throws ReflectiveOperationException, IOException {
        CubeAxesProbe.check();
        SculptureCameraProbe.check();
        HeldPredictionProbe.check();
        ButtonOrientationProbe.check();
        if(!PanelMotion.walkableSlope(new Vector3d(Math.sin(Math.toRadians(45)),Math.cos(Math.toRadians(45)),0)))
            throw new AssertionError("A 45-degree incline is a ramp, regardless of yaw");
        if(PanelMotion.walkableSlope(new Vector3d(Math.sin(Math.toRadians(80)),Math.cos(Math.toRadians(80)),0)))
            throw new AssertionError("The wall range starts at exactly 80 degrees from horizontal");
        if (!PanelMotion.walkableSlope(new Vector3d(Math.sin(Math.toRadians(79)), Math.cos(Math.toRadians(79)), 0)))
            throw new AssertionError("A 79-degree Sculpture must remain walkable up to the 80-degree limit");
        if (PanelMotion.walkableSlope(new Vector3d(Math.sin(Math.toRadians(81)), Math.cos(Math.toRadians(81)), 0)))
            throw new AssertionError("An 81-degree Sculpture must remain a solid sliding wall");
        checkRuntimeClasspath(args);
        java.util.Map<String,String> directed=new java.util.HashMap<>();
        directed.put("a","b");directed.put("b","c");directed.put("c","a");
        if(!CarryRouting.between(Collections.singletonList("a"),Collections.<String>emptyList(),directed::get).equals(Arrays.asList("b","c")))
            throw new AssertionError("Directed carry recovery must follow the cycle instead of assuming reciprocal portals");
        Vector3d buttonPosition=new Vector3d(.5,1,.5),buttonVelocity=Vector3d.field_186680_a;
        for(int tick=0;tick<160;tick++) {
            buttonVelocity=ButtonPhysics.align(buttonPosition,buttonVelocity,new Vector3d(1,0,1),new Vector3d(0,1,0));
            buttonPosition=buttonPosition.func_178787_e(buttonVelocity.func_186678_a(.05));
        }
        if(Math.hypot(buttonPosition.field_72450_a-1,buttonPosition.field_72449_c-1)>.01)
            throw new AssertionError("Button assistance must move toward the full 2x2 center");
        Vector3d fast=new Vector3d(8,-2,0);
        if(ButtonPhysics.align(buttonPosition,fast,new Vector3d(1,0,1),new Vector3d(0,1,0))!=fast)
            throw new AssertionError("Button assistance must not pull fast-moving props");
        if (GelType.PROPULSION.rgb() != 0xff7a1a || GelType.REPULSION.rgb() != 0x2a8cff)
            throw new AssertionError("Coating colours must work without optional tube classes");
        LightShaftBatchProbe.check();
        ShadowGeometryProbe.check();
        checkSculptureCoatingCollision();
        checkHeldPredictionAndGelCompat();
        checkNestedViewCulling();
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            BlockPos floorBlock = new BlockPos(100, 22, 228);
            NativeSpace.Body floor = space.createTerrain(new AxisAlignedBB(-5, 0, -3, 5, 1, 3), floorBlock);
            NativeSpace.Body base = cube(space, 100, 23.5);
            NativeSpace.Body top = cube(space, 100, 26);
            NativeSpace.Body crossing = cube(space, 103, 25);
            for (int i = 0; i < 120; i++) {
                space.step();
            }
            near(23.4, base.center().field_72448_b, "floor collision at nonzero coordinates");
            double bottom = base.center().field_72448_b - 0.4;
            if (bottom < 23.005 || bottom > 23.025) {
                throw new AssertionError("Resting cube needs a small clearance above the floor, bottom=" + bottom);
            }
            near(24.2, top.center().field_72448_b, "cube-on-cube collision");
            near(23.4, crossing.center().field_72448_b, "closed portal collision");

            space.openings(crossing, Collections.singleton(floorBlock));
            for (int i = 0; i < 30; i++) {
                space.step();
            }
            if (crossing.center().field_72448_b > 22.9) {
                throw new AssertionError("Portal contact filter blocked the approaching body");
            }
            near(23.4, base.center().field_72448_b, "floor remained solid for the other body");
            space.remove(crossing);
            space.remove(top);
            space.remove(base);
            space.remove(floor);
        }
        checkPistonOuterExtension();
        PistonMeshProbe.check();
        checkCarrySpring();
        checkPropResizing();
        checkGlassImpactSpeeds();
        checkFrankenFootContacts();
        checkLargeSculptureContactRegion();
        checkAngledSculptureWallSliding();
        checkSculptureGroundIntent();
        checkSculptureVanillaVelocityContract();
        SculptureMovementProbe.check();
        checkPortalBackingProjection();
        checkMovingPanelContact();
        checkPanelGelPatches();
        if (hasPanelsClasspath()) {
            checkLinkedGelFrames();
        }
        checkLinkedPortalFit();
        checkLinkedPortalEdgeHit();
        checkLinkedPortalClearance();
        checkSculptureTransform();
        checkSculptureAnimation();
        checkSculptureTracks();
        checkSculptureEasing();
        checkHydraulicPiston();
        checkPistonThickness();
        checkSculptureHistory();
        checkSculptureSquares();
        checkSculpturePatterns();
        checkMovingEntitySupport();
        checkSculptureRepulsionContact();
        checkSculptureGelSeam();
        checkPortalMount();
        checkMountedPortalFrame();
        checkPortalCoatingHeight();
        checkPanelGelBounceCurve();
        checkPropulsionRamp();
        checkGelHelperSettings();
        checkGelVolume();
        checkRotationFromAxes();
        checkCarryStepIsBounded();
        checkCarryAssist();
        checkPortalApproachPreservesOffset();
        checkCarryRouteReturn();
        checkCarryPathsUseOnlyExplicitLinks();
        checkAdjacentPortalCarryHandoff();
        checkHolderPortalRoute();
        checkSnapshots();
        checkRayAndTilt();
        checkTurretPhysicalOptics();
        checkTurretTopImpact();
        checkFallingTurretAim();
        checkRepulsionSurface();
        checkRepeatedGelSurfaceHeight();
        checkRepulsionSurfaceEdge();
        checkRestingCoatedLaunch();
        checkRepeatedCoatedBounce();
        checkCoatedEdge();
        checkPropulsionSurface();
        checkPropulsionSeams(GelType.PROPULSION, GelType.NONE);
        checkPropulsionSeams(GelType.NONE, GelType.PROPULSION);
        checkGelMask();
        System.out.println("PASS native collision, carry, pose, ray clipping, turret tilt, Gel Helper, gel contacts, tint and Sculpture transforms");
    }

    private static void checkPistonOuterExtension() {
        BeamGeometryProbe.check();
        PortalWorkProbe.check();
        for(int visible=0;visible<128;visible++) {
            final int target=visible;
            if(!PortalSightSamples.visible(index->index==target)) throw new AssertionError("Portal visibility sample lost: "+visible);
        }
        int[] rays={0};
        if(PortalSightSamples.visible(index->{rays[0]++;return false;}) || rays[0]!=128) throw new AssertionError("Hidden portal grid was not fully checked");
        rays[0]=0;
        if(!PortalSightSamples.visible(index->{rays[0]++;return index==59||index==60||index==67||index==68;}) || rays[0]>4)
            throw new AssertionError("Central portal opening did not short-circuit visibility checks");
        Vector3d up = new Vector3d(0, 1, 0);
        PistonPose.Surface base = new PistonPose.Surface(Vector3d.field_186680_a, up);
        PistonPose a = new PistonPose(base, new PistonPose.Surface(new Vector3d(0, 4, 0), up.func_216371_e()));
        PistonPose b = new PistonPose(base, new PistonPose.Surface(new Vector3d(0, 5, 0), up.func_216371_e()));
        if (Math.abs(b.outerLength - a.outerLength - 1.0 / 16) > 1e-8)
            throw new AssertionError("r1 must extend one model pixel per block");
        for(double rate:new double[]{0,.25,3.25,16}) for(int ends:new int[]{0,1,2}) {
            PistonPose from=new PistonPose(base,new PistonPose.Surface(new Vector3d(0,7,0),up.func_216371_e()),10,ends,rate);
            PistonPose to=new PistonPose(base,new PistonPose.Surface(new Vector3d(0,8,0),up.func_216371_e()),10,ends,rate);
            double length=ends==1?to.innerLength-from.innerLength:to.outerLength-from.outerLength;
            // Matching sleeves stop growing when they meet; all other rates remain exact.
            if(ends!=2 || rate<4) near(rate/16,length,"Configured r1 extension rate");
            if(ends==2 && rate<4 && to.bridgeLength<=0) throw new AssertionError("Two sleeves left an uncovered span");
        }
    }

    private static void checkPropResizing() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            NativeSpace.Body prop = cube(space, 100, 24);
            Vector3d motion = new Vector3d(2, 0, -1);
            prop.velocity(motion);
            prop.resize(new AxisAlignedBB(-.8, -.8, -.8, .8, .8, .8), .4);
            near(23.6, prop.center().field_72448_b - .8, "growth preserves the prop's feet");
            near(0, prop.velocity().func_72438_d(motion), "growth preserves prop momentum");
            space.createTerrain(new AxisAlignedBB(-5, 0, -5, 5, 1, 5), new BlockPos(100, 22, 228));
            for (int i = 0; i < 120; i++) {
                space.step();
            }
            near(23.8, prop.center().field_72448_b, "the resized hull rests on the floor");
        }
    }

    private static void checkFrankenFootContacts() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            space.createTerrain(new AxisAlignedBB(-5, 0, -3, 5, 1, 3), new BlockPos(100, 22, 228));
            NativeSpace.Body prop = cube(space, 100, 23.42);
            for (int i = 0; i < 90; i++) {
                space.step();
            }
            if (!prop.bottomSupported()) {
                throw new AssertionError("The FrankenTurret can walk while its underside rests on the floor");
            }
            for (int angle : new int[] {90, 180, 270}) {
                prop.snapRotation(new Quaternion(new Vector3f(1, 0, 0), angle, true));
                space.step();
                if (prop.bottomSupported()) {
                    throw new AssertionError("Side and upside-down contacts must not drive FrankenTurret walking");
                }
            }
        }
        for (Direction gravity : Direction.values()) {
            Vector3d world = Vector3d.func_237491_b_(gravity.func_176730_m());
            Quaternion physical = new Quaternion(new Vector3f(1, 0, 0), 90, true);
            Quaternion legacyYaw = Rotations.upright(37);
            Vector3d inYawFrame = Rotations.rotateBetween(physical, legacyYaw, world);
            near(0, Rotations.rotateBetween(legacyYaw, physical, inYawFrame).func_72438_d(world),
                "gravity-face texture mapping follows the physical rotation");
        }
    }

    private static void checkAngledSculptureWallSliding() {
        // The side is an 85-degree slope: beyond the user's 80-degree walking limit.
        Quaternion leaning = new Quaternion(new Vector3f(0, 0, 1), 5, true);
        PanelFrame tallWall = new PanelFrame(Vector3d.field_186680_a, leaning, new AxisAlignedBB(-1, -3, -3, 0, 3, 3));
        Vector3d side = PropGeometry.rotate(leaning, new Vector3d(1, 0, 0));
        Vector3d beside = side.func_186678_a(.3 * Math.abs(side.field_72450_a) + .9 * Math.abs(side.field_72448_b) + .001);
        AxisAlignedBB byWall = new AxisAlignedBB(beside.field_72450_a - .3, beside.field_72448_b - .9, -.3,
            beside.field_72450_a + .3, beside.field_72448_b + .9, .3);
        if (Double.isFinite(tallWall.sculptureRiderTop(byWall))) {
            throw new AssertionError("Internal voxel tops at a tilted wall side must not be mistaken for a rider support surface");
        }
        for (float angle : new float[] {15, 30, 45, 60, 75}) {
            Quaternion rotation = new Quaternion(new Vector3f(0, 1, 0), angle, true);
            PanelFrame wall = new PanelFrame(Vector3d.field_186680_a, rotation, new AxisAlignedBB(-1, -2, -5, 0, 3, 5));
            Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(1, 0, 0));
            Vector3d tangent = PropGeometry.rotate(rotation, new Vector3d(0, 0, .025));
            double radius = .3 * (Math.abs(normal.field_72450_a) + Math.abs(normal.field_72449_c));
            Vector3d center = normal.func_186678_a(radius + .015);
            AxisAlignedBB body = new AxisAlignedBB(center.field_72450_a - .3, 0, center.field_72449_c - .3,
                center.field_72450_a + .3, 1.8, center.field_72449_c + .3);
            for (int tick = 0; tick < 120; tick++) {
                Vector3d clipped = wall.clipMovement(body, tangent);
                if (clipped.func_72438_d(tangent) > 1e-7) {
                    throw new AssertionError("Bare rotated wall caught a parallel-moving entity outside its actual surface, angle=" + angle);
                }
                body = body.func_191194_a(clipped);
            }
            Vector3d push = normal.func_186678_a(-.2);
            body = body.func_191194_a(tangent.func_186678_a(-120));
            for (int tick = 0; tick < 120; tick++) {
                Vector3d clipped = wall.clipMovement(body, push);
                if (clipped.func_72430_b(normal) > 1e-8 || Math.abs(clipped.field_72448_b) > 1e-8) {
                    throw new AssertionError("Constant force against a bare angled wall must not eject or lift the entity");
                }
                body = body.func_191194_a(clipped);
                if (wall.overlaps(body)) {
                    throw new AssertionError("Continuous angled wall clipping allowed penetration");
                }
            }
            Vector3d alongContact = wall.clipMovement(body, tangent);
            if (alongContact.func_72438_d(tangent) > 1e-7) {
                throw new AssertionError("An entity touching an angled wall must slide without drifting away");
            }
        }
        for (float angle : new float[] {15, 45, 60}) {
            Quaternion rotation = new Quaternion(new Vector3f(0, 0, 1), angle, true);
            PanelFrame ramp = new PanelFrame(Vector3d.field_186680_a, rotation, new AxisAlignedBB(-5, -.0625, -5, 5, 0, 5));
            Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
            double radius = .3 * Math.abs(normal.field_72450_a) + .9 * Math.abs(normal.field_72448_b);
            Vector3d center = normal.func_186678_a(radius + .015);
            AxisAlignedBB body = new AxisAlignedBB(center.field_72450_a - .3, center.field_72448_b - .9, -.3,
                center.field_72450_a + .3, center.field_72448_b + .9, .3);
            Vector3d fast = ramp.clipMovement(body, normal.func_186678_a(-100));
            if (fast.func_72433_c() > .016 || ramp.overlaps(body.func_191194_a(fast))) {
                throw new AssertionError("Fast movement must not tunnel through a thin angled Sculpture");
            }
            body = body.func_191194_a(fast);
            Vector3d tangent = PropGeometry.rotate(rotation, new Vector3d(.025, 0, 0));
            if (ramp.clipMovement(body, tangent).func_72438_d(tangent) > 1e-6) {
                throw new AssertionError("Tilted bare Sculpture contact must retain parallel motion");
            }
        }
    }

    private static void checkSculptureGroundIntent() {
        for (float incline : new float[] {0, 15, 30, 45, 60}) {
            Quaternion rotation = new Quaternion(new Vector3f(0, 1, 0), 31, true);
            rotation.func_195890_a(new Quaternion(new Vector3f(0, 0, 1), incline, true));
            PanelFrame surface = new PanelFrame(Vector3d.field_186680_a, rotation, new AxisAlignedBB(-20, -.25, -20, 20, 0, 20));
            Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
            double radius = .3 * Math.abs(normal.field_72450_a) + .9 * Math.abs(normal.field_72448_b) + .3 * Math.abs(normal.field_72449_c);
            Vector3d center = normal.func_186678_a(radius + .000001);
            AxisAlignedBB original = new AxisAlignedBB(center.field_72450_a - .3, center.field_72448_b - .9, center.field_72449_c - .3,
                center.field_72450_a + .3, center.field_72448_b + .9, center.field_72449_c + .3);
            Vector3d gravity = SculptureCollision.clipWalker(surface, original, new Vector3d(0, -.08, 0));
            if (Math.abs(gravity.field_72450_a) > 1e-8 || Math.abs(gravity.field_72449_c) > 1e-8) {
                throw new AssertionError("Standing gravity must not nudge a rider sideways on an inclined Sculpture: " + incline);
            }
            AxisAlignedBB resting = original.func_191194_a(gravity);
            for (int tick = 0; tick < 120; tick++) {
                Vector3d still = SculptureCollision.clipWalker(surface, resting, new Vector3d(0, -.08, 0));
                if (Math.abs(still.field_72450_a) > 1e-8 || Math.abs(still.field_72449_c) > 1e-8) {
                    throw new AssertionError("Repeated standing gravity must never accumulate horizontal drift");
                }
                if (Math.abs(still.field_72448_b) > 1e-5) {
                    throw new AssertionError("A resting walker must retain contact instead of falling through the Sculpture: incline="
                        + incline + " tick=" + tick + " motion=" + still);
                }
                resting = resting.func_191194_a(still);
            }
            for (Vector3d input : new Vector3d[] {new Vector3d(.06, -.08, .04), new Vector3d(-.04, -.08, .06),
                new Vector3d(.04, -.08, -.06), new Vector3d(-.06, -.08, -.04)}) {
                Vector3d actual = SculptureCollision.clipWalker(surface, resting, input);
                if (Math.abs(actual.field_72450_a - input.field_72450_a) > 1e-7
                    || Math.abs(actual.field_72449_c - input.field_72449_c) > 1e-7) {
                    throw new AssertionError("Walkable Sculpture contact must preserve diagonal horizontal intent: incline=" + incline);
                }
                Vector3d horizontal = input.func_216372_d(1, 0, 1);
                Vector3d endCenter = resting.func_189972_c().func_178787_e(horizontal);
                double expected = (radius - normal.field_72450_a * endCenter.field_72450_a
                    - normal.field_72449_c * endCenter.field_72449_c) / normal.field_72448_b - .9;
                double exact = SculptureCollision.pathSupportHeight(surface, resting, horizontal,
                    resting.field_72338_b - .4, resting.field_72338_b + .4);
                if (!Double.isFinite(exact) || Math.abs(expected - exact) > 1e-6) {
                    throw new AssertionError("Diagonal support probes must match the visible plane instead of voxel stairs: incline="
                        + incline + " expected=" + expected + " actual=" + exact + " riderFeet=" + resting.field_72338_b);
                }
            }
        }
    }

    private static void checkSculptureVanillaVelocityContract() {
        Quaternion rotation = new Quaternion(new Vector3f(0, 1, 0), 31, true);
        rotation.func_195890_a(new Quaternion(new Vector3f(0, 0, 1), 30, true));
        PanelFrame frame = new PanelFrame(Vector3d.field_186680_a, rotation, new AxisAlignedBB(-20, -.25, -20, 20, 0, 20));
        Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
        double radius = .3 * Math.abs(normal.field_72450_a) + .9 * Math.abs(normal.field_72448_b) + .3 * Math.abs(normal.field_72449_c);
        Vector3d center = normal.func_186678_a(radius + .0001);
        AxisAlignedBB body = new AxisAlignedBB(center.field_72450_a - .3, center.field_72448_b - .9, center.field_72449_c - .3,
            center.field_72450_a + .3, center.field_72448_b + .9, center.field_72449_c + .3);
        for (int heading = 0; heading < 360; heading += 7) {
            double angle = Math.toRadians(heading);
            Vector3d input = new Vector3d(Math.cos(angle) * .061, -.08, Math.sin(angle) * .061);
            Vector3d actual = SculptureCollision.clipWalker(frame, body, input);
            // Entity.move uses exact comparisons to clear horizontal velocity, even
            // though its horizontalCollision flag uses an approximate comparison.
            if (actual.field_72450_a != input.field_72450_a || actual.field_72449_c != input.field_72449_c) {
                throw new AssertionError("Vanilla would clear unblocked diagonal velocity on Sculpture contact: heading=" + heading
                    + " input=" + input + " result=" + actual);
            }
        }
    }

    private static void checkPortalBackingProjection() {
        Vector3d center = new Vector3d(0, 4, 0), up = new Vector3d(0, 0, -1), right = new Vector3d(1, 0, 0);
        if (!PortalPassage.aligned(new Vector3d(.1, 2.95, .3), center, right, up)
            || PortalPassage.aligned(new Vector3d(.51, 2.95, 0), center, right, up)
            || PortalPassage.aligned(new Vector3d(0, 2.95, 1.01), center, right, up)) {
            throw new AssertionError("Backing below a real portal block must use aperture projection, with separate depth limits");
        }
        PanelFrame backing = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(-2, 0, -2, 2, 3, 2));
        if (!LinkedPanelPortals.reachesOpening(backing, center, right, up, new Vector3d(0, 1, 0), -1.10, .07, .498, .998)) {
            throw new AssertionError("Sculpture immediately beneath the portal support block must reach the collision tunnel");
        }
    }

    private static void checkLargeSculptureContactRegion() {
        float component = (float) (1 / Math.sqrt(3));
        PanelFrame frame = new PanelFrame(Vector3d.field_186680_a,
            new Quaternion(new Vector3f(component, component, component), 37, true),
            new AxisAlignedBB(-16, -16, -16, 16, 16, 16));
        AxisAlignedBB probe = new AxisAlignedBB(-.3, -.1, -.3, .3, .1, .3);
        List<AxisAlignedBB> witnesses = frame.hull().queryBoxes(probe);
        if (witnesses.size() != 1 || !witnesses.get(0).equals(probe)) {
            throw new AssertionError("A large Sculpture query must be bounded by the query instead of generating voxel slices");
        }
        AxisAlignedBB outside = probe.func_72317_d(100, 0, 0);
        if (!frame.hull().queryBoxes(outside).isEmpty()) {
            throw new AssertionError("Exact shape queries must reject geometry outside the Sculpture");
        }
        PanelFrame wall = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(-1, -2, -2, 0, 2, 2));
        AxisAlignedBB entity = new AxisAlignedBB(.001, -.5, -.3, .601, 1.3, .3);
        for (int i = 0; i < 120; i++) {
            entity = entity.func_191194_a(wall.clipMovement(entity, new Vector3d(-.15, 0, 0)));
            if (entity.field_72340_a < -1e-7) {
                throw new AssertionError("Constant force must not penetrate a Sculpture wall");
            }
        }
    }

    private static void checkRuntimeClasspath(String[] args) throws ReflectiveOperationException, IOException {
        if (args.length == 0) {
            return;
        }
        String run = args[0];
        boolean anyAddon = run.equals("with-addons") || run.equals("apertureprops-first");
        boolean aperture = PhysicsProbe.class.getResource("/org/lex/apertureprops/util/LaserPortalHelper.class") != null;
        boolean panels = PhysicsProbe.class.getResource("/net/mcreator/portalmodmod/block/AnimatedPanelTileEntity.class") != null;
        if (aperture != (anyAddon || run.equals("apertureprops-only"))
            || panels != (anyAddon || run.equals("portalmod-mod-only"))) {
            throw new AssertionError("Unexpected add-ons available in " + run);
        }
        String engine = Box3D.class.getProtectionDomain().getCodeSource().getLocation().toString();
        if (!engine.contains(run.equals("apertureprops-first") ? "apertureprops-" : "sableprops-")) {
            throw new AssertionError("Wrong Box3D provider in " + run + ": " + engine);
        }
        for (Class<?> type : new Class<?>[] {PropSimulation.class, Sculpture.class, Sculpture.Tile.class,
            PanelGel.class, PanelGel.Hit.class, PanelGelPortals.class, LinkedPanelPortals.class, LinkedPanelPortals.Face.class,
            TurretPortalSight.class, dev.sableprops.client.SculptureRenderer.class, dev.sableprops.client.PanelGelInput.class}) {
            type.getDeclaredMethods();
        }
        checkMixinTargets();
    }

    private static void checkMixinTargets() throws IOException {
        try (InputStreamReader reader = new InputStreamReader(
            PhysicsProbe.class.getResourceAsStream("/sableprops.mixins.json"), StandardCharsets.UTF_8)) {
            JsonObject config = new JsonParser().parse(reader).getAsJsonObject();
            String prefix = "/" + config.get("package").getAsString().replace('.', '/') + "/";
            for (String side : new String[] {"mixins", "client"}) {
                for (JsonElement mixin : config.getAsJsonArray(side)) {
                    ClassNode node = new ClassNode();
                    try (InputStream bytes = PhysicsProbe.class.getResourceAsStream(prefix + mixin.getAsString() + ".class")) {
                        new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    }
                    List<AnnotationNode> annotations = new ArrayList<>();
                    if (node.visibleAnnotations != null) {
                        annotations.addAll(node.visibleAnnotations);
                    }
                    if (node.invisibleAnnotations != null) {
                        annotations.addAll(node.invisibleAnnotations);
                    }
                    boolean optional = annotations.stream().anyMatch(annotation -> annotation.desc.equals("Lorg/spongepowered/asm/mixin/Pseudo;"));
                    for (AnnotationNode annotation : annotations) {
                        if (!annotation.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;") || optional) {
                            continue;
                        }
                        for (int field = 0; field < annotation.values.size(); field += 2) {
                            Object name = annotation.values.get(field);
                            if (name.equals("value") || name.equals("targets")) {
                                for (Object target : (List<?>) annotation.values.get(field + 1)) {
                                    String path = target instanceof Type ? ((Type) target).getInternalName() : target.toString().replace('.', '/');
                                    if (PhysicsProbe.class.getResource("/" + path + ".class") == null) {
                                        throw new AssertionError(node.name + " requires missing mixin target " + path);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean hasPanelsClasspath() {
        return PhysicsProbe.class.getResource("/net/mcreator/portalmodmod/block/TubeGelSplat.class") != null;
    }

    private static void checkMountedPortalFrame() {
        Vector3d origin = new Vector3d(2, 3, 4);
        double diagonal = Math.sqrt(.5);
        MountedPortalFrame frame = MountedPortalFrame.of(new Vector3d(0, diagonal, diagonal), new Vector3d(0, diagonal, -diagonal));
        MountedPortalFrame restored = MountedPortalFrame.read(frame.write());
        Vector3d target = origin.func_178787_e(frame.right.func_186678_a(.25))
            .func_178787_e(frame.up.func_186678_a(.75)).func_178787_e(frame.normal);
        net.portalmod.core.math.Vec3 point = restored.project(origin, new net.portalmod.core.math.Vec3(target));
        near(.25, point.x, "a mounted aperture projects across its rotated face");
        near(.75, point.y, "a mounted aperture projects up its rotated face");
        near(-1, restored.basis(true).getZ().to3d().func_72430_b(frame.normal), "the destination basis reverses forward");
        if (MountedPortalFrame.of(frame.normal, frame.normal) != null
            || !restored.bounds(origin).func_72318_a(origin.func_178787_e(frame.up.func_186678_a(.999)))) {
            throw new AssertionError("Mounted portal axes and query bounds must be valid without ApertureProps");
        }
    }

    private static void checkMovingPanelContact() {
        Quaternion flat = new Quaternion(0, 0, 0, 1);
        AxisAlignedBB plate = new AxisAlignedBB(-0.5, -0.06, -0.5, 0.5, 0.06, 0.5);
        PanelFrame start = new PanelFrame(new Vector3d(100, 23, 228), flat, plate);
        PanelFrame finish = new PanelFrame(new Vector3d(100, 23.3, 228),
            Vector3f.field_229179_b_.func_229187_a_(12), plate);
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            NativeSpace.Body panel = space.createMovingPanel(start);
            NativeSpace.Body cube = cube(space, 100, 23.47);
            for (int i = 0; i < 20; i++) {
                space.step();
            }
            for (int i = 0; i < NativeSpace.STEPS_PER_TICK; i++) {
                panel.drivePanel(start.interpolate(finish, i / (float) NativeSpace.STEPS_PER_TICK),
                    start.interpolate(finish, (i + 1) / (float) NativeSpace.STEPS_PER_TICK));
                space.step();
            }
            if (cube.center().field_72448_b <= 23.55 || cube.velocity().field_72448_b <= 0) {
                throw new AssertionError("A translating and rotating panel must lift a cube during the sweep: " + cube.center());
            }
        }
    }

    private static void checkRotationFromAxes() {
        Vector3d x = new Vector3d(0, 1, 0), y = new Vector3d(-1, 0, 0), z = new Vector3d(0, 0, 1);
        Quaternion reconstructed = Rotations.fromAxes(x, y, z);
        near(0, PropGeometry.rotate(reconstructed, new Vector3d(0, 1, 0)).func_72438_d(y), "rotation from portal or panel basis");
    }

    private static void checkPanelGelPatches() {
        AxisAlignedBB tall = new AxisAlignedBB(-0.5, -0.0625, -1, 0.5, 0.0625, 1);
        AxisAlignedBB front = PanelGel.patch(tall, 0);
        AxisAlignedBB back = PanelGel.patch(tall, 3);
        if (front.field_72338_b != tall.field_72337_e || back.field_72337_e != tall.field_72338_b
            || front.field_72334_f != back.field_72339_c || PanelGel.patch(new AxisAlignedBB(-.5, -.0625, -.5, .5, .0625, .5), 1) != null) {
            throw new AssertionError("Gel patches must cover only the selected panel face and half");
        }
        Vector3d center = new Vector3d(100, 20, 220);
        PanelFrame tilted = new PanelFrame(center, Vector3f.field_229179_b_.func_229187_a_(90), tall);
        Vector3d offset = front.func_189972_c();
        near(0, tilted.patch(front).center.func_72438_d(center.func_72441_c(0, -offset.field_72449_c, offset.field_72448_b)),
            "panel gel follows the rotated contact plane");
    }

    private static void checkLinkedGelFrames() {
        double[] support = {3, 5, 7, 1, 0, 0, 0, 0, 1, 0, -1, 0};
        double[] gel = LinkedPanelGel.offset(support, new Vector3d(0, 1, 0));
        near(3, gel[0], "linked top gel stays aligned along X");
        near(5, gel[1], "linked top gel rotates with its backing");
        near(8, gel[2], "linked top gel moves one cell along the backing normal");
        double[] aligned = {3, 5, 8, 1, 0, 0, 0, 1, 0, 0, 0, 1};
        if (LinkedPanelGel.relativeFace(support, aligned, net.minecraft.util.Direction.DOWN) != net.minecraft.util.Direction.NORTH) {
            throw new AssertionError("Gel face must point back to its support after rotation");
        }
    }

    private static void checkLinkedPortalFit() {
        java.awt.geom.Rectangle2D.Double lower = new java.awt.geom.Rectangle2D.Double(-.5, -.5, 1, 1);
        java.awt.geom.Rectangle2D.Double upper = new java.awt.geom.Rectangle2D.Double(-.5, .5, 1, 1);
        List<java.awt.geom.Rectangle2D.Double> faces = Arrays.asList(lower, upper);
        if (LinkedPortalFit.covered(Collections.singletonList(lower), 0, .5)) {
            throw new AssertionError("A single linked face cannot hold a full portal");
        }
        Vector3d fitted = LinkedPortalFit.candidates(faces, .3, .1).stream()
            .filter(point -> LinkedPortalFit.covered(faces, point.field_72450_a, point.field_72448_b))
            .findFirst().orElseThrow(() -> new AssertionError("Two contiguous linked faces should fit a portal"));
        near(0, fitted.field_72450_a, "portal nudges toward supported center");
        near(.5, fitted.field_72448_b, "portal fits across both linked blocks");
        List<java.awt.geom.Rectangle2D.Double> seam = Arrays.asList(lower,
            new java.awt.geom.Rectangle2D.Double(-.5, .501, 1, 1));
        if (!LinkedPortalFit.covered(seam, 0, .5)) {
            throw new AssertionError("Independent panel transforms can leave a sub-pixel seam between linked faces");
        }
        List<java.awt.geom.Rectangle2D.Double> gapped = Arrays.asList(lower,
            new java.awt.geom.Rectangle2D.Double(-.5, .51, 1, 1));
        if (LinkedPortalFit.covered(gapped, 0, .5)) {
            throw new AssertionError("A gap across the portal cannot be covered by its outer corners");
        }
        if (LinkedPortalFit.covered(faces, -.01, .5)) {
            throw new AssertionError("A portal extending past the horizontal edge must be rejected");
        }
    }

    private static void checkLinkedPortalEdgeHit() {
        AxisAlignedBB face = new AxisAlignedBB(-.5, -.5, -.5, .5, .5, .5);
        Vector3d edge = new Vector3d(.5, .5, 0);
        if (LinkedPanelPortals.surfaceSide(face, edge, new Vector3d(-1, -.1, 0)) != net.minecraft.util.Direction.EAST
            || LinkedPanelPortals.surfaceSide(face, edge, new Vector3d(-.1, -1, 0)) != net.minecraft.util.Direction.UP) {
            throw new AssertionError("An edge hit must follow the approached face rather than the direction list order");
        }
    }

    private static void checkLinkedPortalClearance() {
        Vector3d right = new Vector3d(1, 0, 0), up = new Vector3d(0, 1, 0), normal = new Vector3d(0, 0, 1);
        AxisAlignedBB plate = new AxisAlignedBB(-.5, -.5, -.02, .5, .5, .02);
        Quaternion tilt = Vector3f.field_229181_d_.func_229187_a_(-45);
        PanelFrame angledNeighbor = new PanelFrame(new Vector3d(.75, 0, -.31), tilt, plate);
        Vector3d coating = normal.func_186678_a(PanelGel.THICKNESS);
        if (LinkedPanelPortals.reachesOpening(angledNeighbor, coating, right, up, normal, .007, .07, .499, .999)) {
            throw new AssertionError("The gel-offset aperture should clear the angled neighbor");
        }
        if (LinkedPanelPortals.reachesOpening(angledNeighbor, Vector3d.field_186680_a, right, up, normal, .007, .07, .499, .999)) {
            throw new AssertionError("The bare aperture should clear the angled neighbor too");
        }
        PanelFrame obstruction = new PanelFrame(new Vector3d(0, 0, .04), tilt, plate);
        if (!LinkedPanelPortals.reachesOpening(obstruction, Vector3d.field_186680_a, right, up, normal, .007, .07, .499, .999)) {
            throw new AssertionError("An angled plate crossing the aperture should block a portal");
        }
        AxisAlignedBB block = new AxisAlignedBB(-.5, -.5, -.5, .5, .5, .5);
        Quaternion flat = new Quaternion(0, 0, 0, 1);
        PanelFrame beside = new PanelFrame(new Vector3d(1, 0, .5), flat, block);
        PanelFrame partlyCovering = new PanelFrame(new Vector3d(.9, 0, .5), flat, block);
        if (LinkedPanelPortals.reachesOpening(beside, Vector3d.field_186680_a, right, up, normal, .007, .07, .499, .999)
            || !LinkedPanelPortals.reachesOpening(partlyCovering, Vector3d.field_186680_a, right, up, normal, .007, .07, .499, .999)) {
            throw new AssertionError("A block overlapping only the aperture edge must still obstruct it");
        }
        Quaternion turn = new Quaternion(18, 31, 9, true);
        Quaternion angle = new Quaternion(turn);
        angle.func_195890_a(tilt);
        PanelFrame tiltedNeighbor = new PanelFrame(PropGeometry.rotate(turn, angledNeighbor.center), angle, plate);
        if (LinkedPanelPortals.reachesOpening(tiltedNeighbor, Vector3d.field_186680_a, PropGeometry.rotate(turn, right),
            PropGeometry.rotate(turn, up), PropGeometry.rotate(turn, normal), .007, .07, .499, .999)) {
            throw new AssertionError("Clearance should stay the same when both the aperture and neighbor turn");
        }
    }

    private static void checkPanelGelBounceCurve() {
        near(.872, PanelMotion.verticalGelSpeed(1, 4, false), "panel gel uses the ordinary repulsion gel minimum launch");
        near(1.2, PanelMotion.verticalGelSpeed(9, 4, true), "panel gel preserves the faith plate bounce rule");
        if (PanelMotion.verticalGelSpeed(16, 4, false) <= PanelMotion.verticalGelSpeed(4, 4, false)) {
            throw new AssertionError("Panel gel must return more launch speed after a larger fall");
        }
        if (PanelMotion.fastEnoughToBounce(new Vector3d(.28, -.8, 0)) || !PanelMotion.fastEnoughToBounce(new Vector3d(.44, 0, .44))) {
            throw new AssertionError("Running auto-bounce must use horizontal speed and leave normal walking alone");
        }
        if (!PanelMotion.fastEnoughToBounce(new Vector3d(.29, 0, 0), 13)
            || PanelMotion.fastEnoughToBounce(new Vector3d(.15, 0, 0), 13)) {
            throw new AssertionError("Propulsion momentum must trigger repulsion at speeds a coated runway can produce");
        }
    }

    private static void checkSculptureTransform() {
        SculptureTransform pose = SculptureTransform.DEFAULT
            .with(SculptureTransform.SIZE, 0, 23.6).with(SculptureTransform.SIZE, 1, 5)
            .with(SculptureTransform.SIZE, 2, 49).with(SculptureTransform.POSITION, 0, -7.2)
            .with(SculptureTransform.PIVOT, 2, 15.6).with(SculptureTransform.ROTATION, 1, 27.125);
        SculptureTransform restored = SculptureTransform.read(pose.write());
        if (restored.component(SculptureTransform.SIZE, 0) != 24 || restored.component(SculptureTransform.POSITION, 0) != -7
            || restored.component(SculptureTransform.PIVOT, 2) != 16 || restored.component(SculptureTransform.ROTATION, 1) != 27.125) {
            throw new AssertionError("Sculpture size, offset and pivot snap to pixels while rotation survives serialization");
        }
        Vector3d corner = new Vector3d(121, 32, -330);
        Vector3d pivot = pose.vector(SculptureTransform.PIVOT);
        Vector3d expected = corner.func_178787_e(pose.vector(SculptureTransform.POSITION)).func_178787_e(pivot);
        if (restored.worldPoint(corner, pivot).func_72438_d(expected) > 1e-6) {
            throw new AssertionError("The pivot must stay at its specified world position when the sculpture rotates");
        }
        SculptureTransform slab = pose.with(SculptureTransform.SIZE, 0, 40).with(SculptureTransform.SIZE, 1, 16)
            .with(SculptureTransform.SIZE, 2, 8);
        PanelFrame frame = new PanelFrame(corner.func_178787_e(slab.origin()), slab.rotation(), slab.box());
        LinkedPanelPortals.Face face = new LinkedPanelPortals.Face(new BlockPos(corner), frame,
            net.minecraft.util.Direction.SOUTH, null, null, net.minecraft.util.Direction.SOUTH, "probe");
        java.awt.geom.Rectangle2D faceRectangle = face.rectangle(face.base, face.up, face.right);
        if (!LinkedPortalFit.covered(Collections.singletonList(new java.awt.geom.Rectangle2D.Double(faceRectangle.getX(),
            faceRectangle.getY(), faceRectangle.getWidth(), faceRectangle.getHeight())), 0, 0)) {
            throw new AssertionError("A rotated sculpture face must keep its full rectangular aperture support");
        }
        SculptureTransform largest = SculptureTransform.DEFAULT.with(SculptureTransform.SIZE, 0, 512)
            .with(SculptureTransform.SIZE, 1, 512).with(SculptureTransform.SIZE, 2, 512);
        if (pose.surroundingsRadius() != 20 || largest.surroundingsRadius() < largest.vector(SculptureTransform.SIZE).func_72433_c() * .5) {
            throw new AssertionError("The preview sphere must grow to contain a sculpture larger than the default radius");
        }
    }

    private static void checkHydraulicPiston() {
        checkPistonClickFaces();
        BlockPos support = new BlockPos(4, 20, -8);
        PistonPose.Surface edge = new PistonPose.Surface(new Vector3d(5, 21, -7.5), new Vector3d(0, 1, 0));
        BlockPos adjacent = new BlockPos(4, 21, -8);
        if (!adjacent.equals(PistonMountSite.find(edge, support, net.minecraft.util.Direction.UP, adjacent::equals))) {
            throw new AssertionError("An occupied foot cell must use the nearby free cell above its support");
        }
        BlockPos preferred = new BlockPos(5, 21, -8);
        if (!preferred.equals(PistonMountSite.find(edge, support, net.minecraft.util.Direction.UP, pos -> true))
            || PistonMountSite.find(edge, support, net.minecraft.util.Direction.UP, support::equals) != null) {
            throw new AssertionError("Piston storage must prefer the original cell and skip its support");
        }
        PistonPose storedBesideFoot = new PistonPose(edge, null);
        net.minecraft.util.math.BlockRayTraceResult selected = storedBesideFoot.footHit(
            new Vector3d(5.18, 22, -7.5), new Vector3d(5.18, 20, -7.5), adjacent);
        if (selected == null || !adjacent.equals(selected.func_216350_a())
            || Math.abs(selected.func_216347_e().field_72448_b - 21.1875) > 1e-5) {
            throw new AssertionError("Picking the visible foot must select the neighboring piston storage block");
        }
        List<AxisAlignedBB> stepped = Arrays.asList(new AxisAlignedBB(0, 0, 0, 1, .5, 1),
            new AxisAlignedBB(.5, .5, 0, 1, 1, 1));
        Vector3d hit = new Vector3d(.22, .46, .73);
        Vector3d surface = PistonAnchor.blockSurface(stepped, net.minecraft.util.Direction.UP, hit, false);
        if (surface.func_72436_e(new Vector3d(.22, .5, .73)) > 1e-9) {
            throw new AssertionError("Regular-block anchors must mount on the selected exposed surface plane");
        }
        Vector3d steppedSnap = PistonAnchor.blockSurface(stepped, net.minecraft.util.Direction.UP, hit, true);
        Vector3d wallSnap = PistonAnchor.blockSurface(Collections.singletonList(new AxisAlignedBB(0, 0, 0, 1, 1, 1)),
            net.minecraft.util.Direction.WEST, new Vector3d(.001, .7, .8), true);
        AxisAlignedBB sculpture = new AxisAlignedBB(0, 0, 0, 1.25, 1, 1);
        SculptureSquare clipped = new SculptureSquare(net.minecraft.util.Direction.UP, 1, 0);
        Vector3d tileSnap = PistonAnchor.sculpturePick(sculpture, clipped, new Vector3d(1.09, 1, .1), true);
        if (steppedSnap.func_72436_e(new Vector3d(.25, .5, .5)) > 1e-9
            || wallSnap.func_72436_e(new Vector3d(0, .5, .5)) > 1e-9
            || tileSnap.func_72436_e(new Vector3d(1.125, 1, .5)) > 1e-9) {
            throw new AssertionError("Crouch snapping must center the exposed block face or clipped Sculpture tile");
        }
        Vector3d up = new Vector3d(0, 1, 0);
        Vector3d foot = new Vector3d(4, 20, -8);
        Vector3d head = new Vector3d(14, 27, 1);
        Vector3d headNormal = new Vector3d(-1, .5, 0).func_72432_b();
        PistonPose pose = new PistonPose(new PistonPose.Surface(foot, up), new PistonPose.Surface(head, headNormal));
        Vector3d footMount = pose.footJoint.func_178787_e(PropGeometry.rotate(pose.footRotation, new Vector3d(0, -1.0 / 16, 0)));
        Vector3d headMount = pose.headJoint.func_178787_e(PropGeometry.rotate(pose.headRotation, new Vector3d(0, 3.0 / 16, 0)));
        double reach = pose.innerOffset + pose.innerLength;
        double jointSpan = pose.footJoint.func_72438_d(pose.headJoint);
        if (footMount.func_72436_e(foot) > 1e-9 || headMount.func_72436_e(head) > 1e-9
            || PropGeometry.rotate(pose.rodRotation, up).func_72436_e(pose.axis) > 1e-9
            || PropGeometry.rotate(pose.headRotation, up).func_72436_e(headNormal.func_216371_e()) > 1e-9
            || Math.abs(reach - jointSpan - 2.0 / 16) > 1e-9 || pose.innerOffset >= pose.outerLength) {
            throw new AssertionError("Mounting plates must fit their surfaces and the telescoping rod must cover the entire span");
        }
        PistonPose shortPose = new PistonPose(new PistonPose.Surface(foot, up),
            new PistonPose.Surface(foot.func_72441_c(0, .75, 0), up.func_216371_e()));
        if (shortPose.outerLength <= 0 || shortPose.outerLength >= 1 || shortPose.innerLength <= 0) {
            throw new AssertionError("Rod must fully retract between nearby anchors");
        }
        double[] distances = {5, 4, 2, 1, .5};
        for (int i = 0; i < distances.length; i++) {
            PistonPose compressed = new PistonPose(new PistonPose.Surface(foot, up),
                new PistonPose.Surface(foot.func_72441_c(0, distances[i], 0), up.func_216371_e()));
            double rodLength = compressed.innerOffset + compressed.innerLength;
            if (Math.abs(rodLength - distances[i] + .125) > 1e-9
                || compressed.innerOffset >= compressed.outerLength || compressed.innerLength <= 0) {
                throw new AssertionError("Both modeled rods must cover the span and stay nested while retracting");
            }
        }
        PistonAnchor before = new PistonAnchor(new BlockPos(-80, 50, 32), net.minecraft.util.Direction.SOUTH,
            new Vector3d(.25, .75, 1), true);
        PistonAnchor saved = PistonAnchor.read(before.write());
        Quaternion turn = Vector3f.field_229179_b_.func_229187_a_(90);
        PanelFrame frame = new PanelFrame(head, turn, new AxisAlignedBB(0, 0, 0, 4, 2, .5));
        Vector3d local = saved.sculpturePoint(frame);
        PistonPose.Surface base = saved.sculptureSurface(frame, local, false);
        PistonPose.Surface covered = saved.sculptureSurface(frame, local, true);
        if (!saved.block.equals(before.block) || saved.side != before.side || !saved.sculpture
            || local.func_72436_e(new Vector3d(1, 1.5, .5)) > 1e-9
            || base.point.func_72436_e(head.func_72441_c(1, -.5, 1.5)) > 1e-9
            || Math.abs(covered.point.func_72438_d(base.point) - PanelGel.THICKNESS) > 1e-9) {
            throw new AssertionError("Saved Sculpture anchors must follow resizing, rotation, translation and coating thickness");
        }
        PistonAnchor top = new PistonAnchor(before.block, net.minecraft.util.Direction.UP, new Vector3d(.5, 1, .5), true);
        PanelFrame yawed = new PanelFrame(head, Vector3f.field_229181_d_.func_229187_a_(90), frame.localBox);
        PistonPose mounted = new PistonPose(new PistonPose.Surface(foot, up), top.sculptureSurface(yawed, top.sculpturePoint(yawed), false));
        Vector3d tangent = PropGeometry.rotate(mounted.headRotation, new Vector3d(1, 0, 0));
        if (tangent.func_72436_e(new Vector3d(0, 0, -1)) > 1e-9) {
            throw new AssertionError("The head must turn with a Sculpture rotating around the mounted face normal");
        }
    }

    private static void checkPistonThickness() {
        Vector3d up = new Vector3d(0, 1, 0);
        PistonPose.Surface foot = new PistonPose.Surface(Vector3d.field_186680_a, up);
        PistonPose.Surface head = new PistonPose.Surface(new Vector3d(0, 3, 0), up.func_216371_e());
        PistonPose original = new PistonPose(foot, head);
        PistonPose thin = new PistonPose(foot, head, 4);
        PistonPose wide = new PistonPose(foot, head, 16);
        if (original.footWidth != PistonPose.DEFAULT_WIDTH || thin.footBox().func_216364_b() != .25
            || Math.abs(thin.headBox().func_216364_b() - .15) > 1e-9 || wide.footBox().func_216364_b() != 1
            || Math.abs(wide.headBox().func_216364_b() - .6) > 1e-9
            || thin.footBox().func_216360_c() != original.footBox().func_216360_c()
            || wide.headBox().func_216360_c() != original.headBox().func_216360_c()
            || !wide.headJoint.equals(original.headJoint) || thin.outerLength != original.outerLength) {
            throw new AssertionError("Piston width must resize both plates while preserving mount depth and rod length");
        }
        Vector3d from = new Vector3d(.22, 1, 0), to = new Vector3d(.22, -1, 0);
        if (thin.footHit(from, to, BlockPos.field_177992_a) != null || wide.footHit(from, to, BlockPos.field_177992_a) == null) {
            throw new AssertionError("The adjustable piston foot must use its visible width for picking");
        }
    }

    private static void checkPistonClickFaces() {
        BlockPos block = new BlockPos(-8, 62, 4);
        Vector3d corner = Vector3d.func_237491_b_(block);
        Vector3d up = new Vector3d(0, 1, 0);
        List<AxisAlignedBB> cube = Collections.singletonList(new AxisAlignedBB(0, 0, 0, 1, 1, 1));
        for (Direction side : Direction.values()) {
            Vector3d normal = Vector3d.func_237491_b_(side.func_176730_m());
            Vector3d point = corner.func_72441_c(.5, .5, .5).func_178787_e(normal.func_186678_a(.5));
            BlockRayTraceResult hit = new BlockRayTraceResult(point, side, block, false);
            ItemUseContext context = new ItemUseContext(null, null, Hand.MAIN_HAND, null, hit) {};
            BlockRayTraceResult placed = PistonAnchor.blockClick(context);
            if (placed.func_216354_b() != side || !placed.func_216350_a().equals(block) || !placed.func_216347_e().equals(point)) {
                throw new AssertionError("Piston placement must use the clicked " + side + " face and hit point from the preview");
            }
            Vector3d offset = placed.func_216347_e().func_178788_d(corner);
            Vector3d anchor = corner.func_178787_e(PistonAnchor.blockSurface(cube, placed.func_216354_b(), offset, false));
            PistonPose.Surface surface = new PistonPose.Surface(anchor, normal);
            PistonPose pose = new PistonPose(surface, surface);
            Vector3d footFace = pose.footJoint.func_178787_e(PropGeometry.rotate(pose.footRotation, new Vector3d(0, -1.0 / 16, 0)));
            Vector3d headFace = pose.headJoint.func_178787_e(PropGeometry.rotate(pose.headRotation, new Vector3d(0, 3.0 / 16, 0)));
            if (footFace.func_72436_e(point) > 1e-9 || headFace.func_72436_e(point) > 1e-9
                || PropGeometry.rotate(pose.footRotation, up).func_72436_e(normal) > 1e-9
                || PropGeometry.rotate(pose.headRotation, up).func_72436_e(normal.func_216371_e()) > 1e-9) {
                throw new AssertionError("Piston plates must sit flush and face the right way on " + side);
            }
        }
    }

    private static void checkSculptureAnimation() {
        SculptureTransform rest = SculptureTransform.DEFAULT.with(SculptureTransform.ROTATION, 1, 170);
        SculptureTransform extended = rest.with(SculptureTransform.POSITION, 0, 32).with(SculptureTransform.SIZE, 2, 32)
            .with(SculptureTransform.ROTATION, 1, -170);
        SculptureAnimation clip = SculptureAnimation.start(rest).withKey(20, extended, SculptureEasing.SMOOTHSTEP);
        CompoundNBT legacy = clip.write();
        legacy.func_82580_o("Rest");
        legacy.func_150295_c("Keys", 10).func_150305_b(0).func_82580_o("Tracks");
        CompoundNBT legacyKey = legacy.func_150295_c("Keys", 10).func_150305_b(1);
        legacyKey.func_82580_o("Tracks");
        legacyKey.func_74757_a("Ease", true);
        SculptureAnimation restored = SculptureAnimation.read(legacy, rest);
        SculptureTransform sample = restored.sample(5);
        if (!rest.sameValues(restored.sample(0)) || !extended.sameValues(restored.sample(20))
            || sample.component(SculptureTransform.POSITION, 0) != 5
            || sample.component(SculptureTransform.ROTATION, 1) != 173.125
            || restored.sample(7.5).component(SculptureTransform.SIZE, 2) % 1 == 0) {
            throw new AssertionError("Saved keys must interpolate fractional dimensions, easing and shortest rotation");
        }
        int at = restored.playhead(0, 10, true, 17);
        if (at != 7 || restored.playhead(at, 17, false, 17) != at || restored.playhead(at, 17, false, 21) != 3
            || restored.playhead(at, 17, false, 80) != 0 || restored.playhead(0, 10, true, 80) != 20) {
            throw new AssertionError("Power must hold the endpoints and reverse a running animation without resetting the playhead");
        }
        PistonAnchor end = new PistonAnchor(BlockPos.field_177992_a, Direction.SOUTH, new Vector3d(.5, .5, 1), true);
        PanelFrame frame = new PanelFrame(sample.origin(), sample.rotation(), sample.box());
        Vector3d local = end.sculpturePoint(frame);
        PistonPose.Surface mounted = end.sculptureSurface(frame, local, false);
        if (mounted.point.func_72436_e(sample.worldPoint(Vector3d.field_186680_a, local)) > 1e-9) {
            throw new AssertionError("A piston mount must sample the same interpolated transform as the Sculpture renderer");
        }
        Vector3d up = new Vector3d(0, 1, 0);
        PistonPose.Surface foot = new PistonPose.Surface(Vector3d.field_186680_a, up);
        PistonPose retracted = new PistonPose(foot, new PistonPose.Surface(new Vector3d(0, 2, 0), up.func_216371_e()));
        PistonPose extendedSleeve = new PistonPose(foot, new PistonPose.Surface(new Vector3d(0, 2.0001, 0), up.func_216371_e()));
        if (Math.abs(retracted.innerOffset - extendedSleeve.innerOffset) > .001
            || Math.abs(retracted.innerLength - extendedSleeve.innerLength) > .001) {
            throw new AssertionError("The two modeled rods must extend continuously without sleeve-count transitions");
        }
        if (!net.portalmod.common.sorted.antline.indicator.IndicatorActivated.class.isAssignableFrom(Sculpture.Tile.class)) {
            throw new AssertionError("PortalMod and PortalMod Mod must recognize Sculptures as indicator targets");
        }
    }

    private static void checkSculptureTracks() {
        int position = SculptureTransform.POSITION, rotation = SculptureTransform.ROTATION;
        int scale = SculptureTransform.SIZE, pivot = SculptureTransform.PIVOT;
        SculptureTransform rest = SculptureTransform.DEFAULT.with(pivot, 1, 10);
        SculptureTransform middle = rest.with(position, 0, 40).with(rotation, 1, 90).with(scale, 2, 80).with(pivot, 1, 30);
        SculptureTransform end = rest.with(position, 0, 80).with(rotation, 1, 160).with(scale, 2, 32).with(pivot, 1, 50);
        SculptureAnimation clip = SculptureAnimation.start(rest).withKey(20, middle).withKey(40, end)
            .withoutKey(20, position).withoutKey(20, scale).withoutKey(0, pivot);
        SculptureEasing cubic = new SculptureEasing(SculptureEasing.Curve.CUBIC, SculptureEasing.Mode.IN);
        clip = clip.withEasing(20, rotation, cubic).moveKey(20, 10, pivot);
        SculptureAnimation restored = SculptureAnimation.read(clip.write(), end);
        if (restored.hasKey(20, position) || restored.hasKey(20, scale) || restored.hasKey(20, pivot) || restored.hasKey(0, pivot)
            || !restored.hasKey(10, pivot) || !restored.hasKey(20, rotation)
            || restored.easing(20, rotation).curve != cubic.curve || restored.easing(20, rotation).mode != cubic.mode) {
            throw new AssertionError("Track removal, retiming and per-track easing must survive a save");
        }
        SculptureTransform sample = restored.sample(10);
        if (sample.component(position, 0) != 20 || sample.component(rotation, 1) != 11.25
            || sample.component(scale, 2) != 20 || sample.component(pivot, 1) != 30
            || restored.sample(0).component(pivot, 1) != 10
            || restored.sample(15).component(pivot, 1) != 30 + 20.0 / 6) {
            throw new AssertionError("Each track must interpolate between its own keys and use the saved rest as its starting value");
        }
        SculptureAnimation merged = restored.moveKey(20, 10, rotation);
        if (merged.hasKey(20, SculptureAnimation.ALL_TRACKS) || !merged.hasKey(10, pivot) || !merged.hasKey(10, rotation)
            || merged.moveKey(10, 40, rotation) != merged) {
            throw new AssertionError("Moving a key must merge compatible tracks without overwriting another key");
        }
        SculptureAnimation movedGroup = merged.moveKey(10, 15, SculptureAnimation.ALL_TRACKS);
        if (movedGroup.hasKey(10, SculptureAnimation.ALL_TRACKS) || !movedGroup.hasKey(15, pivot) || !movedGroup.hasKey(15, rotation)) {
            throw new AssertionError("Moving a shared key must retime each track at that timestamp");
        }
        SculptureAnimation edited = restored.withChangedKeys(20, restored.sample(20).with(rotation, 1, 100));
        if (edited.hasKey(20, position) || edited.hasKey(20, scale) || edited.hasKey(20, pivot)
            || edited.sample(20).component(rotation, 1) != 100) {
            throw new AssertionError("Saving an edit must not re-add deleted keys on other tracks");
        }
        SculptureAnimation staticPose = SculptureAnimation.start(rest).withoutKey(0, SculptureAnimation.ALL_TRACKS)
            .withRest(rest.with(position, 0, 24));
        SculptureAnimation saved = SculptureAnimation.read(staticPose.write(), end);
        if (!saved.times().isEmpty() || saved.sample(40).component(position, 0) != 24) {
            throw new AssertionError("An unkeyed track must keep its saved transform");
        }
    }

    private static void checkSculptureEasing() {
        SculptureTransform from = SculptureTransform.DEFAULT.with(SculptureTransform.POSITION, 0, 0);
        SculptureTransform to = from.with(SculptureTransform.POSITION, 0, 16);
        for (SculptureEasing.Curve curve : SculptureEasing.Curve.values()) {
            for (SculptureEasing.Mode mode : SculptureEasing.Mode.values()) {
                SculptureEasing easing = new SculptureEasing(curve, mode);
                SculptureAnimation saved = SculptureAnimation.start(from).withKey(20, to, easing);
                SculptureAnimation restored = SculptureAnimation.read(saved.write(), from);
                if (easing.sample(0) != 0 || easing.sample(1) != 1 || !Double.isFinite(easing.sample(.25))
                    || restored.easing(20, SculptureTransform.POSITION).curve != curve
                    || restored.easing(20, SculptureTransform.POSITION).mode != easing.mode
                    || Math.abs(restored.sample(5).component(SculptureTransform.POSITION, 0) / 16 - easing.sample(.25)) > 1e-9) {
                    throw new AssertionError("Curve and direction must survive saving and preserve exact endpoints: " + curve + " " + mode);
                }
            }
        }
        if (new SculptureEasing(SculptureEasing.Curve.CUBIC, SculptureEasing.Mode.IN).sample(.25) != .015625
            || new SculptureEasing(SculptureEasing.Curve.CUBIC, SculptureEasing.Mode.OUT).sample(.25) != .578125
            || new SculptureEasing(SculptureEasing.Curve.EXPO, SculptureEasing.Mode.IN_OUT).sample(.25) != .015625
            || Math.abs(new SculptureEasing(SculptureEasing.Curve.BOUNCE, SculptureEasing.Mode.OUT).sample(.5) - .765625) > 1e-9
            || Math.abs(new SculptureEasing(SculptureEasing.Curve.CIRC, SculptureEasing.Mode.IN).sample(.5) - (1 - Math.sqrt(.75))) > 1e-9) {
            throw new AssertionError("The direction must use the selected easing formula");
        }
        SculptureEasing back = new SculptureEasing(SculptureEasing.Curve.BACK, SculptureEasing.Mode.IN);
        SculptureTransform tiny = from.with(SculptureTransform.SIZE, 0, 1);
        SculptureTransform large = to.with(SculptureTransform.SIZE, 0, SculptureTransform.MAX_PIXELS);
        SculptureTransform overshoot = SculptureAnimation.start(tiny).withKey(20, large, back).sample(5);
        if (overshoot.component(SculptureTransform.POSITION, 0) >= 0 || overshoot.component(SculptureTransform.SIZE, 0) != 1
            || new SculptureEasing(SculptureEasing.Curve.ELASTIC, SculptureEasing.Mode.OUT).sample(.1) <= 1) {
            throw new AssertionError("Overshoot must remain visible while preserving valid Sculpture geometry");
        }
    }

    private static void checkSculpturePatterns() {
        SculpturePatterns.Layout tall = SculpturePatterns.Layout.VERTICAL_PAIR;
        SculpturePatterns.Layout wide = SculpturePatterns.Layout.HORIZONTAL_PAIR;
        SculpturePatterns.Layout square = SculpturePatterns.Layout.SQUARE;
        for (Direction face : Direction.values()) {
            boolean swappedAxes = face.func_176740_k() == Direction.Axis.X;
            int upU = swappedAxes ? 1 : 0, upV = swappedAxes ? 0 : 1;
            int acrossU = upV, acrossV = upU;
            if (SculpturePatterns.state(tall, face, 0, 0) != PanelState.BOTTOM
                || SculpturePatterns.state(tall, face, upU, upV) != PanelState.TOP
                || SculpturePatterns.state(wide, face, 0, 0) != PanelState.BOTTOM
                || SculpturePatterns.state(wide, face, acrossU, acrossV) != PanelState.TOP) {
                throw new AssertionError("Both connected pair orientations must use native half textures on every face");
            }
            if (face.func_176740_k() == Direction.Axis.Y) {
                if (SculpturePatterns.source(tall, face).func_176740_k() == Direction.Axis.Y
                    || SculpturePatterns.source(wide, face).func_176740_k() == Direction.Axis.Y
                    || SculpturePatterns.state(square, face, 0, 0) != PanelState.FLOOR_TOP_LEFT
                    || SculpturePatterns.state(square, face, 1, 1) != PanelState.FLOOR_BOTTOM_RIGHT) {
                    throw new AssertionError("Ceilings and floors must use PortalMod's floor states");
                }
                continue;
            }
            PanelState bottom = SculpturePatterns.state(square, face, 0, 0);
            PanelState top = SculpturePatterns.state(square, face, upU, upV);
            if (!bottom.isWall() || bottom.getVerticalFacing() != Direction.UP || bottom.mirrorUpDown() != top
                || bottom.mirrorLeftRight() != SculpturePatterns.state(square, face, acrossU, acrossV)
                || bottom.isLeft() != (SculpturePatterns.axis(face) == Direction.Axis.X)
                || SculpturePatterns.axis(face) == face.func_176740_k()) {
                throw new AssertionError("Sculpture wall tiles must line up with PortalMod's native connections");
            }
        }
        AxisAlignedBB box = new AxisAlignedBB(0, 0, 0, 3, 2, 1);
        SculptureSquare clicked = new SculptureSquare(Direction.NORTH, 1, 1);
        SculptureSquare group = SculpturePatterns.fit(square, clicked, 0, box, tile -> tile.u != 2);
        if (group == null || group.u != 0 || group.v != 0
            || SculpturePatterns.fit(square, clicked, 0, box, tile -> tile.u == 1) != null
            || SculpturePatterns.fit(tall, clicked, 0, box, tile -> tile.u == 1) == null) {
            throw new AssertionError("A pattern must choose one complete group of compatible neighbors");
        }
        AxisAlignedBB thin = new AxisAlignedBB(0, 0, 0, 1, 1, 2);
        SculptureSquare east = new SculptureSquare(Direction.EAST, 0, 1);
        if (SculpturePatterns.fit(tall, east, -1, thin, tile -> true) != null
            || SculpturePatterns.fit(wide, east, -1, thin, tile -> true) == null) {
            throw new AssertionError("An east-facing horizontal pair must span Z, rather than Y");
        }
    }

    private static void checkMovingEntitySupport() {
        AxisAlignedBB entity = new AxisAlignedBB(0, 0, 0, .6, 1.8, .6);
        AxisAlignedBB prop = new AxisAlignedBB(-.15, 1.8, -.15, .75, 2.7, .75);
        Vector3d walking = new Vector3d(.2, .02, 0);
        Vector3d change = PhysicsProps.supportJolt(prop, entity, walking);
        near(1.4, change.field_72450_a, "A moving entity must jostle a prop above it");
        near(0, change.field_72448_b, "Standing contact must not launch a prop upward");
        if (PhysicsProps.supportJolt(prop.func_72317_d(.2, 0, 0), entity, Vector3d.field_186680_a).field_72450_a <= 0
            || PhysicsProps.supportJolt(entity, prop, walking).func_189985_c() != 0
            || PhysicsProps.supportJolt(prop, entity, Vector3d.field_186680_a).func_189985_c() != 0
            || PhysicsProps.supportJolt(prop, entity, new Vector3d(3, 0, 0)).func_189985_c() != 0) {
            throw new AssertionError("An off-center prop must slip from an entity without disturbing riders above props");
        }
    }

    private static void checkSculptureGelSeam() throws ReflectiveOperationException {
        // Vanilla uses a separate single-axis sweep to settle after stepping up onto a ledge.
        boolean carriesCoating = false;
        for (Method method : Class.forName("dev.sableprops.mixin.EntityCollisionMixin").getDeclaredMethods()) {
            ModifyVariable hook = method.getAnnotation(ModifyVariable.class);
            if (hook != null && Arrays.asList(hook.method()).contains("func_223307_a") && hook.at().value().equals("HEAD")
                && hook.argsOnly() && hook.index() == 5) {
                carriesCoating = true;
                break;
            }
        }
        double top = 1 + PanelGel.THICKNESS;
        AxisAlignedBB feet = new AxisAlignedBB(1.1, 1.6, .25, 1.7, 3.4, .85);
        AxisAlignedBB backing = new AxisAlignedBB(1, 0, 0, 2, 1, 1);
        AxisAlignedBB coating = new AxisAlignedBB(1, 1, 0, 2, top, 1);
        Stream<AxisAlignedBB> colliders = carriesCoating ? Stream.of(backing, coating) : Stream.of(backing);
        Vector3d settled = Entity.func_223310_a(new Vector3d(0, -.7, 0), feet,
            new ReuseableStream<>(colliders.map(VoxelShapes::func_197881_a)));
        if (Math.abs(feet.field_72338_b + settled.field_72448_b - top) > 1e-6) {
            throw new AssertionError("The vanilla step-down sweep lost the Sculpture coating at the gel seam");
        }
    }

    private static void checkSculptureHistory() {
        SculptureTransform original = SculptureTransform.DEFAULT;
        SculptureTransform sized = original.with(SculptureTransform.SIZE, 1, 32);
        SculptureTransform rotated = sized.with(SculptureTransform.ROTATION, 2, 60);
        SculptureHistory history = new SculptureHistory();
        history.record(original, sized);
        history.record(sized, rotated);
        if (history.undo(rotated) != sized || history.undo(sized) != original || history.undo(original) != original) {
            throw new AssertionError("Undo must restore whole transformations in reverse order");
        }
        history.record(original, original.with(SculptureTransform.ROTATION, 2, -360));
        if (history.redo(original) != sized || history.redo(sized) != rotated) {
            throw new AssertionError("A no-op edit must preserve redo history");
        }
        history.undo(rotated);
        SculptureTransform moved = sized.with(SculptureTransform.POSITION, 0, -16);
        history.record(sized, moved);
        if (history.redo(moved) != moved || history.undo(moved) != sized) {
            throw new AssertionError("A new edit after undo must replace the redo branch");
        }
    }

    private static void checkSculptureSquares() {
        AxisAlignedBB body = new AxisAlignedBB(0, 0, 0, 3.125, .5, 4);
        net.minecraft.util.Direction up = net.minecraft.util.Direction.UP;
        SculptureSquare edge = SculptureSquare.at(body, up, new Vector3d(3.125, .5, 1.25));
        int restored = SculptureSquare.fromKey(edge.key()).key();
        AxisAlignedBB coat = edge.bounds(body, 1.0 / 16);
        if (edge.u != 3 || edge.v != 1 || restored != edge.key() || coat.func_216364_b() != .125
            || coat.func_216360_c() != .0625 || coat.func_72326_a(body)) {
            throw new AssertionError("The outer square and its gel must clip to the 2-pixel edge");
        }
        if (hasPanelsClasspath()) {
            java.util.Set<Integer> top = new java.util.HashSet<>();
            for (SculptureSquare square : SculptureSplash.footprint(body, new SculptureSquare(up, 2, 1))) {
                if (!square.exists(body)) {
                    throw new AssertionError("Gel splash cannot leave the Sculpture's geometry");
                }
                if (square.side == up) {
                    top.add(square.key());
                }
            }
            if (top.size() != 9 || !top.contains(edge.key()) || top.contains(new SculptureSquare(up, 0, 1).key())) {
                throw new AssertionError("Gel and water use the 3×3 footprint including clipped squares");
            }
        }
        if (SculptureTransform.snap(SculptureTransform.POSITION, -25) != -32
            || SculptureTransform.snap(SculptureTransform.PIVOT, 11) != 16
            || SculptureTransform.snap(SculptureTransform.SIZE, 4) != 16
            || SculptureTransform.snap(SculptureTransform.ROTATION, 42) != 45) {
            throw new AssertionError("Modifier drags must snap to blocks or 15-degree angles");
        }
        AxisAlignedBB prop = new AxisAlignedBB(-.4, -.45, -.4, .4, .45, .4);
        Vector3d normal = new Vector3d(1, 1, 0).func_72432_b();
        near(.85 / Math.sqrt(2), SculptureSpawning.outerDistance(prop, new Quaternion(0, 0, 0, 1), normal),
            "prop spawn clearance follows the Sculpture face normal");
        Vector3d hit = new Vector3d(14.25, 70.125, -6.75);
        AxisAlignedBB mob = new AxisAlignedBB(-.3, 0, -.3, .3, 1.8, .3);
        Quaternion upright = new Quaternion(0, 0, 0, 1);
        Vector3d feet = SculptureSpawning.outsideFace(hit, new Vector3d(0, 1, 0), mob, upright);
        near(0, feet.func_72438_d(hit.func_72441_c(0, .018, 0)), "spawn egg uses the clicked point on top");
        feet = SculptureSpawning.outsideFace(hit, normal, mob, upright);
        Vector3d innerCorner = feet.func_72441_c(-.3, 0, 0);
        near(.018, innerCorner.func_178788_d(hit).func_72430_b(normal), "spawn egg bounds clear a slanted face");
    }

    private static void checkPortalMount() {
        Vector3d center = new Vector3d(481.017, 52.349, -73.103);
        if (LinkedPanelPortals.moved(center, center.func_72441_c(1e-7, 0, -1e-7))
            || !LinkedPanelPortals.moved(center, center.func_72441_c(.002, 0, 0))) {
            throw new AssertionError("A mounted portal should tolerate roundoff and close on an actual shift");
        }
    }

    private static void checkSculptureRepulsionContact() {
        AxisAlignedBB body = new AxisAlignedBB(0, 0, 0, 2, 1, .5);
        SculptureSquare square = new SculptureSquare(net.minecraft.util.Direction.NORTH, 0, 0);
        Quaternion rotation = Vector3f.field_229179_b_.func_229187_a_(90);
        PanelFrame sculpture = new PanelFrame(new Vector3d(37, 16, -49), rotation, body);
        PanelFrame gel = sculpture.patch(square.bounds(body, PanelGel.THICKNESS));
        Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 0, -1)).func_72432_b();
        AxisAlignedBB surface = gel.bounds();
        Vector3d center = surface.func_189972_c();
        AxisAlignedBB standing = new AxisAlignedBB(center.field_72450_a - .3, surface.field_72337_e, center.field_72449_c - .3,
            center.field_72450_a + .3, surface.field_72337_e + 1.8, center.field_72449_c + .3);
        if (gel.surfaceNormal(standing, normal) == null || Math.abs(gel.faceGap(standing, normal)) > .0001) {
            throw new AssertionError("A Sculpture's rotated gel face must detect a player standing on its actual thin side");
        }
        if (!gel.touchesVoxelTop(standing) || gel.touchesVoxelTop(standing.func_72317_d(0, .3, 0))) {
            throw new AssertionError("Only feet touching the Sculpture's collision surface should count as support");
        }
        if (!PanelMotion.sculptureLanding(-.35, -.1, 0, false)
            || PanelMotion.sculptureLanding(-.0784, -.0784, 0, true)
            || PanelMotion.sculptureLanding(-.35, 0, 2, false)) {
            throw new AssertionError("A downward impact should bounce without propulsion or a fall counter. Walking and free fall must not");
        }
    }

    private static void checkPortalCoatingHeight() {
        java.awt.geom.Area lower = new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(-.5, -1, 1, 1));
        java.awt.geom.Area upper = new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(-.5, 0, 1, 1));
        PortalCoatingFit.Layer first = new PortalCoatingFit.Layer(lower, .0625);
        if (!Double.isNaN(PortalCoatingFit.offset(Collections.singletonList(first)))) {
            throw new AssertionError("One coated half must not lift a portal above the bare half");
        }
        if (!Double.isNaN(PortalCoatingFit.offset(Arrays.asList(first, new PortalCoatingFit.Layer(upper, 0))))) {
            throw new AssertionError("A portal footprint cannot bridge different exposed heights");
        }
        double adjustment = PortalCoatingFit.offset(Arrays.asList(first, new PortalCoatingFit.Layer(upper, .0625)));
        if (Math.abs(adjustment - .0675) > 1e-9 || PortalCoatingFit.offset(Collections.emptyList()) != 0) {
            throw new AssertionError("A full coated aperture must use its exposed plane and a bare aperture needs no lift");
        }
        double retract = PortalCoatingFit.offset(Arrays.asList(new PortalCoatingFit.Layer(lower, -.015),
            new PortalCoatingFit.Layer(upper, -.015)));
        if (Math.abs(retract + .01) > 1e-9) {
            throw new AssertionError("A portal already above the correct clearance must move back toward the gel");
        }
    }

    private static void checkPropulsionRamp() {
        for (int angle : new int[] {46, 60, 75}) {
            double radians = Math.toRadians(angle);
            if (!PanelMotion.walkableSlope(new Vector3d(0, Math.cos(radians), -Math.sin(radians)))) {
                throw new AssertionError("Incline loses ramp support at " + angle + " degrees");
            }
        }
        if (PanelMotion.walkableSlope(new Vector3d(0, 0, 1))) {
            throw new AssertionError("Walls must not become walkable ramps");
        }
        Vector3d run = new Vector3d(0, 0, .6);
        Vector3d shallow = new Vector3d(0, .94, -.342).func_72432_b();
        Vector3d steep = new Vector3d(0, 1, -1).func_72432_b();
        Vector3d launched = PanelMotion.rampVelocity(run, shallow);
        for(int angle:new int[]{-15,15,45,60,70,75}) for(double speed:new double[]{.2,.6,3}) {
            double radians=Math.toRadians(angle);
            double forward=Math.copySign(speed,angle);
            Vector3d launch=PanelMotion.rampVelocity(new Vector3d(0,0,forward),new Vector3d(0,Math.cos(radians),-Math.sin(radians)));
            near(forward*Math.tan(radians),launch.field_72448_b,"Steep ramp exit keeps the upward speed from climbing the surface");
            near(forward,launch.field_72449_c,"Ramp exit keeps forward momentum");
        }
        near(.6, launched.field_72449_c, "ramp carries forward running momentum into the air");
        if (launched.field_72448_b <= .19 || PanelMotion.rampVelocity(run, steep).field_72448_b <= launched.field_72448_b) {
            throw new AssertionError("Uphill momentum must lift the player more on a steeper ramp");
        }
        near(0, PanelMotion.rampVelocity(run.func_216371_e(), steep).field_72448_b, "running downhill stays grounded");
        Vector3d stalled = new Vector3d(0, -.0784, 0);
        near(.6 * .546, PanelMotion.slopeGroundVelocity(stalled, run, run, .546f).field_72449_c,
            "uphill steps that completed keep their horizontal velocity");
        near(0, PanelMotion.slopeGroundVelocity(stalled, run, run.func_186678_a(.3), 1).field_72449_c,
            "a wall that stopped travel does not get a velocity refund");
        Vector3d fast = new Vector3d(0, 0, 1.5);
        Vector3d retained = PanelMotion.slopeGroundVelocity(stalled, fast, fast, 1);
        if (retained.field_72449_c < 1.49) {
            throw new AssertionError("A completed fast ramp step lost its horizontal momentum: " + retained);
        }
        Vector3d pastWall = new Vector3d(0, 0, 1.4);
        if (!PanelMotion.slopeGroundVelocity(stalled, fast, pastWall, 1).equals(stalled)) {
            throw new AssertionError("A wall clipping only the end of a fast step must still stop the entity");
        }
        checkFastRampLip();
        AxisAlignedBB corner = new AxisAlignedBB(-.2, .5, 1.8, .2, 1, 2.2);
        AxisAlignedBB feet = new AxisAlignedBB(-.3, 0, -.3, .3, 1.8, .3);
        near(1, PanelFrame.sweptSupportHeight(Collections.singletonList(corner), feet, new Vector3d(1.5, 0, 2), 2),
            "a fast diagonal ramp sweep must clear the first axis before turning the corner");
        checkSteepSculptureRamp();
        checkHighSpeedRampSweep(50, 19, -1.4, 14.2);
        checkHighSpeedRampSweep(60, 0, 0, 60);
    }

    private static void checkFastRampLip() {
        PanelFrame ramp = new PanelFrame(Vector3d.field_186680_a,
            Vector3f.field_229179_b_.func_229187_a_(45),
            new AxisAlignedBB(-.5, -.06, -1, .5, .06, 1));
        AxisAlignedBB start = new AxisAlignedBB(-.3, .1, -.6, .3, 1.9, 0);
        Vector3d acrossLip = new Vector3d(0, 0, 1.5);
        if (Double.isFinite(ramp.supportHeight(start.func_191194_a(acrossLip)))) {
            throw new AssertionError("Fixture must finish beyond the ramp");
        }
        double top = ramp.bounds().field_72337_e;
        near(top, PanelFrame.sweptSupportHeight(ramp.collisionBoxes(), start, acrossLip, 1.8),
            "fast step clears the ramp lip crossed between start and end");
        AxisAlignedBB offSide = start.func_72317_d(1, 0, 0);
        if (Double.isFinite(PanelFrame.sweptSupportHeight(ramp.collisionBoxes(), offSide, acrossLip, 1.8))) {
            throw new AssertionError("A path beside the ramp must not climb it");
        }
    }

    private static void checkHighSpeedRampSweep(int angle, int yaw, double start, double speed) {
        Quaternion rotation = Vector3f.field_229181_d_.func_229187_a_(yaw);
        rotation.func_195890_a(Vector3f.field_229179_b_.func_229187_a_(-angle));
        PanelFrame ramp = new PanelFrame(Vector3d.field_186680_a, rotation,
            new AxisAlignedBB(-4, -.21875, -8, 4, .21875, 8));
        Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
        Vector3d uphill = normal.func_216372_d(-1, 0, -1).func_72432_b();
        Vector3d base = uphill.func_186678_a(start);
        AxisAlignedBB footprint = new AxisAlignedBB(-.3, 0, -.3, .3, 1.8, .3).func_191194_a(base);
        double expectedFeet = (.21875 - base.func_72430_b(normal)
            + .3 * (Math.abs(normal.field_72450_a) + Math.abs(normal.field_72449_c))) / normal.field_72448_b;
        AxisAlignedBB contact = new AxisAlignedBB(footprint.field_72340_a, expectedFeet - .5, footprint.field_72339_c,
            footprint.field_72336_d, expectedFeet + .5, footprint.field_72334_f);
        double feet = ramp.hull().support(footprint, expectedFeet - .5, expectedFeet + .5, .25);
        AxisAlignedBB body = footprint.func_72317_d(0, feet, 0);
        GelSettings helper = new GelSettings(GelVolume.centered(16), 100, 0, speed, 50);
        Vector3d motion = helper.propel(uphill.func_186678_a(speed / 20 - .10), uphill, .70);
        double rise = -motion.func_72430_b(normal) / normal.field_72448_b;
        double maximum = feet + rise + PanelMotion.rampStepTolerance(normal);
        AxisAlignedBB probe = new AxisAlignedBB(body.field_72340_a, feet - .121, body.field_72339_c,
            body.field_72336_d, maximum + .001, body.field_72334_f).func_216361_a(motion);
        double height = SculptureCollision.pathSupportHeight(ramp, body, motion, feet - .121, maximum);
        if (!Double.isFinite(height)) {
            throw new AssertionError("Ramp support disappeared at " + speed + " blocks per second");
        }
        Vector3d request = motion.func_72441_c(0, height - feet + .0002, 0);
        Vector3d travelled = SculptureCollision.reconcile(Collections.singletonList(ramp.hull()), body,
            request, true, true, java.util.function.Function.identity()).motion;
        if (travelled.func_216372_d(1, 0, 1).func_72438_d(motion) > 1e-6) {
            throw new AssertionError("Ramp collision clipped a " + speed + " blocks per second sweep at " + angle
                + " degrees: requested " + motion + ", travelled " + travelled);
        }
        double wallZ = body.field_72334_f + motion.field_72449_c * .5;
        AxisAlignedBB wall = new AxisAlignedBB(-8, feet - 1, wallZ, 8, maximum + 3, wallZ + .25);
        Vector3d stopped = SculptureCollision.reconcile(Collections.singletonList(ramp.hull()), body,
            request, true, true, candidate -> Entity.func_223310_a(candidate, body,
                new ReuseableStream<>(Stream.of(VoxelShapes.func_197881_a(wall))))).motion;
        if (stopped.field_72449_c >= motion.field_72449_c - 1e-6) {
            throw new AssertionError("A real wall must still stop a fast ramp sweep");
        }
    }

    private static void checkSteepSculptureRamp() {
        Quaternion rotation = Vector3f.field_229179_b_.func_229187_a_(-60);
        PanelFrame frame = new PanelFrame(Vector3d.field_186680_a, rotation,
            new AxisAlignedBB(-.5, -.21875, -1.46875, .5, .21875, 1.46875));
        Vector3d normal = PropGeometry.rotate(rotation, new Vector3d(0, 1, 0));
        AxisAlignedBB footprint = new AxisAlignedBB(-.3, 0, -.45, .3, 1.8, .15);
        double start = frame.hull().support(footprint, -2, 3, .25);
        AxisAlignedBB feet = footprint.func_72317_d(0, start + SculptureCollision.SKIN, 0);
        Vector3d move = new Vector3d(0, 0, .30);
        double rise = -move.func_72430_b(normal) / normal.field_72448_b;
        double top = SculptureCollision.pathSupportHeight(frame, feet, move, start - .1, start + rise + .3);
        AxisAlignedBB uphill = feet.func_191194_a(move).func_72317_d(0, top - feet.field_72338_b, 0);
        if (!Double.isFinite(top) || top <= start || !Double.isFinite(frame.hull().support(uphill, top - .01, top + .01, .25))) {
            throw new AssertionError("An uphill step must clear the steep Sculpture and find support at its destination");
        }
        double downhill = frame.hull().support(feet, start - .1, top + .001, .25);
        if (Math.abs(start - downhill) > .001 || downhill >= top) {
            throw new AssertionError("A downhill step must find the Sculpture below the destination");
        }
    }

    private static void checkPortalApproachPreservesOffset() {
        Vector3d portal = Vector3d.field_186680_a;
        Vector3d normal = new Vector3d(0, 0, 1);
        Vector3d up = new Vector3d(0, 1, 0);
        AxisAlignedBB box = new AxisAlignedBB(-0.4, -0.4, -0.4, 0.4, 0.4, 0.4);
        Vector3d from = new Vector3d(0.05, 0.3, 0.6);
        Vector3d target = new Vector3d(0.05, 0.3, -0.8);
        Vector3d goal = PortalFit.approach(from, target, box.func_191194_a(from), portal, up, normal, true);
        near(0, target.func_72438_d(goal), "a fitting crossing preserves the crosshair target");
        Vector3d outside = new Vector3d(0.34, 0.3, 0.8);
        near(0, target.func_72438_d(PortalFit.approach(outside, target, box.func_191194_a(outside), portal, up, normal, false)),
            "normal carry leaves the target alone before recovery");
        Vector3d edge = PortalFit.approach(outside, target, box.func_191194_a(outside), portal, up, normal, true);
        near(.09, edge.field_72450_a, "entry recovery pulls toward the aperture");
        near(target.field_72448_b, edge.field_72448_b, "entry recovery preserves the axis that fits");
        Vector3d exit = new Vector3d(.05, .3, .1);
        Vector3d acrossEdge = new Vector3d(.7, .3, .75);
        Vector3d guide = PortalFit.leave(exit, acrossEdge, box.func_191194_a(exit), portal, up, normal, true);
        near(.09, guide.field_72450_a, "exit recovery clears the aperture");
        near(.5, guide.field_72449_c, "exit recovery clears the full body before crossing the edge");
        Quaternion diagonal = Vector3f.field_229181_d_.func_229187_a_(35);
        Quaternion fitting = PortalFit.nearestFit(box, diagonal, up, normal);
        if (PortalFit.fits(PropGeometry.worldBounds(box, portal, diagonal), up, normal)
            || !PortalFit.fits(PropGeometry.worldBounds(box, portal, fitting), up, normal)) {
            throw new AssertionError("Recovery can turn a diagonal cube to clear the aperture");
        }
    }

    private static void checkGelHelperSettings() {
        GelSettings settings = new GelSettings(4, 150, -50, 24);
        BlockPos center = new BlockPos(100, 22, 228);
        Vector3d corner = Vector3d.func_237489_a_(center).func_72441_c(4, -4, 4);
        if (settings.volume.strength(corner, center) != 1 || settings.volume.strength(corner.func_72441_c(.001, 0, 0), center) != 0) {
            throw new AssertionError("Gel Helper range must include the corners of its cube");
        }
        Vector3d input = new Vector3d(0, 0, 1);
        Vector3d launch = settings.propel(new Vector3d(0, .2, .8), input, .7);
        if (launch.field_72449_c <= .8 || launch.field_72449_c >= .9) {
            throw new AssertionError("Default propulsion must build speed gradually from the incoming velocity: " + launch);
        }
        near(.2, launch.field_72448_b, "Gel Helper speed leaves vertical motion alone");
        near(2, settings.propel(new Vector3d(2, 0, 0), new Vector3d(1, 0, 0), .7).field_72450_a,
            "The configured top speed must preserve faster incoming momentum");
        near(1.2, settings.propel(new Vector3d(0, 0, 1.18), input, .7).field_72449_c,
            "Acceleration stops adding speed at the configured top speed");
        GelSettings careful = new GelSettings(settings.volume, 100, 0, 24, 8);
        near(.005, careful.propel(Vector3d.field_186680_a, input.func_186678_a(.25), .7).field_72449_c,
            "Partial steering scales the configured acceleration");
        try (NativeSpace space = new NativeSpace(point -> settings); PointerScope scope = new PointerScope()) {
            AxisAlignedBB floor = new AxisAlignedBB(-2, 0, -2, 2, 1, 2);
            space.createTerrain(floor, center, center, GelType.REPULSION);
            NativeSpace.Body prop = cube(space, 100, 23.48);
            prop.gravity(0);
            prop.velocity(new Vector3d(0, -8, 0));
            for (int i = 0; i < 6 && prop.velocity().field_72448_b < 0; i++) {
                space.step();
            }
            near(8 * Math.sqrt(.5), prop.velocity().field_72448_b, "Gel Helper subtracts kinetic energy from the rebound");
        }
    }

    private static void checkGelVolume() {
        BlockPos pos = new BlockPos(100, 22, 228);
        GelVolume volume = new GelVolume(12, 8, 20, -3, 2, -5, true, GelVolume.Source.NORTH);
        AxisAlignedBB bounds = volume.bounds(pos);
        Vector3d center = bounds.func_189972_c();
        near(97, bounds.field_72340_a, "Gel Helper bounds use the X offset");
        near(24, bounds.field_72338_b, "Gel Helper bounds use the Y offset");
        near(243, bounds.field_72334_f, "Gel Helper bounds use the Z offset and depth");
        near(1, volume.strength(volume.marker(bounds), pos), "the marked north face gives full effect");
        near(.5, volume.strength(center, pos), "face falloff has half effect at the center");
        near(0, volume.strength(center.func_72441_c(0, 0, 10), pos), "the opposite face gives no effect");
        near(0, volume.strength(center.func_72441_c(0, 4.01, -10), pos), "points outside the box give no effect");
        GelVolume fromCenter = new GelVolume(12, 8, 20, -3, 2, -5, true, GelVolume.Source.CENTER);
        near(1, fromCenter.strength(center, pos), "center mode gives full effect at the center");
        near(.5, fromCenter.strength(center.func_72441_c(0, 2, 0), pos), "center falloff is normalized by the height");
        near(0, fromCenter.strength(center.func_72441_c(6, 1, 0), pos), "center falloff fades out at a side face");
        GelSettings settings = new GelSettings(volume, 200, -50, 24, 12);
        GelSettings half = settings.withStrength(volume.strength(center, pos));
        near(1.5, half.jumpMultiplier(), "gradual settings blend first jump strength");
        near(Math.sqrt(.75), half.reboundMultiplier(), "gradual settings blend energy before converting it to speed");
        Vector3d regular = new Vector3d(0, 0, .6);
        Vector3d stockRamp = new Vector3d(0, 0, .7);
        near(.665, half.adjustedPropulsion(stockRamp, regular, new Vector3d(0, 0, 1), .7).field_72449_c,
            "gradual propulsion blends with the regular ramp motion");
        net.minecraft.nbt.CompoundNBT tag = new net.minecraft.nbt.CompoundNBT();
        settings.write(tag);
        GelSettings copy = GelSettings.read(tag);
        if (!copy.volume.bounds(pos).equals(bounds) || copy.volume.source != GelVolume.Source.NORTH || !copy.volume.gradual
            || copy.firstJump != 200 || copy.energy != -50 || copy.propulsionSpeed != 24 || copy.propulsionAcceleration != 12) {
            throw new AssertionError("Gel Helper NBT lost configuration");
        }
        net.minecraft.nbt.CompoundNBT previous = new net.minecraft.nbt.CompoundNBT();
        previous.func_74768_a("Radius", 7);
        previous.func_74768_a("FirstJump", 100);
        GelVolume migrated = GelSettings.read(previous).volume;
        if (migrated.width != 14 || migrated.gradual || !migrated.bounds(pos).equals(
            new AxisAlignedBB(Vector3d.func_237489_a_(pos), Vector3d.func_237489_a_(pos)).func_186662_g(7))) {
            throw new AssertionError("Old Gel Helper radii must keep their original coverage");
        }
    }
    private static void checkCarryPathsUseOnlyExplicitLinks() {
        java.util.function.UnaryOperator<String> otherEnd = entry -> entry.equals("entry") ? "exit" : "entry";
        if (!CarryRouting.between(Collections.emptyList(), Collections.emptyList(), otherEnd).isEmpty()
            || !CarryRouting.between(Collections.singletonList("entry"), Collections.singletonList("entry"), otherEnd).isEmpty()
            || !CarryRouting.between(Collections.emptyList(), Collections.singletonList("entry"), otherEnd)
                .equals(Collections.singletonList("entry"))
            || !CarryRouting.between(Collections.singletonList("entry"), Collections.singletonList("next"), otherEnd)
                .equals(Arrays.asList("exit", "next"))) {
            throw new AssertionError("Carry must follow the crosshair route and reverse only portals the body already crossed");
        }
    }

    private static void checkAdjacentPortalCarryHandoff() {
        List<String> bodyRoute = new ArrayList<>(Collections.singletonList("entry"));
        List<String> direct = Collections.emptyList();
        java.util.function.UnaryOperator<String> linked = portal -> portal.equals("entry") ? "exit" : "entry";
        if (!CarryRouting.between(bodyRoute, direct, linked).equals(Collections.singletonList("exit"))
            || !bodyRoute.equals(Collections.singletonList("entry"))) {
            throw new AssertionError("A direct carry aim must pull the physical prop back through its recorded exit");
        }
        CarryRouting.movePropThrough(bodyRoute, "exit", "entry");
        if (!bodyRoute.isEmpty() || !CarryRouting.between(bodyRoute, direct, linked).isEmpty()) {
            throw new AssertionError("Direct carry begins after the prop physically crosses the return portal");
        }
    }

    private static void checkGlassImpactSpeeds() {
        for (GelType coating : new GelType[] {GelType.NONE, GelType.REPULSION}) {
            for (double speed : new double[] {11, 15}) {
                try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
                    BlockPos floor = new BlockPos(100, 22, 228);
                    space.createTerrain(new AxisAlignedBB(-2, 0, -2, 2, 1, 2), floor);
                    NativeSpace.Body prop = cube(space, 100, 23.9);
                    prop.gravity(0);
                    space.material(prop, coating);
                    prop.velocity(new Vector3d(0, -speed, 0));
                    boolean impact = false;
                    for (int i = 0; i < 10; i++) {
                        space.step();
                        impact |= !prop.takeSurfaceImpacts().isEmpty();
                    }
                    if (impact != (speed >= PropImpacts.MIN_GLASS_SPEED)) {
                        throw new AssertionError("Glass impact speed must apply equally to coated and uncoated props");
                    }
                }
            }
        }
    }

    private static void checkTurretPhysicalOptics() {
        Quaternion upright = Rotations.upright(0);
        Quaternion tipped = Rotations.turnAround(upright, new Vector3d(1, 0, 0), 90);
        Vector3d lens = TurretAim.lensOffset(0.6, 0.75, tipped);
        near(0, lens.field_72450_a, "tipped turret lens remains centered sideways");
        near(0.44375, lens.field_72448_b, "turret lens rotates about the physical pivot");
        near(0.15, lens.field_72449_c, "turret lens rotates forward with the body");
        Vector3d from = new Vector3d(12, 6, -4).func_178787_e(lens);
        Vector3d forward = TurretAim.forward(tipped);
        if (!TurretAim.inView(from, forward, from.func_72441_c(0, -4, 0), 32)
            || TurretAim.inView(from, forward, from.func_72441_c(0, 0, 4), 32)
            || TurretAim.inView(from, forward, from.func_72441_c(0, -33, 0), 32)) {
            throw new AssertionError("The turret sees targets in its physical cone and range");
        }
        Vector3d modelAim = Rotations.rotateBetween(tipped, upright, forward);
        near(0, modelAim.func_72438_d(TurretAim.forward(upright)), "beam direction points the model forward in local space");
    }

    private static void checkFallingTurretAim() {
        Quaternion tipped = Rotations.turnAround(Rotations.upright(37), new Vector3d(1, 0, 0), 77);
        Vector3d forward = PropGeometry.rotate(tipped, new Vector3d(0, 0, -1)).func_72432_b();
        Random random = new Random(11);
        Vector3d first = TurretBurst.direction(tipped, random);
        boolean varied = false;
        for (int i = 0; i < 100; i++) {
            Vector3d shot = TurretBurst.direction(tipped, random);
            if (shot.func_72430_b(forward) < 0.6 || Math.abs(shot.func_72433_c() - 1) > 1e-5) {
                throw new AssertionError("Falling turret fired outside its rotating view cone");
            }
            varied |= shot.func_72436_e(first) > 0.1;
        }
        if (!varied) {
            throw new AssertionError("Falling turret kept firing in one direction");
        }
    }

    private static void checkTurretTopImpact() {
        if (!turretTippedAfterDrop(9, true, true)) {
            throw new AssertionError("A fast, centered prop drop must knock the turret over");
        }
        if (turretTippedAfterDrop(2, true, true)) {
            throw new AssertionError("A gently placed prop must leave the turret standing");
        }
        if (turretTippedAfterDrop(9, false, true) || turretTippedAfterDrop(9, true, false)) {
            throw new AssertionError("Held objects must not trigger a toppling impulse");
        }
    }

    private static boolean turretTippedAfterDrop(double speed, boolean looseProp, boolean looseTurret) {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            space.createTerrain(new AxisAlignedBB(-4, 0, -4, 4, 1, 4), BlockPos.field_177992_a);
            NativeSpace.Body turret = space.createProp(new Vector3d(0, 1.62, 0),
                new AxisAlignedBB(-.25, -.6, -.25, .25, .6, .25), Rotations.upright(0), Vector3d.field_186680_a);
            for (int i = 0; i < 30; i++) {
                space.step();
            }
            turret.canTopple(looseTurret);
            NativeSpace.Body prop = space.createProp(turret.center().func_72441_c(0, 1.10, 0),
                new AxisAlignedBB(-.4, -.4, -.4, .4, .4, .4), Rotations.upright(0), new Vector3d(0, -speed, 0));
            prop.free(looseProp);
            for (int i = 0; i < 90; i++) {
                space.step();
            }
            return Rotations.tipped(turret.rotation());
        }
    }

    private static void checkSculptureCoatingCollision() {
        PanelFrame frame = new PanelFrame(Vector3d.field_186680_a, new Quaternion(0, 0, 0, 1),
            new AxisAlignedBB(0, 0, 0, 1, 1, .0625));
        PanelMotion.Sweep coating = new PanelMotion.Sweep(frame, frame);
        coating.sculpture = true;
        coating.outward = new Vector3d(0, 0, 1);
        if (!coating.collisionBoxes(new AxisAlignedBB(-1, -1, -1, 2, 2, 2)).isEmpty()) {
            throw new AssertionError("Sculpture coating must not add a second solid hull that pushes entities at tile seams");
        }
        coating.outward = null;
        if (coating.collisionBoxes(new AxisAlignedBB(-1, -1, -1, 2, 2, 2)).isEmpty()) {
            throw new AssertionError("Removing duplicate gel collision must preserve the Sculpture body");
        }
    }

    private static void checkHeldPredictionAndGelCompat() {
        if (GelPortalability.conversion(new net.minecraft.util.ResourceLocation("portalmodadditions", "conversion_gel")) != 1
            || GelPortalability.conversion(new net.minecraft.util.ResourceLocation("portalmod_mod", "conversion_gel")) != 1
            || GelPortalability.conversion(new net.minecraft.util.ResourceLocation("portalmod_mod", "reverse_conversion_gel")) != -1
            || GelPortalability.conversion(new net.minecraft.util.ResourceLocation("unrelated", "conversion_gel")) != 0) {
            throw new AssertionError("Conversion compatibility must recognize both supported gels and preserve reverse conversion");
        }
        PropPose held = new PropPose(new Vector3d(10, 5, 2), new Quaternion(0, 0, 0, 1),
            Vector3d.field_186680_a, 5, false, 0, new Vector3d(1, 0, 0));
        PropPose decoded = PropPose.decode(held.encode());
        Vector3d originalForward = new Vector3d(0, 0, 1);
        Vector3d predictedForward = PropGeometry.rotate(decoded.predictHeldYaw(90).rotation, originalForward);
        near(1, Math.abs(predictedForward.field_72448_b), "held yaw follows the portal-transformed up axis");
        near(0, predictedForward.field_72450_a, "prediction does not rotate around untransformed world up");
        near(10, decoded.predictHeldYaw(90).feet.field_72450_a, "prediction preserves the authoritative prop position");
        PropPose recovering = new PropPose(held.feet, held.rotation, held.carryOffset, 5, true, 0, held.carryUp);
        if (recovering.predictHeldYaw(90) != recovering) {
            throw new AssertionError("Recovery must use the physical rotation instead of local hold prediction");
        }
        PropPose next = new PropPose(held.feet, held.rotation, held.carryOffset, 6, false, 90, new Vector3d(0, 1, 0));
        if (held.interpolate(next, .5f) != next) {
            throw new AssertionError("Prediction metadata must not interpolate across a physical portal crossing");
        }
        CarryMotion.Recovery recovery = new CarryMotion.Recovery();
        if (recovery.update(4.9, 3, 1, 2) || !recovery.update(5, 3, 2, 2)) {
            throw new AssertionError("High-speed recovery must extend the three-block threshold by the release allowance");
        }
    }

    private static void checkNestedViewCulling() {
        net.minecraft.util.math.vector.Matrix4f identity = new com.mojang.blaze3d.matrix.MatrixStack()
            .func_227866_c_().func_227870_a_();
        AxisAlignedBB here = new AxisAlignedBB(-.1, -.1, -.1, .1, .1, .1);
        AxisAlignedBB distant = here.func_72317_d(10, 0, 0);
        dev.sableprops.client.RenderViewCulling.reset();
        dev.sableprops.client.RenderViewCulling.push(identity, identity, Vector3d.field_186680_a);
        if (!dev.sableprops.client.RenderViewCulling.visible(here) || dev.sableprops.client.RenderViewCulling.visible(distant)) {
            throw new AssertionError("World culling must retain visible geometry and reject off-screen bounds");
        }
        dev.sableprops.client.RenderViewCulling.push(identity, identity, new Vector3d(10, 0, 0));
        if (!dev.sableprops.client.RenderViewCulling.visible(distant) || dev.sableprops.client.RenderViewCulling.visible(here)) {
            throw new AssertionError("A portal view must use its own camera instead of the outer world's culling");
        }
        dev.sableprops.client.RenderViewCulling.pop();
        if (!dev.sableprops.client.RenderViewCulling.visible(here) || dev.sableprops.client.RenderViewCulling.visible(distant)) {
            throw new AssertionError("Leaving a portal view must restore the outer frustum");
        }
        dev.sableprops.client.RenderViewCulling.pop();
        if (!dev.sableprops.client.RenderViewCulling.visible(distant)) {
            throw new AssertionError("Menu previews outside world rendering must bypass world culling");
        }
    }

    private static void checkCarryAssist() {
        Vector3d error = new Vector3d(1, 0, 0);
        CarryMotion.Recovery recovery = new CarryMotion.Recovery();
        if (recovery.update(2.99, 2.5, 1) || !recovery.update(3, 2.5, 2)
            || !recovery.update(2.5, 1.1, 3) || recovery.update(1.5, 0.4, 4)
            || !recovery.update(3.5, 2.5, 5) || recovery.update(3.4, 2.3, 15)
            || recovery.update(3.2, 2.2, 16) || recovery.update(2.7, 1.5, 17)
            || !recovery.update(3.1, 2.4, 18)) {
            throw new AssertionError("Catch-up must trigger at three blocks, finish near the goal, and rearm after coming back");
        }
        near(16, CarryMotion.springVelocity(error, false).field_72450_a, "ordinary carry pull");
        near(28, CarryMotion.springVelocity(error, true).field_72450_a, "catch-up pull during the action");
        near(4, CarryRouting.MAX_DISTANCE + CarryMotion.rangeAllowance(0, 0), "ordinary release at four blocks");
        near(4, CarryRouting.MAX_DISTANCE + CarryMotion.rangeAllowance(0, -100), "closing speed cannot lower the release distance");
        near(6, CarryRouting.MAX_DISTANCE + CarryMotion.rangeAllowance(0, 30), "high separation speed adds at most two blocks");
        near(4.75, CarryRouting.MAX_DISTANCE + CarryMotion.rangeAllowance(1, 0), "extra range returns gradually");

    }

    private static void checkCarryStepIsBounded() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            NativeSpace.Body prop = cube(space, 100, 25);
            prop.gravity(0);
            prop.hold(new Vector3d(104, 25, 228), new Quaternion(0, 0, 0, 1), true);
            space.step();
            double movement = prop.center().field_72450_a - 100;
            if (!(movement > 0 && movement < 0.7)) {
                throw new AssertionError("Carry moved " + movement + " blocks in one physics step");
            }
        }
    }

    private static void checkHolderPortalRoute() {
        List<String> route = new ArrayList<>();
        CarryRouting.movePropThrough(route, "wall", "floor");
        CarryRouting.moveHolderThrough(route, "wall", "floor");
        if (!route.isEmpty()) {
            throw new AssertionError("The holder followed the prop through, but the route still crosses a portal: " + route);
        }
        CarryRouting.moveHolderThrough(route, "floor", "wall");
        if (!route.equals(Collections.singletonList("wall"))) {
            throw new AssertionError("The holder crossed first, but the path back to the prop was lost: " + route);
        }
        CarryRouting.movePropThrough(route, "floor", "wall");
        if (!route.isEmpty()) {
            throw new AssertionError("The prop followed the holder back, but the route still crosses a portal: " + route);
        }
    }

    private static void checkCarryRouteReturn() {
        if (!CarryRouting.pullsBackThrough(Collections.singletonList("entry"), Collections.emptyList(),
                Collections.singletonList("entry"))
            || CarryRouting.pullsBackThrough(Collections.singletonList("entry"), Collections.emptyList(),
                Collections.emptyList())
            || CarryRouting.pullsBackThrough(Arrays.asList("entry", "second"), Collections.singletonList("entry"),
                Arrays.asList("entry", "unrelated"))) {
            throw new AssertionError("Backing up through the same aperture should release the saved route");
        }
    }

    private static void checkGelMask() {
        int base = 0xff080808;
        int gel = 0xff6611;
        if (GelNoise.composite(base, gel, 255) != 0xff0e4ab5
            || GelNoise.composite(0x05080808, gel, 255) != 0x05080808
            || GelNoise.composite(base, gel, 0) != base
            || Arrays.equals(GelNoise.pattern(83), GelNoise.pattern(84))) {
            throw new AssertionError("Gel noise must use the gel tint and clip against the original alpha");
        }
    }

    private static void checkRestingCoatedLaunch() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            space.createTerrain(new AxisAlignedBB(-3, 0, -3, 3, 1, 3), new BlockPos(100, 22, 228));
            NativeSpace.Body prop = cube(space, 100, 23.5);
            for (int i = 0; i < 180; i++) {
                space.step();
            }
            double floor = prop.center().field_72448_b;
            near(0, prop.velocity().field_72448_b, "cube was resting before coating");
            space.material(prop, GelType.REPULSION);
            space.step();
            if (prop.velocity().field_72448_b < 15) {
                throw new AssertionError("Coating did not launch a resting cube on the next step: " + prop.velocity());
            }
            double peak = floor;
            for (int i = 0; i < 45; i++) {
                space.step();
                peak = Math.max(peak, prop.center().field_72448_b);
            }
            near(5, peak - floor, "newly coated cube rose five blocks");
        }
    }

    private static void checkRepeatedCoatedBounce() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            space.createTerrain(new AxisAlignedBB(-3, 0, -3, 3, 1, 3), new BlockPos(100, 22, 228));
            NativeSpace.Body prop = cube(space, 100, 24);
            space.material(prop, GelType.REPULSION);
            prop.velocity(new Vector3d(0, -14, 0));
            int bounces = 0;
            double previous = -14;
            double launch = Double.NaN;
            double peak = 0;
            for (int i = 0; i < 310; i++) {
                space.step();
                double speed = prop.velocity().field_72448_b;
                double height = prop.center().field_72448_b;
                if (previous < -1 && speed > 1) {
                    launch = peak = height;
                } else if (Double.isFinite(launch)) {
                    peak = Math.max(peak, height);
                    if (speed <= 0) {
                        near(5, peak - launch, "Height of coated cube floor rebound " + ++bounces);
                        launch = Double.NaN;
                    }
                }
                previous = speed;
            }
            if (bounces < 4) {
                throw new AssertionError("Coated cube stopped after " + bounces + " bounces");
            }
        }
    }

    private static void checkPropulsionSeams(GelType surface, GelType coating) {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            for (int x = 96; x < 113; x++) {
                BlockPos tile = new BlockPos(x, 22, 227);
                space.createTerrain(new AxisAlignedBB(0, 0, 0, 1, 1, 1), tile, tile, surface);
            }
            NativeSpace.Body prop = space.createProp(new Vector3d(100.22, 23.44, 227.5),
                new AxisAlignedBB(-0.4, -0.4, -0.4, 0.4, 0.4, 0.4),
                Vector3f.field_229183_f_.func_229187_a_(4), new Vector3d(7, 0, 0));
            space.material(prop, coating);
            for (int i = 0; i < 78; i++) {
                space.step();
            }
            if (prop.velocity().field_72450_a < 5.8 || prop.center().field_72448_b > 23.46) {
                throw new AssertionError("Propulsion floor seams interrupted sliding: " + prop.center() + " " + prop.velocity());
            }
        }
    }

    private static void checkRepulsionSurfaceEdge() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            BlockPos floor = new BlockPos(100, 22, 228);
            space.createTerrain(new AxisAlignedBB(-2, 0, -2, 2, 1, 2), floor, floor, GelType.REPULSION);
            NativeSpace.Body prop = space.createProp(new Vector3d(100, 23.65, 228),
                new AxisAlignedBB(-0.4, -0.4, -0.4, 0.4, 0.4, 0.4),
                Vector3f.field_229183_f_.func_229187_a_(28), new Vector3d(0, -12, 0));
            prop.gravity(0);
            for (int i = 0; i < 5 && prop.velocity().field_72448_b <= 0; i++) {
                space.step();
            }
            near(12, prop.velocity().field_72448_b, "Repulsion Gel returned a corner hit's incoming speed");
            if (prop.spin().func_72433_c() > 1.08) {
                throw new AssertionError("Repulsion Gel induced too much spin on a corner hit: " + prop.spin());
            }
        }
    }

    private static void checkRepulsionSurface() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            BlockPos floor = new BlockPos(100, 22, 228);
            space.createTerrain(new AxisAlignedBB(-2, 0, -2, 2, 1, 2), floor, floor, GelType.REPULSION);
            NativeSpace.Body prop = cube(space, 100, 23.48);
            prop.gravity(0);
            prop.velocity(new Vector3d(0, -8, 0));
            for (int i = 0; i < 4 && prop.velocity().field_72448_b < 0; i++) {
                space.step();
            }
            near(8, prop.velocity().field_72448_b, "Repulsion Gel returned incoming speed");
        }
    }

    private static void checkRepeatedGelSurfaceHeight() {
        checkRepeatedGelSurfaceHeight(3, 5);
        checkRepeatedGelSurfaceHeight(8, 8);
    }

    private static void checkRepeatedGelSurfaceHeight(double dropHeight, double expectedHeight) {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            BlockPos floor = new BlockPos(100, 22, 228);
            space.createTerrain(new AxisAlignedBB(-3, 0, -3, 3, 1, 3), floor, floor, GelType.REPULSION);
            double rest = 23.415625;
            NativeSpace.Body prop = cube(space, 100, rest + dropHeight);
            double peak = Double.NaN;
            int bounces = 0;
            for (int step = 0; step < 650; step++) {
                space.step();
                double height = prop.center().field_72448_b;
                if (prop.takeGelRebound()) {
                    peak = height;
                } else if (Double.isFinite(peak)) {
                    peak = Math.max(peak, height);
                    if (prop.velocity().field_72448_b <= 0) {
                        near(expectedHeight, peak - rest, "Uncoated cube's gel block rebound " + ++bounces);
                        peak = Double.NaN;
                    }
                }
            }
            if (bounces < 5) {
                throw new AssertionError("Repulsion Gel block stopped rebounding after " + bounces + " jumps");
            }
        }
    }

    private static void checkCoatedEdge() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            space.createTerrain(new AxisAlignedBB(0, -2, -2, 1, 2, 2), new BlockPos(101, 25, 228));
            NativeSpace.Body prop = space.createProp(new Vector3d(100.35, 25, 228),
                new AxisAlignedBB(-0.4, -0.4, -0.4, 0.4, 0.4, 0.4),
                Vector3f.field_229181_d_.func_229187_a_(28), new Vector3d(1, 0, 0));
            prop.gravity(0);
            space.material(prop, GelType.REPULSION);
            for (int i = 0; i < 16 && prop.velocity().field_72450_a >= 0; i++) {
                space.step();
            }
            near(-17.89, prop.velocity().field_72450_a, "Coated cube bounced from its rotated edge into a wall");
            if (prop.spin().func_72433_c() > 1.08) {
                throw new AssertionError("Repulsion coating induced too much spin on an edge hit: " + prop.spin());
            }
        }
    }

    private static void checkPropulsionSurface() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            BlockPos floor = new BlockPos(100, 22, 228);
            space.createTerrain(new AxisAlignedBB(-2, 0, -2, 12, 1, 2), floor, floor, GelType.PROPULSION);
            NativeSpace.Body prop = cube(space, 100, 23.42);
            prop.velocity(new Vector3d(8, 0, 0));
            for (int i = 0; i < 45; i++) {
                space.step();
            }
            if (prop.velocity().field_72450_a < 7.2) {
                throw new AssertionError("Propulsion Gel slowed the cube to " + prop.velocity());
            }
        }
    }

    private static void checkRayAndTilt() {
        AxisAlignedBB cube = new AxisAlignedBB(-0.4, -0.4, -0.4, 0.4, 0.4, 0.4);
        Quaternion yaw = Vector3f.field_229181_d_.func_229187_a_(45);
        Vector3d from = new Vector3d(0.52, 0, -2);
        Vector3d to = new Vector3d(0.52, 0, 2);
        if (cube.func_216365_b(from, to).isPresent() || !PropGeometry.clip(cube, Vector3d.field_186680_a, yaw, from, to).isPresent()) {
            throw new AssertionError("A rotated cube corner should block a beam outside the original entity box");
        }
        if (Rotations.tipped(Vector3f.field_229181_d_.func_229187_a_(170))
            || Rotations.tipped(Vector3f.field_229179_b_.func_229187_a_(59))
            || !Rotations.tipped(Vector3f.field_229179_b_.func_229187_a_(-60))) {
            throw new AssertionError("Turret shutdown must use 60 degrees of tilt independently of yaw");
        }
    }

    private static void checkCarrySpring() {
        try (NativeSpace space = new NativeSpace(); PointerScope scope = new PointerScope()) {
            NativeSpace.Body wall = space.createTerrain(new AxisAlignedBB(0, -1, -1, 1, 2, 2), new BlockPos(105, 25, 228));
            NativeSpace.Body prop = cube(space, 103, 25);
            prop.gravity(0);
            Quaternion target = Vector3f.field_229181_d_.func_229187_a_(32);
            for (int i = 0; i < 45; i++) {
                prop.hold(new Vector3d(105.8, 25, 228), target, true);
                space.step();
            }
            if (!(prop.center().field_72450_a < 104.67)) {
                throw new AssertionError("The carry spring pulled the cube through a wall: " + prop.center());
            }
            for (int i = 0; i < 55; i++) {
                prop.hold(new Vector3d(103, 25, 228), target, false);
                space.step();
            }
            near(103, prop.center().field_72450_a, "carry spring reached its unblocked position");
            near(target.func_195891_b(), prop.rotation().func_195891_b(), "carry spring returned to its target angle");
            space.remove(prop);
            space.remove(wall);
        }
    }

    private static void checkSnapshots() {
        Quaternion a = new Quaternion(0, 0, 0, 1);
        Quaternion b = Vector3f.field_229181_d_.func_229187_a_(90);
        PropPose from = new PropPose(new Vector3d(100, 23, 228), a, Vector3d.field_186680_a, 1, false);
        PropPose to = PropPose.decode(new PropPose(new Vector3d(102, 23, 228), b, Vector3d.field_186680_a, 1, true).encode());
        PropPose half = from.interpolate(to, 0.5f);
        near(101, half.feet.field_72450_a, "snapshot position interpolation");
        near(Math.sin(Math.PI / 8), half.rotation.func_195891_b(), "snapshot angle interpolation");
        if (!half.recoveringCarry) {
            throw new AssertionError("Client pose must switch to the server body during carry catch-up");
        }
        PropPose exit = new PropPose(new Vector3d(162, 23, 228), a, Vector3d.field_186680_a, 2, false);
        near(162, to.interpolate(exit, 0.5f).feet.field_72450_a, "portal snapshots snap to the exit");
    }

    private static NativeSpace.Body cube(NativeSpace space, double x, double y) {
        return space.create(new AxisAlignedBB(x - 0.4, y - 0.4, 227.6, x + 0.4, y + 0.4, 228.4),
            Box3D.b3_dynamicBody, new Quaternion(0, 0, 0, 1), Vector3d.field_186680_a);
    }

    private static void near(double expected, double actual, String description) {
        if (!(Math.abs(expected - actual) < 0.1)) {
            throw new AssertionError(description + " expected " + expected + " and got " + actual);
        }
    }
}
