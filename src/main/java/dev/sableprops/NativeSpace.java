package dev.sableprops;

import cc.modlabs.box3d.b3BodyDef;
import cc.modlabs.box3d.b3BodyId;
import cc.modlabs.box3d.b3BoxHull;
import cc.modlabs.box3d.b3ContactData;
import cc.modlabs.box3d.b3ContactEvents;
import cc.modlabs.box3d.b3ContactHitEvent;
import cc.modlabs.box3d.b3Manifold;
import cc.modlabs.box3d.b3Matrix3;
import cc.modlabs.box3d.b3Pos;
import cc.modlabs.box3d.b3PreSolveFcn;
import cc.modlabs.box3d.b3Quat;
import cc.modlabs.box3d.b3RestitutionCallback;
import cc.modlabs.box3d.b3ShapeDef;
import cc.modlabs.box3d.b3ShapeId;
import cc.modlabs.box3d.b3Vec3;
import cc.modlabs.box3d.b3WorldId;
import cc.modlabs.box3d.b3WorldTransform;
import cc.modlabs.box3d.global.Box3D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.Direction.Axis;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import org.bytedeco.javacpp.Pointer;
import org.bytedeco.javacpp.PointerScope;

final class NativeSpace implements AutoCloseable {
    static final int STEPS_PER_TICK = 3;
    static final double TICKS_PER_SECOND = 20;
    static final double MAX_SPEED = 120;
    private static final float GRAVITY = 32f;
    private static final int SOLVER_SUBSTEPS = 4;
    private static final float STEP_SECONDS = (float) (1 / (TICKS_PER_SECOND * STEPS_PER_TICK));
    private static final float PROP_DRAG = 0.12f;
    private static final float DEFAULT_FRICTION = 0.62f;
    private static final double CHAIR_BOTTOM_FRICTION = 0.54;
    private static final double TERRAIN_TOP_CLEARANCE = 1.0 / 64;
    private static final double COATED_BOUNCE_HEIGHT = 5.0;
    private static final double COATED_BOUNCE_SPEED = Math.sqrt(2 * GRAVITY * COATED_BOUNCE_HEIGHT);
    private static final double TURRET_TOP_IMPACT_SPEED = 8;
    private static final Vector3d UP = new Vector3d(0, 1, 0);
    private static final double SEAM_TOLERANCE = 1e-5;
    private static final Direction[] SIDES = Direction.values();
    private static final Axis[] AXES = Axis.values();

    private final b3WorldId world;
    private final Function<Vector3d, GelSettings> gelSettings;
    private final Map<Integer, Terrain> terrainShapes = new HashMap<>();
    private final Map<BlockPos, List<Terrain>> terrainCells = new HashMap<>();
    private final Map<Integer, Body> bodies = new HashMap<>();
    private final Map<Body, Rebound> rebounds = new HashMap<>();
    private int repulsionShapes;
    private final Map<Integer, Set<BlockPos>> portalOpenings = new HashMap<>();
    private final Map<Integer, List<PortalEntity>> linkedOpenings = new HashMap<>();
    private final Map<Integer, Set<Integer>> ignoredProxies = new HashMap<>();
    private final b3PreSolveFcn filter = new b3PreSolveFcn() {
        @Override
        public boolean call(b3ShapeId a, b3ShapeId b, b3Pos point, b3Vec3 normal, Pointer context) {
            return collides(a.index1(), b.index1(), point, normal, -1)
                && collides(b.index1(), a.index1(), point, normal, 1);
        }
    };
    private final b3RestitutionCallback restitution = new b3RestitutionCallback() {
        @Override
        public float call(float a, long materialA, float b, long materialB) {
            return ordinaryRestitution(materialA) && ordinaryRestitution(materialB) ? Math.max(a, b) : 0;
        }
    };

    private static boolean ordinaryRestitution(long material) {
        return material == GelType.NONE.ordinal() || material == GelType.FRICTIONLESS.ordinal();
    }

    NativeSpace() {
        this(point -> GelSettings.DEFAULT);
    }

    NativeSpace(Function<Vector3d, GelSettings> gelSettings) {
        this.gelSettings = gelSettings;
        try (PointerScope scope = new PointerScope()) {
            world = Box3D.b3CreateWorld(Box3D.b3DefaultWorldDef().gravity(new b3Vec3().y(-GRAVITY)));
            world.retainReference();
            Box3D.b3World_SetMaximumLinearSpeed(world, (float) MAX_SPEED);
            Box3D.b3World_SetHitEventThreshold(world, 0.05f);
            Box3D.b3World_SetPreSolveCallback(world, filter, null);
            Box3D.b3World_SetRestitutionCallback(world, restitution);
        }
    }

    Body createTerrain(AxisAlignedBB localBounds, BlockPos block) {
        return createTerrain(localBounds, block, block, GelType.NONE);
    }

    Body createTerrain(AxisAlignedBB localBounds, BlockPos cell, BlockPos backing, GelType material) {
        AxisAlignedBB worldBounds = new AxisAlignedBB(localBounds.field_72340_a, localBounds.field_72338_b,
            localBounds.field_72339_c, localBounds.field_72336_d, localBounds.field_72337_e + TERRAIN_TOP_CLEARANCE,
            localBounds.field_72334_f).func_72317_d(cell.func_177958_n(), cell.func_177956_o(), cell.func_177952_p());
        Body body = create(worldBounds, Box3D.b3_staticBody, null, null);
        body.gelTerrain = !cell.equals(backing);
        Terrain terrain = new Terrain(body, cell, backing, worldBounds);
        terrainShapes.put(body.shape, terrain);
        terrainCells.computeIfAbsent(cell, ignored -> new ArrayList<>()).add(terrain);
        material(body, material);
        return body;
    }

    Body create(AxisAlignedBB bounds, int type, Quaternion rotation, Vector3d velocity) {
        Vector3d center = bounds.func_189972_c();
        return create(center, bounds.func_191194_a(center.func_216371_e()), type, rotation, velocity);
    }

    Body createProp(Vector3d center, AxisAlignedBB local, Quaternion rotation, Vector3d velocity) {
        return create(center, local, Box3D.b3_dynamicBody, rotation, velocity);
    }

    Body createMovingPanel(PanelFrame frame) {
        return create(frame.center, frame.localBox, Box3D.b3_kinematicBody, frame.rotation, null);
    }

    Body createMovingPanel(PanelFrame frame, BlockPos owner) {
        Body body = createMovingPanel(frame);
        body.panelOwner = owner;
        return body;
    }

    Body createLinkedPanelPart(PanelFrame frame, BlockPos owner) {
        Body body = createMovingPanel(frame);
        body.linkedOwner = owner;
        return body;
    }

    private Body create(Vector3d center, AxisAlignedBB bounds, int type, Quaternion rotation, Vector3d velocity) {
        try (PointerScope scope = new PointerScope()) {
            boolean dynamic = type == Box3D.b3_dynamicBody;
            b3BodyDef definition = Box3D.b3DefaultBodyDef().type(type)._position(position(center));
            if (rotation != null) {
                definition.rotation(quaternion(rotation));
            }
            if (dynamic) {
                definition.linearVelocity(vector(velocity)).isBullet(true)
                    .linearDamping(PROP_DRAG).angularDamping(0.35f).enableContactRecycling(false);
            }
            b3BodyId id = Box3D.b3CreateBody(world, definition);
            b3BoxHull hull = hull(bounds);
            b3ShapeDef shapeDefinition = Box3D.b3DefaultShapeDef().density(1f).enablePreSolveEvents(dynamic)
                .enableHitEvents(dynamic);
            shapeDefinition.baseMaterial().friction(DEFAULT_FRICTION).restitution(dynamic ? 0.08f : 0f);
            b3ShapeId shape = Box3D.b3CreateHullShape(id, shapeDefinition, hull.base());
            int shapeIndex = shape.index1();
            id.retainReference();
            shape.retainReference();
            Body body = new Body(id, shape, dynamic, bounds);
            bodies.put(shapeIndex, body);
            return body;
        }
    }

    private static b3BoxHull hull(AxisAlignedBB bounds) {
        return Box3D.b3MakeOffsetBoxHull((float) (bounds.func_216364_b() * .5), (float) (bounds.func_216360_c() * .5),
            (float) (bounds.func_216362_d() * .5), vector(bounds.func_189972_c()));
    }

    void remove(Body body) {
        Terrain terrain = terrainShapes.remove(body.shape);
        if (terrain != null) {
            List<Terrain> cell = terrainCells.get(terrain.cell);
            cell.remove(terrain);
            if (cell.isEmpty()) {
                terrainCells.remove(terrain.cell);
            }
        }
        portalOpenings.remove(body.shape);
        linkedOpenings.remove(body.shape);
        ignoredProxies.remove(body.shape);
        bodies.remove(body.shape);
        if (body.material == GelType.REPULSION) {
            repulsionShapes--;
        }
        Box3D.b3DestroyBody(body.id);
        body.release();
    }

    void step() {
        for (Body body : bodies.values()) {
            if (body.dynamic) {
                if(body.buttonNormal!=null) body.alignCube();
                body.incoming = body.velocity();
                body.flightInterrupted = false;
                body.trackApex();
                if (body.gravityDirection != Direction.DOWN && body.gravityScale > 0) {
                    Vector3d force = body.gravityUp.func_186678_a(-GRAVITY * body.gravityScale * Box3D.b3Body_GetMass(body.id));
                    Box3D.b3Body_ApplyForceToCenter(body.id, vector(force), false);
                }
                if (repulsionShapes > 0) {
                    body.incomingSpin = body.spin();
                }
            }
        }
        Box3D.b3World_Step(world, STEP_SECONDS, SOLVER_SUBSTEPS);
        b3ContactEvents events = Box3D.b3World_GetContactEvents(world);
        for (int index = 0; index < events.hitCount(); index++) {
            b3ContactHitEvent hit = events.hitEvents().position(index);
            Body a = bodies.get(hit.shapeIdA().index1());
            Body b = bodies.get(hit.shapeIdB().index1());
            if (a != null && b != null) {
                Vector3d normal = fromVector(hit.normal());
                recordPlayerImpact(a, b, normal.func_216371_e());
                recordPlayerImpact(b, a, normal);
                recordSurfaceImpact(a, b, normal.func_216371_e(), hit.approachSpeed());
                recordSurfaceImpact(b, a, normal, hit.approachSpeed());
                recordTurretImpact(a, b, normal.func_216371_e(), hit);
                recordTurretImpact(b, a, normal, hit);
                considerImpact(a, b, normal.func_216371_e());
                considerImpact(b, a, normal);
            }
        }
        for (Body body : bodies.values()) {
            if (body.chair && body.material == GelType.NONE && Box3D.b3Body_IsAwake(body.id)) {
                reduceChairBottomFriction(body);
            }
            Rebound rebound = rebounds.get(body);
            if (body.flightInterrupted && (rebound == null || !rebound.elasticFloor)) {
                body.resetFlight();
            }
            if (rebound != null) {
                rebound(body, rebound);
            } else if (body.dynamic && body.free && body.material == GelType.REPULSION) {
                launchFromRest(body);
            } else if (body.dynamic && body.free && body.limitPropulsion) {
                limitPropulsion(body);
            }
            if (body.turretImpact != null) {
                toppleTurret(body, body.turretImpact);
                body.turretImpact = null;
            }
        }
        rebounds.clear();
    }

    private void recordSurfaceImpact(Body body, Body other, Vector3d normal, double speed) {
        Terrain terrain = terrainShapes.get(other.shape);
        if (!body.dynamic || terrain == null || speed < PropImpacts.MIN_GLASS_SPEED) {
            return;
        }
        if (body.surfaceImpacts == null) {
            body.surfaceImpacts = new ArrayList<>();
        }
        body.surfaceImpacts.add(new SurfaceImpact(terrain.backing, body.center(), normal, body.incoming));
    }

    private void reduceChairBottomFriction(Body chair) {
        int capacity = chair.contactCapacity();
        if (capacity == 0) {
            return;
        }
        Vector3d underside = PropGeometry.rotate(chair.rotation(), UP.func_216371_e());
        b3ContactData contacts = new b3ContactData(capacity);
        int count = Box3D.b3Body_GetContactData(chair.id, contacts, capacity);
        for (int index = 0; index < count; index++) {
            contacts.position(index);
            boolean first = contacts.shapeIdA().index1() == chair.shape;
            Body other = bodies.get((first ? contacts.shapeIdB() : contacts.shapeIdA()).index1());
            if (other == null || other.material != GelType.NONE) {
                continue;
            }
            for (int i = 0; i < contacts.manifoldCount(); i++) {
                b3Manifold contact = contacts.manifolds().position(i);
                double sign = first ? 1 : -1;
                Vector3d normal = fromVector(contact.normal());
                if (sign * normal.func_72430_b(underside) < .99) {
                    continue;
                }
                if (other.chair && !first
                    && normal.func_72430_b(PropGeometry.rotate(other.rotation(), UP.func_216371_e())) >= .99) {
                    continue;
                }
                double normalImpulse = 0;
                for (int point = 0; point < contact.pointCount(); point++) {
                    normalImpulse += contact.points(point).normalImpulse();
                }
                Vector3d applied = fromVector(contact.frictionImpulse());
                double magnitude = applied.func_72433_c();
                double excess = magnitude - CHAIR_BOTTOM_FRICTION * normalImpulse;
                if (normalImpulse > 0 && excess > 1e-6) {
                    // Box3D stores the impulse applied to shape B. Return only the excess
                    // tangential impulse at this contact, preserving grip below the new limit.
                    Vector3d refund = applied.func_186678_a(sign * excess / magnitude);
                    Box3D.b3Body_ApplyLinearImpulseToCenter(chair.id, vector(refund), false);
                    if (other.dynamic) {
                        Box3D.b3Body_ApplyLinearImpulseToCenter(other.id, vector(refund.func_216371_e()), false);
                    }
                }
            }
        }
    }

    private static void recordPlayerImpact(Body body, Body other, Vector3d normal) {
        if (!body.dynamic || other.player == null) {
            return;
        }
        double speed = body.incoming.func_72433_c();
        if (speed >= PropImpacts.MIN_DAMAGE_SPEED && body.incoming.func_72430_b(normal) < -0.05) {
            if (body.playerImpacts == null) {
                body.playerImpacts = new HashMap<>();
            }
            body.playerImpacts.merge(other.player, speed, Math::max);
        }
    }

    private static void recordTurretImpact(Body prop, Body turret, Vector3d normal, b3ContactHitEvent hit) {
        if (!turret.canTopple || !prop.dynamic || !prop.free || normal.field_72448_b < .6) {
            return;
        }
        double speed = Math.min(-prop.incoming.field_72448_b, hit.approachSpeed());
        if (speed < TURRET_TOP_IMPACT_SPEED || turret.turretImpact != null && speed <= turret.turretImpact.speed) {
            return;
        }
        b3Pos point = hit.point();
        turret.turretImpact = new TurretImpact(speed, new Vector3d(point.x(), point.y(), point.z()), prop.incoming);
    }

    private static void toppleTurret(Body turret, TurretImpact impact) {
        turret.canTopple = false;
        Quaternion rotation = turret.rotation();
        if (Rotations.tipped(rotation)) {
            return;
        }
        Vector3d center = turret.center();
        Vector3d side = impact.point.func_178788_d(center).func_216372_d(1, 0, 1);
        if (side.func_189985_c() < .01) {
            side = impact.velocity.func_216372_d(1, 0, 1);
            if (side.func_189985_c() < .01) {
                side = TurretAim.forward(rotation).func_216372_d(1, 0, 1);
            }
        }
        // A vertical hit can go straight through the center of mass. An impulse at the head adds torque.
        double kick = Math.min(6.5, 4.25 + (impact.speed - TURRET_TOP_IMPACT_SPEED) * .2);
        turret.impulse(side.func_72432_b().func_186678_a(kick * Box3D.b3Body_GetMass(turret.id)), impact.point);
    }

    void material(Body body, GelType gel) {
        if (body.material == gel) {
            return;
        }
        if (body.material == GelType.REPULSION) {
            repulsionShapes--;
        }
        if (gel == GelType.REPULSION) {
            repulsionShapes++;
        }
        body.material = gel;
        body.coatedLaunch = false;
        Box3D.b3Shape_SetSurfaceMaterial(body.shapeId, Box3D.b3Shape_GetSurfaceMaterial(body.shapeId)
            .friction(gel == GelType.NONE ? DEFAULT_FRICTION : 0f).userMaterialId(gel.ordinal()));
        if (body.dynamic) {
            body.resetFlight();
            body.updateDrag();
        }
    }

    void friction(Body body,float friction) {
        Box3D.b3Shape_SetSurfaceMaterial(body.shapeId,Box3D.b3Shape_GetSurfaceMaterial(body.shapeId).friction(friction));
    }

    private void considerImpact(Body body, Body other, Vector3d normal) {
        if (!body.dynamic || !body.free) {
            return;
        }
        Vector3d relative = other.dynamic ? body.incoming.func_178788_d(other.incoming)
            : other.material == GelType.REPULSION ? body.incoming.func_178788_d(other.velocity()) : body.incoming;
        double approach = -relative.func_72430_b(normal);
        if (approach <= 0.06) {
            return;
        }
        boolean coated = body.material == GelType.REPULSION;
        boolean gelSurface = !other.dynamic && other.material == GelType.REPULSION;
        if (!coated && !gelSurface) {
            body.flightInterrupted |= Math.abs(normal.func_72430_b(body.gravityUp)) > 0.45;
            return;
        }
        Rebound previous = rebounds.get(body);
        if (previous == null || approach > previous.approach) {
            double heightAlongGravity = body.center().func_72430_b(body.gravityUp);
            boolean elasticFloor = !coated && normal.func_72430_b(body.gravityUp) > 0.999 && body.gravityScale > 0
                && other.velocity().func_189985_c() < 1e-7
                && body.flightApex > heightAlongGravity;
            double speed = coated ? COATED_BOUNCE_SPEED : approach + other.velocity().func_72430_b(normal);
            if (elasticFloor) {
                double gravity = GRAVITY * body.gravityScale;
                double height = body.flightApex - heightAlongGravity;
                // Compensate for the solver's semi-implicit integration over the first rising step.
                speed = Math.sqrt(2 * gravity * height) + gravity * STEP_SECONDS / (2 * SOLVER_SUBSTEPS);
            }
            GelSettings settings = gelSettings.apply(gelSurface ? other.center() : body.center());
            boolean minimumLaunch = gelSurface && !body.surfaceLaunched && body.gravityScale > 0;
            if (minimumLaunch) {
                speed = Math.max(speed, Math.sqrt(2 * GRAVITY * body.gravityScale * COATED_BOUNCE_HEIGHT)
                    * settings.jumpMultiplier());
            }
            if (coated) {
                speed *= body.coatedLaunch ? settings.reboundMultiplier() : settings.jumpMultiplier();
            } else {
                double drift = elasticFloor ? 0 : other.velocity().func_72430_b(normal);
                speed = (speed - drift) * settings.reboundMultiplier() + drift;
            }
            rebounds.put(body, new Rebound(normal, approach, speed, elasticFloor, settings.energy != 0 || minimumLaunch));
        }
    }

    private static void rebound(Body body, Rebound rebound) {
        Vector3d velocity = body.velocity();
        double normalSpeed = velocity.func_72430_b(rebound.normal);
        body.setVelocity(velocity.func_178787_e(rebound.normal.func_186678_a(rebound.speed - normalSpeed)));
        if (rebound.elasticFloor && !body.elasticFlight) {
            body.elasticFlight = true;
            body.updateDrag();
        }
        if (rebound.elasticFloor && rebound.changesEnergy) {
            double gravity = GRAVITY * body.gravityScale;
            double launchSpeed = Math.max(0, rebound.speed - gravity * STEP_SECONDS / (2 * SOLVER_SUBSTEPS));
            body.flightApex = body.center().func_72430_b(body.gravityUp) + launchSpeed * launchSpeed / (2 * gravity);
        }
        Box3D.b3Body_SetAwake(body.id, true);
        body.gelRebounded = true;
        body.coatedLaunch = body.material == GelType.REPULSION;
        body.surfaceLaunched = true;
        // The contact still turns the prop, but only a bounded fraction of the edge impulse becomes spin.
        Vector3d change = body.spin().func_178788_d(body.incomingSpin).func_186678_a(0.35);
        double magnitude = change.func_72433_c();
        if (magnitude > 1.05) {
            change = change.func_186678_a(1.05 / magnitude);
        }
        body.spin(body.incomingSpin.func_186678_a(0.82).func_178787_e(change));
    }

    private void launchFromRest(Body body) {
        if (Math.abs(body.velocity().func_72430_b(body.gravityUp)) < 0.12) {
            int contacts = body.contactCapacity();
            if (contacts > 0 && body.grounded(new b3ContactData(contacts))) {
                // A sleeping or resting prop has a support contact without an incoming collision.
                GelSettings settings = gelSettings.apply(body.center());
                double speed = COATED_BOUNCE_SPEED * (body.coatedLaunch ? settings.reboundMultiplier() : settings.jumpMultiplier());
                rebound(body, new Rebound(body.gravityUp, 0, speed, false, false));
            }
        }
    }

    private void limitPropulsion(Body body) {
        int capacity = body.contactCapacity();
        if (capacity == 0) {
            return;
        }
        b3ContactData contacts = new b3ContactData(capacity);
        int count = Box3D.b3Body_GetContactData(body.id, contacts, capacity);
        for (int index = 0; index < count; index++) {
            contacts.position(index);
            boolean first = contacts.shapeIdA().index1() == body.shape;
            Body other = bodies.get((first ? contacts.shapeIdB() : contacts.shapeIdA()).index1());
            if (other == null || !body.supportContact(contacts, first, .55)) {
                continue;
            }
            boolean surface = other.material == GelType.PROPULSION;
            if (surface || body.material == GelType.PROPULSION) {
                GelSettings settings = gelSettings.apply(surface ? other.center() : body.center());
                if (settings.propulsionSpeed == 0) {
                    continue;
                }
                double configured = MAX_SPEED + (settings.propulsionSpeed - MAX_SPEED) * settings.strength;
                double limit = Math.max(configured, body.alongSupport(body.incoming).func_72433_c());
                Vector3d motion = body.velocity();
                Vector3d tangent = body.alongSupport(motion);
                double speed = tangent.func_72433_c();
                if (speed > limit) {
                    body.setVelocity(motion.func_178787_e(tangent.func_186678_a(limit / speed - 1)));
                }
            }
        }
    }

    void openings(Body prop, Set<BlockPos> blocks) {
        if (!blocks.isEmpty() && !blocks.equals(portalOpenings.get(prop.shape))) {
            // A resting body must re-evaluate the support contact when a portal opens underneath it.
            Box3D.b3Body_SetAwake(prop.id, true);
        }
        if (blocks.isEmpty()) {
            portalOpenings.remove(prop.shape);
        } else {
            portalOpenings.put(prop.shape, blocks);
        }
    }

    void ignoreProxies(Body prop, Set<Integer> shapes) {
        if (shapes.isEmpty()) {
            ignoredProxies.remove(prop.shape);
        } else {
            ignoredProxies.put(prop.shape, shapes);
        }
    }

    void linkedOpenings(Body prop, List<PortalEntity> portals) {
        if (portals.isEmpty()) {
            linkedOpenings.remove(prop.shape);
        } else {
            if (!portals.equals(linkedOpenings.get(prop.shape))) {
                Box3D.b3Body_SetAwake(prop.id, true);
            }
            linkedOpenings.put(prop.shape, portals);
        }
    }

    private boolean collides(int bodyShape, int otherShape, b3Pos point, b3Vec3 normal, int sign) {
        Terrain terrain = terrainShapes.get(otherShape);
        Body actor=bodies.get(bodyShape);
        if(terrain!=null&&actor!=null&&actor.entity!=null&&GlacierPhysics.passes(actor.entity,terrain.cell)) return false;
        Set<BlockPos> openings = portalOpenings.get(bodyShape);
        Set<Integer> ignored = ignoredProxies.get(bodyShape);
        Body other = bodies.get(otherShape);
        if(other!=null&&other.onlyEntity!=null&&(actor==null||actor.entity!=other.onlyEntity)) return false;
        if ((ignored != null && ignored.contains(otherShape)) || (terrain != null && open(openings, terrain))
            || openings != null && other != null && other.panelOwner != null && openings.contains(other.panelOwner)) {
            return false;
        }
        List<PortalEntity> portals = linkedOpenings.get(bodyShape);
        if (portals != null && other != null && other.linkedOwner != null) {
            Vector3d contact = new Vector3d(point.x(), point.y(), point.z());
            for (PortalEntity portal : portals) {
                Vector3d portalNormal = PropPortals.normal(portal), up = portal.getSourceBasis().getY().to3d();
                if (PortalPassage.aligned(contact, portal.func_213303_ch(), up.func_72431_c(portalNormal), up)
                    && PropPortals.depth(portal, contact) > -1.10 && PropPortals.depth(portal, contact) < .08) {
                    return false;
                }
            }
        }
        Body body = bodies.get(bodyShape);
        return terrain == null || body == null || !body.dynamic
            || (body.material == GelType.NONE && terrain.body.material == GelType.NONE)
            || !hiddenSeam(terrain, openings, point, normal, sign);
    }

    private boolean hiddenSeam(Terrain terrain, Set<BlockPos> openings, b3Pos point, b3Vec3 normal, int sign) {
        // A tile's shared side is inside the floor. Ignore its side contact while the adjacent tile is solid.
        for (Direction side : SIDES) {
            Axis axis = side.func_176740_k();
            int direction = side.func_176743_c() == Direction.AxisDirection.POSITIVE ? 1 : -1;
            double outward = component(axis, normal.x(), normal.y(), normal.z()) * sign * direction;
            double plane = face(terrain.bounds, axis, direction > 0);
            if (outward < 0.20 || Math.abs(component(axis, point.x(), point.y(), point.z()) - plane) > 0.18) {
                continue;
            }
            List<Terrain> neighbors = terrainCells.get(terrain.cell.func_177972_a(side));
            if (neighbors != null) {
                for (Terrain neighbor : neighbors) {
                    if (!open(openings, neighbor) && Math.abs(plane - face(neighbor.bounds, axis, direction < 0)) < SEAM_TOLERANCE
                        && coversFace(neighbor.bounds, terrain.bounds, axis)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean open(Set<BlockPos> openings, Terrain terrain) {
        return openings != null && openings.contains(terrain.backing);
    }

    private static boolean coversFace(AxisAlignedBB candidate, AxisAlignedBB original, Axis normal) {
        for (Axis axis : AXES) {
            if (axis != normal && (face(candidate, axis, false) > face(original, axis, false) + SEAM_TOLERANCE
                || face(candidate, axis, true) < face(original, axis, true) - SEAM_TOLERANCE)) {
                return false;
            }
        }
        return true;
    }

    private static double face(AxisAlignedBB box, Axis axis, boolean high) {
        return high ? component(axis, box.field_72336_d, box.field_72337_e, box.field_72334_f)
            : component(axis, box.field_72340_a, box.field_72338_b, box.field_72339_c);
    }

    private static double component(Axis axis, double x, double y, double z) {
        switch (axis) {
            case X: return x;
            case Y: return y;
            default: return z;
        }
    }

    @Override
    public void close() {
        Box3D.b3DestroyWorld(world);
        bodies.values().forEach(Body::release);
        bodies.clear();
        world.releaseReference();
        filter.close();
        restitution.close();
    }

    private static final class Terrain {
        private final Body body;
        private final BlockPos cell;
        private final BlockPos backing;
        private final AxisAlignedBB bounds;

        private Terrain(Body body, BlockPos cell, BlockPos backing, AxisAlignedBB bounds) {
            this.body = body;
            this.cell = cell;
            this.backing = backing;
            this.bounds = bounds;
        }
    }

    private static final class TurretImpact {
        private final double speed;
        private final Vector3d point;
        private final Vector3d velocity;

        private TurretImpact(double speed, Vector3d point, Vector3d velocity) {
            this.speed = speed;
            this.point = point;
            this.velocity = velocity;
        }
    }

    private static final class Rebound {
        private final Vector3d normal;
        private final double approach;
        private final double speed;
        private final boolean elasticFloor;
        private final boolean changesEnergy;
        private Rebound(Vector3d normal, double approach, double speed, boolean elasticFloor, boolean changesEnergy) {
            this.normal = normal;
            this.approach = approach;
            this.speed = speed;
            this.elasticFloor = elasticFloor;
            this.changesEnergy = changesEnergy;
        }
    }

    static final class SurfaceImpact {
        final BlockPos block;
        final Vector3d center;
        final Vector3d normal;
        final Vector3d velocity;

        SurfaceImpact(BlockPos block, Vector3d center, Vector3d normal, Vector3d velocity) {
            this.block = block;
            this.center = center;
            this.normal = normal;
            this.velocity = velocity;
        }
    }

    static final class Body {
        private final b3BodyId id;
        private final b3ShapeId shapeId;
        private final int shape;
        private final boolean dynamic;
        private AxisAlignedBB hullBounds;
        private GelType material = GelType.NONE;
        boolean gelTerrain;
        private BlockPos panelOwner;
        private BlockPos linkedOwner;
        private boolean free = true;
        net.minecraft.entity.Entity entity;
        net.minecraft.entity.Entity onlyEntity;
        Vector3d buttonNormal;
        double buttonPlane=Double.NaN;
        private boolean frozen;
        private double physicalDensity=Double.NaN;
        private float baseDrag=PROP_DRAG;
        boolean chair;
        private boolean canTopple;
        private TurretImpact turretImpact;
        private boolean coatedLaunch;
        boolean limitPropulsion;
        private boolean gelRebounded;
        private List<SurfaceImpact> surfaceImpacts;
        private boolean surfaceLaunched;
        private ServerPlayerEntity player;
        private Map<ServerPlayerEntity, Double> playerImpacts;
        private Vector3d incoming;
        private Vector3d incomingSpin;
        private float gravityScale = 1f;
        private Direction gravityDirection = Direction.DOWN;
        private Vector3d gravityUp = UP;
        private double flightApex = Double.NaN;
        private boolean elasticFlight;
        private boolean flightInterrupted;

        private Body(b3BodyId id, b3ShapeId shape, boolean dynamic, AxisAlignedBB bounds) {
            this.id = id;
            this.shapeId = shape;
            this.shape = shape.index1();
            this.dynamic = dynamic;
            this.hullBounds = bounds;
        }

        GelType material() {
            return material;
        }

        Vector3d up() { return gravityUp; }

        void physicalProperties(double weight,boolean air,boolean freeze) {
            if(weight>0) {
                double volume=hullBounds.func_216364_b()*hullBounds.func_216360_c()*hullBounds.func_216362_d();
                double density=.512*weight/Math.max(1e-6,volume);
                if(Math.abs(density-physicalDensity)>1e-5||Double.isNaN(physicalDensity)) {
                    Box3D.b3Shape_SetDensity(shapeId,(float)density,true);physicalDensity=density;
                }
            }
            float drag=air?.0015f:PROP_DRAG;
            if(baseDrag!=drag) {baseDrag=drag;updateDrag();}
            if(frozen!=freeze) {frozen=freeze;Box3D.b3Body_SetType(id,freeze?Box3D.b3_staticBody:Box3D.b3_dynamicBody);}
            if(freeze) {setVelocity(Vector3d.field_186680_a);spin(Vector3d.field_186680_a);}
        }

        void free(boolean free) {
            this.free = free;
            buttonNormal=null;
            buttonPlane=Double.NaN;
        }

        void canTopple(boolean canTopple) {
            this.canTopple = canTopple;
        }

        boolean takeGelRebound() {
            boolean result = gelRebounded;
            gelRebounded = false;
            return result;
        }

        List<SurfaceImpact> takeSurfaceImpacts() {
            List<SurfaceImpact> contacts = surfaceImpacts;
            surfaceImpacts = null;
            return contacts == null ? Collections.emptyList() : contacts;
        }

        void playerProxy(ServerPlayerEntity entity) {
            player = entity;
        }

        Map<ServerPlayerEntity, Double> takePlayerImpacts() {
            Map<ServerPlayerEntity, Double> impacts = playerImpacts;
            playerImpacts = null;
            return impacts == null ? Collections.emptyMap() : impacts;
        }

        Vector3d center() {
            b3Pos center = Box3D.b3Body_GetPosition(id);
            return new Vector3d(center.x(), center.y(), center.z());
        }

        Vector3d velocity() {
            return fromVector(Box3D.b3Body_GetLinearVelocity(id));
        }

        Vector3d spin() {
            return fromVector(Box3D.b3Body_GetAngularVelocity(id));
        }

        private void spin(Vector3d spin) {
            Box3D.b3Body_SetAngularVelocity(id, vector(spin));
        }

        Quaternion rotation() {
            b3Quat rotation = Box3D.b3Body_GetRotation(id);
            b3Vec3 axis = rotation.v();
            return new Quaternion(axis.x(), axis.y(), axis.z(), rotation.s());
        }

        void moveTo(Vector3d center) {
            Box3D.b3Body_SetTransform(id, position(center), Box3D.b3Body_GetRotation(id));
        }

        void resize(AxisAlignedBB local, double pivotShift) {
            Vector3d motion = velocity();
            moveTo(center().func_72441_c(0, pivotShift, 0));
            setHull(local);
            Box3D.b3Body_ApplyMassFromShapes(id);
            Box3D.b3Body_SetAwake(id, true);
            setVelocity(motion);
            resetFlight();
        }

        void drivePanel(PanelFrame from, PanelFrame to) {
            Box3D.b3Body_SetTransform(id, position(from.center), quaternion(from.rotation));
            setHull(to.localBox);
            setVelocity(to.center.func_178788_d(from.center).func_186678_a(1 / STEP_SECONDS));
            Quaternion turn = new Quaternion(to.rotation);
            turn.func_195890_a(new Quaternion(-from.rotation.func_195889_a(), -from.rotation.func_195891_b(),
                -from.rotation.func_195893_c(), from.rotation.func_195894_d()));
            Vector3d axis = new Vector3d(turn.func_195889_a(), turn.func_195891_b(), turn.func_195893_c());
            double length = axis.func_72433_c();
            double sign = turn.func_195894_d() < 0 ? -1 : 1;
            spin(length < 1e-7 ? Vector3d.field_186680_a : axis.func_186678_a(
                sign * 2 * Math.atan2(length, Math.abs(turn.func_195894_d())) / (length * STEP_SECONDS)));
        }

        private void setHull(AxisAlignedBB local) {
            if (!hullBounds.equals(local)) {
                Box3D.b3Shape_SetHull(shapeId, hull(local).base());
                hullBounds = local;
            }
        }

        void snapRotation(Quaternion rotation) {
            Box3D.b3Body_SetTransform(id, Box3D.b3Body_GetPosition(id), quaternion(rotation));
            Box3D.b3Body_SetAngularVelocity(id, new b3Vec3());
        }

        void alignCube() {
            Quaternion current=rotation(),best=Rotations.closestCubeFrame(current);
            // Every face of a cube is equivalent. Choose the closest of all 24
            // cardinal frames, then drive the shortest quaternion arc physically.
            Quaternion turn=new Quaternion(best);
            turn.func_195890_a(new Quaternion(-current.func_195889_a(),-current.func_195891_b(),-current.func_195893_c(),current.func_195894_d()));
            Vector3d axis=new Vector3d(turn.func_195889_a(),turn.func_195891_b(),turn.func_195893_c());
            double length=axis.func_72433_c();
            double angle=2*Math.atan2(length,Math.abs(turn.func_195894_d()));
            if(angle>.02&&Double.isFinite(buttonPlane)) {
                // A tilted cube can be caught between the recessed floor and
                // the raised rails. Lift it gently while turning, then let
                // gravity seat it once the nearest cardinal frame is reached.
                Vector3d local=PropGeometry.rotate(new Quaternion(-current.func_195889_a(),-current.func_195891_b(),-current.func_195893_c(),current.func_195894_d()),buttonNormal);
                double bottom=center().func_72430_b(buttonNormal)
                    +(local.field_72450_a>=0?hullBounds.field_72340_a:hullBounds.field_72336_d)*local.field_72450_a
                    +(local.field_72448_b>=0?hullBounds.field_72338_b:hullBounds.field_72337_e)*local.field_72448_b
                    +(local.field_72449_c>=0?hullBounds.field_72339_c:hullBounds.field_72334_f)*local.field_72449_c;
                double lift=buttonPlane+TERRAIN_TOP_CLEARANCE-bottom;
                if(lift>0) {
                    double gravity=GRAVITY*gravityScale;
                    double acceleration=Math.max(0,Math.min(64,gravity+lift*100-velocity().func_72430_b(buttonNormal)*16));
                    Box3D.b3Body_ApplyForceToCenter(id,vector(buttonNormal.func_186678_a(acceleration*Box3D.b3Body_GetMass(id))),true);
                }
            }
            spin(length<1e-6?Vector3d.field_186680_a:axis.func_186678_a((turn.func_195894_d()<0?-1:1)*Math.min(.9,angle*4)/length));
        }

        void velocity(Vector3d velocity) {
            resetFlight();
            setVelocity(velocity);
        }

        private void setVelocity(Vector3d velocity) {
            double length = velocity.func_72433_c();
            if (!Double.isFinite(length)) {
                return;
            }
            Vector3d limited = length > MAX_SPEED ? velocity.func_186678_a(MAX_SPEED / length) : velocity;
            Box3D.b3Body_SetLinearVelocity(id, vector(limited));
        }

        void gravity(float scale) {
            gravity(Direction.DOWN, scale);
        }

        void gravity(Direction direction, float scale) {
            if (gravityScale == scale && gravityDirection == direction) {
                return;
            }
            boolean directionChanged = gravityDirection != direction;
            gravityScale = scale;
            gravityDirection = direction;
            gravityUp = Vector3d.func_237491_b_(direction.func_176734_d().func_176730_m());
            resetFlight();
            Box3D.b3Body_SetGravityScale(id, direction == Direction.DOWN ? scale : 0);
            if (directionChanged || scale > 0) {
                Box3D.b3Body_SetAwake(id, true);
            }
        }

        private Vector3d alongSupport(Vector3d motion) {
            return motion.func_178788_d(gravityUp.func_186678_a(motion.func_72430_b(gravityUp)));
        }

        void stopForAdhesion() {
            setVelocity(Vector3d.field_186680_a);
            spin(Vector3d.field_186680_a);
        }

        void impulse(Vector3d impulse, Vector3d point) {
            resetFlight();
            Box3D.b3Body_ApplyLinearImpulse(id, vector(impulse), position(point), true);
        }

        private void trackApex() {
            if (free && gravityScale > 0 && material != GelType.REPULSION) {
                double height = center().func_72430_b(gravityUp);
                if (Double.isNaN(flightApex)) {
                    double fallingSpeed = Math.min(0, incoming.func_72430_b(gravityUp));
                    flightApex = height + fallingSpeed * fallingSpeed / (2 * GRAVITY * gravityScale);
                } else if (!elasticFlight) {
                    flightApex = Math.max(height, flightApex);
                }
            }
        }

        private void resetFlight() {
            flightApex = Double.NaN;
            surfaceLaunched = false;
            if (elasticFlight) {
                elasticFlight = false;
                updateDrag();
            }
        }

        private void updateDrag() {
            Box3D.b3Body_SetLinearDamping(id, material == GelType.NONE && !elasticFlight ? baseDrag : 0f);
        }

        int shape() {
            return shape;
        }

        void hold(Vector3d target, Quaternion rotation, boolean recovering) {
            // The target drives angular velocity. Contacts can still rotate the body away from it.
            Box3D.b3Body_SetTargetTransform(id, new b3WorldTransform().p(position(target)).q(quaternion(rotation)), 0.14f, true);
            velocity(CarryMotion.springVelocity(target.func_178788_d(center()), recovering));
            Box3D.b3Body_SetAwake(id, true);
        }

        void teleport(Vector3d center, Vector3d velocity, Iterable<PortalEntity> crossings) {
            b3Quat orientation = Box3D.b3Body_GetRotation(id);
            Vec3 spin = new Vec3(fromVector(Box3D.b3Body_GetAngularVelocity(id)));
            for (PortalEntity portal : crossings) {
                orientation = Box3D.b3MulQuat(portalRotation(portal), orientation);
                spin = portal.teleportVector(spin);
            }
            Box3D.b3Body_SetTransform(id, position(center), orientation);
            Box3D.b3Body_SetAngularVelocity(id, vector(spin.to3d()));
            velocity(velocity);
            Box3D.b3Body_SetAwake(id, true);
        }

        void teleport(Vector3d center, Vector3d velocity, Quaternion frame) {
            b3Quat orientation = Box3D.b3MulQuat(quaternion(frame), Box3D.b3Body_GetRotation(id));
            Vector3d spin = PropGeometry.rotate(frame, fromVector(Box3D.b3Body_GetAngularVelocity(id)));
            Box3D.b3Body_SetTransform(id, position(center), orientation);
            Box3D.b3Body_SetAngularVelocity(id, vector(spin));
            velocity(velocity);
            Box3D.b3Body_SetAwake(id, true);
        }

        boolean grounded(b3ContactData contacts) {
            int count = Box3D.b3Body_GetContactData(id, contacts, (int) contacts.capacity());
            for (int index = 0; index < count; index++) {
                contacts.position(index);
                boolean first = contacts.shapeIdA().index1() == shape;
                if (supportContact(contacts, first, .45)) {
                    contacts.position(0);
                    return true;
                }
            }
            contacts.position(0);
            return false;
        }

        boolean bottomSupported() {
            int capacity = contactCapacity();
            if (capacity == 0) {
                return false;
            }
            Vector3d top = PropGeometry.rotate(rotation(), UP);
            b3ContactData contacts = new b3ContactData(capacity);
            int count = Box3D.b3Body_GetContactData(id, contacts, capacity);
            for (int index = 0; index < count; index++) {
                contacts.position(index);
                boolean first = contacts.shapeIdA().index1() == shape;
                for (int i = 0; i < contacts.manifoldCount(); i++) {
                    b3Manifold contact = contacts.manifolds().position(i);
                    Vector3d support = fromVector(contact.normal()).func_186678_a(first ? -1 : 1);
                    if (contact.pointCount() > 0 && support.func_72430_b(top) > .9
                        && support.func_72430_b(gravityUp) > .55) {
                        for (int point = 0; point < contact.pointCount(); point++) {
                            if (contact.points(point).separation() < .025) {
                                return true;
                            }
                        }
                    }
                }
            }
            return false;
        }

        private boolean supportContact(b3ContactData contacts, boolean first, double minimum) {
            for (int manifold = 0; manifold < contacts.manifoldCount(); manifold++) {
                b3Manifold contact = contacts.manifolds().position(manifold);
                if (contact.pointCount() > 0 && fromVector(contact.normal()).func_72430_b(gravityUp) * (first ? -1 : 1) > minimum) {
                    return true;
                }
            }
            return false;
        }

        int contactCapacity() {
            return Box3D.b3Body_GetContactCapacity(id);
        }

        void release() {
            id.releaseReference();
            shapeId.releaseReference();
        }
    }

    static Quaternion rotateThrough(PortalEntity portal, Quaternion rotation) {
        b3Quat rotated = Box3D.b3MulQuat(portalRotation(portal), quaternion(rotation));
        b3Vec3 vector = rotated.v();
        return Rotations.normalized(vector.x(), vector.y(), vector.z(), rotated.s());
    }

    private static b3Quat portalRotation(PortalEntity portal) {
        return Box3D.b3MakeQuatFromMatrix(new b3Matrix3()
            .cx(vector(portal.teleportVector(new Vec3(1, 0, 0)).to3d()))
            .cy(vector(portal.teleportVector(new Vec3(0, 1, 0)).to3d()))
            .cz(vector(portal.teleportVector(new Vec3(0, 0, 1)).to3d())));
    }

    private static b3Pos position(Vector3d value) {
        return new b3Pos().x(value.field_72450_a).y(value.field_72448_b).z(value.field_72449_c);
    }

    private static b3Vec3 vector(Vector3d value) {
        return new b3Vec3().x((float) value.field_72450_a).y((float) value.field_72448_b).z((float) value.field_72449_c);
    }

    private static Vector3d fromVector(b3Vec3 value) {
        return new Vector3d(value.x(), value.y(), value.z());
    }

    private static b3Quat quaternion(Quaternion value) {
        return new b3Quat().v(new b3Vec3().x(value.func_195889_a()).y(value.func_195891_b())
            .z(value.func_195893_c())).s(value.func_195894_d());
    }
}
