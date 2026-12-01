package dev.sableprops;

import cc.modlabs.box3d.b3ContactData;
import cc.modlabs.box3d.global.Box3D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.network.play.server.SSetPassengersPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.EntityLeaveWorldEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.button.SuperButtonBlock;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.common.sorted.gel.RepulsionGelBlock;
import net.portalmod.common.sorted.portal.ITeleportable;
import net.portalmod.common.sorted.portal.ITeleportable2;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalHandler;
import net.portalmod.common.sorted.turret.TurretEntity;
import net.portalmod.common.sorted.turret.TurretState;
import net.portalmod.core.init.EntityTagInit;
import net.portalmod.core.interfaces.ITeleportLerpable;
import net.portalmod.core.math.Vec3;
import org.bytedeco.javacpp.PointerScope;

public final class PropSimulation {
    private static final double TPS = NativeSpace.TICKS_PER_SECOND;
    private static final double HOLDER_PORTAL_TRAVEL_SQUARED = 64;
    private static final Vector3d UP = new Vector3d(0, 1, 0);
    private static final Quaternion IDENTITY = new Quaternion(0, 0, 0, 1);
    private static final Map<ServerWorld, PropSimulation> LEVELS = new IdentityHashMap<>();

    private final ServerWorld level;
    private final boolean hasPortalModMod;
    private final Map<TestElementEntity, Prop> props = new LinkedHashMap<>();
    private final Map<BlockPos, Map<AxisAlignedBB, NativeSpace.Body>> terrain = new HashMap<>();
    private final Map<BlockPos, Map<Object, NativeSpace.Body>> movingPanels = new HashMap<>();
    private final Map<Entity, Proxy> proxies = new IdentityHashMap<>();
    private final Map<Entity, NativeSpace.Body> bridgeBodies = new IdentityHashMap<>();
    private final Map<Prop,Map<AxisAlignedBB,NativeSpace.Body>> zoneBodies=new IdentityHashMap<>();
    private final Map<Entity,PlatformMotion> platformBodies=new IdentityHashMap<>();
    private NativeSpace space;

    private PropSimulation(ServerWorld level) {
        this.level = level;
        this.hasPortalModMod = ModList.get().isLoaded("portalmod_mod");
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        if (event.getWorld() instanceof ServerWorld && PhysicsProps.coatable(event.getEntity()) && AddonSupport.apertureProps()) {
            LinkedGelCoatings.onJoin(event.getEntity(), (ServerWorld) event.getWorld());
        }
        if (event.getWorld() instanceof ServerWorld && PhysicsProps.supports(event.getEntity())) {
            TestElementEntity entity = (TestElementEntity) event.getEntity();
            ServerWorld world = (ServerWorld) event.getWorld();
            LEVELS.computeIfAbsent(world, PropSimulation::new).props.putIfAbsent(entity, new Prop(entity));
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveWorldEvent event) {
        PropSimulation simulation = LEVELS.get(event.getWorld());
        if (simulation != null) {
            Prop prop = simulation.props.remove(event.getEntity());
            if (prop != null) {
                simulation.suspend(prop);
            }
        }
    }

    @SubscribeEvent
    public static void onUnload(WorldEvent.Unload event) {
        if (event.getWorld() instanceof World) {
            PanelMotion.unload((World) event.getWorld());
        }
        PropSimulation simulation = LEVELS.remove(event.getWorld());
        if (simulation != null) {
            simulation.closeSpace();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.START && event.world instanceof ServerWorld) {
            PropSimulation simulation = LEVELS.get(event.world);
            if (simulation != null) {
                simulation.tick();
            }
        }
    }

    public static void recordHolderPortal(TestElementEntity entity, PortalEntity entry) {
        if (entity.field_70170_p instanceof ServerWorld) {
            PropSimulation simulation = LEVELS.get(entity.field_70170_p);
            Prop prop = simulation == null ? null : simulation.props.get(entity);
            if (prop != null && PropPortals.linkedHere(simulation.level, entry)) {
                holderCrossed(prop, entry);
            }
        }
    }

    public static void noteHolderPortalPacket(TestElementEntity entity) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        Entity holder = entity.func_184187_bx();
        if (prop != null && holder != null) {
            // PortalMod announces the crossing before the player's movement packet arrives.
            simulation.resolveHolderPortal(prop, holder);
            Vector3d origin = holder.func_174813_aQ().func_189972_c();
            if (prop.holderPortalOrigin == null && !PortalEntity.getOpenPortals(simulation.level,
                new AxisAlignedBB(origin, origin).func_186662_g(Math.sqrt(HOLDER_PORTAL_TRAVEL_SQUARED)),
                portal -> PropPortals.linkedHere(simulation.level, portal)).isEmpty()
                && (prop.body == null || CarryRouting.distance(holder.func_174824_e(1), prop.body.center(), prop.carryRoute)
                    <= CarryRouting.MAX_DISTANCE)) {
                prop.holderPortalOrigin = origin;
                prop.holderPortalDeadline = simulation.level.func_82737_E() + 5;
            }
        }
    }

    static void holderCrossedWorldPortal(TestElementEntity entity, WorldPropPortals.Route route) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.holder == null || route == null) {
            return;
        }
        prop.worldCarryBody = route.same(prop.worldCarryBody) ? null : route.reverse();
        prop.worldCarryAim = route.same(prop.worldCarryAim) ? null : route.reverse();
        prop.holderPortalDeadline = simulation.level.func_82737_E() + 3;
        prop.rebaseCarryYaw = 2;
        if (prop.carryEye != null) {
            prop.carryEye = route.point(prop.carryEye);
        }
    }

    private void resolveHolderPortal(Prop prop, Entity holder) {
        if (level.func_82737_E() >= prop.holderPortalDeadline) {
            prop.holderPortal = null;
            prop.holderPortalOrigin = null;
        }
        if (prop.holderPortalOrigin == null) {
            return;
        }
        PortalEntity first = prop.carryRoute.isEmpty() ? null : prop.carryRoute.get(0);
        // The reported arrival can include the player's first movement out of the exit.
        AxisAlignedBB bounds = holder.func_174813_aQ();
        PortalEntity entry = carryPortal(prop.holderPortalOrigin, bounds.func_189972_c(), first, HOLDER_PORTAL_TRAVEL_SQUARED,
            bounds.func_216360_c() * 0.5 + 0.2);
        if (entry != null) {
            holderCrossed(prop, entry);
        }
    }

    private static void holderCrossed(Prop prop, PortalEntity entry) {
        prop.holderPortalOrigin = null;
        prop.holderPortalDeadline = entry.field_70170_p.func_82737_E() + 3;
        prop.holderPortal = entry;
        prop.rebaseCarryYaw = 2;
        if (prop.carryEye != null) {
            prop.carryEye = entry.teleportPoint(new Vec3(prop.carryEye)).to3d();
        }
        CarryRouting.moveHolderThrough(prop.carryRoute, entry, entry.getOtherPortal().get());
        CarryRouting.moveHolderThrough(prop.carryAimRoute, entry, entry.getOtherPortal().get());
    }

    public static void observeCarryAim(TestElementEntity entity, Vector3d nextFeet, int... routeIds) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || !Double.isFinite(nextFeet.func_189985_c()) || routeIds.length > CarryRouting.MAX_PORTALS) {
            sableprops$debug("aim dropped: prop=" + (prop != null) + " finite=" + Double.isFinite(nextFeet.func_189985_c()));
            return;
        }
        List<PortalEntity> route = new ArrayList<>(routeIds.length);
        for (int id : routeIds) {
            Entity portal = simulation.level.func_73045_a(id);
            if (!(portal instanceof PortalEntity) || !PropPortals.linkedHere(simulation.level, (PortalEntity) portal)) {
                sableprops$debug("aim dropped: bad portal " + id);
                return;
            }
            route.add((PortalEntity) portal);
        }
        prop.pendingAim = new CarryAim(entity.func_184187_bx(), nextFeet, route);
        sableprops$debug("aim set: feet=" + nextFeet + " route=" + route.size());
    }

    public static Vector3d carryVelocity(TestElementEntity entity) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        Vector3d result = prop == null || prop.body == null || prop.holder == null ? null
            : prop.body.velocity().func_186678_a(1 / TPS);
        sableprops$debug("carryVelocity: prop=" + (prop != null) + " body=" + (prop != null && prop.body != null)
            + " holder=" + (prop == null ? "?" : String.valueOf(prop.holder))
            + " carryTarget=" + (prop == null ? "?" : String.valueOf(prop.carryTarget))
            + " center=" + (prop == null || prop.body == null ? "?" : prop.body.center())
            + " result=" + result);
        return result;
    }

    private static void sableprops$debug(String message) {
        org.apache.logging.log4j.LogManager.getLogger("SablePropsCarry").info("[SPcarry] " + message);
    }

    public static void requestTurretTip(TurretEntity turret) {
        PropSimulation simulation = LEVELS.get(turret.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(turret);
        if (prop != null && simulation.level.func_82737_E() >= prop.nextTipTick) {
            prop.tipRequested = true;
        }
    }

    public static boolean turretBurstActive(TurretEntity turret) {
        PropSimulation simulation = LEVELS.get(turret.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(turret);
        return prop != null && prop.turretShutdownAt != 0;
    }

    public static void shareGelCoating(TestElementEntity entity, GelCoating coating) {
        if (AddonSupport.apertureProps() && entity.field_70170_p instanceof ServerWorld) {
            LinkedGelCoatings.share(entity, coating);
        }
    }

    // Addons steer living entities through delta movement, but for simulated
    // props the body is authoritative: hand them the body instead of the entity.
    public static boolean applyBodyVelocity(TestElementEntity entity, Vector3d velocity) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.body == null || prop.holder != null || entity.isFizzling()) {
            return false;
        }
        prop.body.velocity(safeVelocity(velocity));
        return true;
    }

    public static Vector3d bodyDirection(TestElementEntity entity, Vector3d local) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        Quaternion rotation = prop != null && prop.body != null ? prop.body.rotation() : ((PropAccess) entity).sableprops$rotation();
        return PropGeometry.rotate(rotation, local).func_72432_b();
    }

    public static Vector3d hopVelocity(TestElementEntity entity, Vector3d requested) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.body == null) return requested;
        Vector3d up = bodyDirection(entity, UP);
        // FrankenCubeModel's turret group faces local +Z (unlike normal cubes).
        Vector3d forward = bodyDirection(entity, new Vector3d(0, 0, 1));
        Vector3d before = entity.func_213322_ci();
        double speed = Math.hypot(requested.field_72450_a - before.field_72450_a, requested.field_72449_c - before.field_72449_c);
        Vector3d incoming = prop.body.velocity().func_186678_a(1 / TPS);
        return incoming.func_178788_d(up.func_186678_a(incoming.func_72430_b(up)))
            .func_178787_e(forward.func_186678_a(speed)).func_178787_e(up.func_186678_a(requested.field_72448_b));
    }

    public static boolean bottomSupported(TestElementEntity entity) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.body == null || prop.holder != null || entity.isFizzling()) {
            return false;
        }
        try (PointerScope scope = new PointerScope()) {
            return prop.body.bottomSupported();
        }
    }

    public static boolean pressesButton(World world, AxisAlignedBB trigger) {
        if (!(world instanceof ServerWorld)) {
            return false;
        }
        PropSimulation simulation = LEVELS.get(world);
        if (simulation == null) {
            return false;
        }
        for (Prop prop : simulation.props.values()) {
            if (prop.body != null && prop.bodyBounds != null && !prop.entity.isFizzling()
                && !prop.entity.func_200600_R().func_220341_a(EntityTagInit.BUTTON_NO_PRESS)
                && prop.bodyBounds.func_72326_a(trigger) && overlaps(prop, trigger)) {
                return true;
            }
        }
        return false;
    }

    static java.util.UUID buttonPresser(World world,List<AxisAlignedBB> triggers,Vector3d target,java.util.UUID previous) {
        PropSimulation simulation=LEVELS.get(world);
        if(simulation==null||triggers.isEmpty()) return null;
        AxisAlignedBB search=triggers.get(0);
        for(AxisAlignedBB trigger:triggers) search=search.func_111270_a(trigger);
        Entity selected=null;double nearest=Double.POSITIVE_INFINITY;
        for(net.portalmod.common.sorted.cube.Cube cube:world.func_175647_a(net.portalmod.common.sorted.cube.Cube.class,search.func_186662_g(8),candidate->candidate.func_70089_S()&&!candidate.isFizzling()
            &&!candidate.func_200600_R().func_220341_a(EntityTagInit.BUTTON_NO_PRESS))) {
            Prop prop=simulation.props.get(cube);
            boolean pressing=false;
            for(AxisAlignedBB trigger:triggers) {
                if(prop!=null&&prop.body!=null) pressing|=PropGeometry.overlaps(prop.localBox,prop.body.center(),prop.body.rotation(),trigger);
                else pressing|=cube.func_174813_aQ().func_72326_a(trigger);
            }
            if(!pressing) continue;
            java.util.UUID id=cube.func_110124_au();
            if(id.equals(previous)) return id;
            Vector3d center=prop!=null&&prop.body!=null?prop.body.center():cube.func_174813_aQ().func_189972_c();
            double distance=center.func_72436_e(target);
            if(distance<nearest) {nearest=distance;selected=cube;}
        }
        return selected==null?null:selected.func_110124_au();
    }

    private void tick() {
        List<Prop> active = new ArrayList<>();
        for (Prop prop : new ArrayList<>(props.values())) {
            TestElementEntity entity = prop.entity;
            if (!entity.func_70089_S() || PhysicsProps.inTube(entity) || entity.field_70145_X
                || (entity.func_184218_aH() && !entity.isPickedUp())) {
                suspend(prop);
            } else {
                active.add(prop);
            }
        }
        if (active.isEmpty()) {
            closeSpace();
            return;
        }
        if (space == null) {
            space = new NativeSpace(point -> GelHelper.at(level, point));
        }
        try (PointerScope scope = new PointerScope()) {
            active.forEach(this::prepare);
            boolean refreshGeometry = true;
            for (int step = 0; step < NativeSpace.STEPS_PER_TICK && !active.isEmpty(); step++) {
                if (refreshGeometry) {
                    updateTerrain(active);
                    updateProxies(active, step == 0);
                    refreshGeometry = false;
                }
                for (Prop prop : active) {
                    if (prop.holder != null) {
                        prop.carryStepFrom = prop.body.center();
                        prop.carryStepTarget = carryPoint(prop);
                        prop.body.hold(prop.carryStepTarget, carryOrientation(prop), prop.recoveringCarry);
                    }
                    preparePortalOpenings(prop);
                }
                driveMovingPanels(step);
                drivePlatforms(step);
                syncZones(active);
                space.step();
                for (Prop prop : active) {
                    if (prop.body != null) {
                        refreshGeometry |= prop.holder == null ? advance(prop) : advanceHeld(prop);
                    }
                    if (prop.body != null) {
                        refreshGeometry |= breakImpactGlass(prop);
                        washIfWet(prop);
                    }
                }
                active.removeIf(prop -> prop.body == null);
            }
            for (Prop prop : active) {
                enforceCarryRange(prop);
                publish(prop);
                notifyButtons(prop);
            }
        }
    }

    private void prepare(Prop prop) {
        TestElementEntity entity = prop.entity;
        double width = entity.func_213311_cf();
        double height = entity.func_213302_cg();
        AxisAlignedBB desiredBox=PropGeometry.localBox(entity);
        Vector3d position = entity.func_213303_ch();
        Vector3d velocity = entity.func_213322_ci();
        Entity holder = entity.isPickedUp() ? entity.func_184187_bx() : null;
        if (prop.body == null || Math.abs(width - prop.width) > 1e-4 || Math.abs(height - prop.height) > 1e-4 || !desiredBox.equals(prop.localBox)) {
            double oldHalfHeight = prop.halfHeight;
            prop.width = width;
            prop.height = height;
            prop.halfHeight = prop.height * .5;
            prop.localBox = desiredBox;
            if (prop.body != null) {
                double shift = prop.halfHeight - oldHalfHeight;
                prop.body.resize(prop.localBox, shift);
                if (prop.carryTarget != null) {
                    Vector3d offset = new Vector3d(0, shift, 0);
                    prop.carryTarget = prop.carryTarget.func_178787_e(prop.worldCarryAim == null
                        ? offset : prop.worldCarryAim.vector(offset));
                }
            }
        }
        if (prop.body == null) {
            Quaternion rotation = prop.access.sableprops$rotation();
            if (entity instanceof TurretEntity && !((TurretEntity) entity).getState().isStanding() && !Rotations.tipped(rotation)) {
                TurretEntity turret = (TurretEntity) entity;
                rotation = Rotations.turnAround(rotation, turret.func_70040_Z().func_216372_d(1, 0, 1).func_72432_b(),
                    turret.getTipDirectionRight() ? 90 : -90);
            }
            prop.body = space.createProp(center(prop), prop.localBox, rotation, safeVelocity(velocity));
            prop.body.entity=entity;
            prop.body.chair = PhysicsProps.CHAIR.equals(entity.func_200600_R().getRegistryName());
            prop.epoch++;
        } else if (holder == null && prop.holder != null) {
            // Release from the actual body pose. The carry anchor may be inside a wall.
            move(entity, bodyFeet(prop));
            Vector3d applied = prop.access.sableprops$releaseVelocity();
            prop.access.sableprops$clearReleaseVelocity();
            if (applied != null && velocity.func_72433_c() < 1.0E-4) {
                velocity = applied;
                entity.func_213317_d(applied);
            }
            sableprops$debug("release: entityVel=" + velocity + " bodyVel=" + prop.body.velocity()
                + " carryTarget=" + prop.carryTarget + " center=" + prop.body.center());
            prop.body.velocity(safeVelocity(velocity));
        }
        if (holder != null) {
            if (holder != prop.holder) {
                prop.carryEye = null;
                prop.carryRangeAllowance = 0;
                prop.carryRecovery.reset();
            }
            prepareCarry(prop, holder);
            updateCarryRange(prop, holder);
            updateCarryRecovery(prop, holder);
        } else if (prop.holder == null && prop.publishedPosition != null
            && position.func_72436_e(prop.publishedPosition) > 1e-6) {
            // Commands, moving panels, and other mods can reposition the original entity.
            prop.body.teleport(center(prop), safeVelocity(velocity), Collections.emptyList());
            prop.exit = null;
            prop.worldExit = null;
            double drift = position.func_72436_e(prop.publishedPosition);
            if (drift > 2.25 && drift > velocity.func_189985_c() * 64) {
                // Teleports break interpolation; continuous external motion
                // (orbit controllers, moving panels) must not.
                prop.epoch++;
            }
        } else if (prop.holder == null && prop.publishedVelocity != null) {
            double vanillaDamping = 0.006 + prop.publishedVelocity.func_72433_c() * 0.021;
            if (velocity.func_72436_e(prop.publishedVelocity) > vanillaDamping * vanillaDamping) {
                prop.body.velocity(safeVelocity(velocity));
            }
        }
        prop.holder = holder;
        MoreGelsCoat.washLegacyCleanser(entity);
        washIfWet(prop);
        MoreGelsAdhesion.releaseNative(entity);
        boolean stuck = PropGravity.stuck(entity);
        boolean frozen=GlacierPhysics.frozen(entity);
        prop.body.physicalProperties(GlacierPhysics.weight(entity),GlacierPhysics.air(entity),frozen);
        boolean free = holder == null && !entity.isFizzling() && !stuck && !frozen;
        prop.body.free(free);
        prop.body.canTopple(free && entity instanceof TurretEntity && ((TurretEntity) entity).getState().isStanding());
        prop.body.limitPropulsion = free && GelHelper.present(level);
        GelType material=free?MoreGelsCoat.physics(entity,prop.access.sableprops$coating().gel):GelType.NONE;
        if(free&&material==GelType.NONE&&GlacierPhysics.frictionless(entity)) material=GelType.FRICTIONLESS;
        space.material(prop.body,material);
        if (holder == null) {
            resetCarry(prop);
        }
        if (entity.isFizzling() && holder == null) {
            prop.body.velocity(safeVelocity(velocity));
        }
        PropGravity.apply(prop.body, entity, holder != null || entity.isFizzling() || frozen, stuck);
        prop.adhesionGravity=free?MoreGelsAdhesion.find(level,entity,prop.body.center(),
            bounds(prop,prop.body.center(),prop.body.rotation()),direction->support(prop,direction),prop.adhesionGravity):null;
        if(prop.adhesionGravity!=null) prop.body.gravity(prop.adhesionGravity,1);
        if(free&&prop.adhesionGravity==null) PropBuoyancy.apply(level,entity,prop.body,prop.localBox);
        if (prop.tipRequested && holder == null && entity instanceof TurretEntity && ((TurretEntity) entity).getState().isStanding()) {
            Vector3d side = velocity.func_216372_d(1, 0, 1).func_72432_b();
            if (side.func_189985_c() < 1e-6) {
                side = entity.func_70040_Z().func_216372_d(1, 0, 1).func_72432_b();
            }
            prop.body.impulse(side.func_186678_a(0.55), prop.body.center().func_72441_c(0, prop.halfHeight * 0.8, 0));
            prop.nextTipTick = level.func_82737_E() + 12;
        }
        prop.tipRequested = false;
        if (free && MoreGelsMetal.available()) {
            applySculptureMetalPull(prop);
        }
        if (free && prop.access.sableprops$coating().gel != GelType.REPULSION) {
            ButtonPhysics.assist(level,prop.body,bounds(prop,prop.body.center(),prop.body.rotation()));
        }
    }

    // MoreGels' pullOn only scans real block cells, so gel patches on
    // sculpture surfaces are invisible to it. Apply the same falloff formula
    // directly to the body.
    private void applySculptureMetalPull(Prop prop) {
        Vector3d center = prop.body.center();
        AxisAlignedBB reach = new AxisAlignedBB(center, center).func_186662_g(5.0);
        Vector3d[] pull = {Vector3d.field_186680_a};
        Sculpture.forEachGelPatch(level, reach, (surface, outward, gel) -> {
            if (!MoreGelsMetal.isMetalGel(gel)) {
                return;
            }
            Vector3d offset = surface.func_178788_d(center);
            double distance = offset.func_72433_c();
            if (distance > 5.0 || distance < 0.05) {
                return;
            }
            double gap = center.func_178788_d(surface).func_72430_b(outward)
                - support(prop, outward.func_216371_e());
            double gate = contactGate(gap);
            if (gate <= 0) {
                return;
            }
            double falloff = 1.0 - distance / 5.0;
            double force = 0.14 * falloff * falloff * MoreGelsMetal.PULL_SCALE * gate;
            pull[0] = pull[0].func_178787_e(offset.func_72432_b()
                .func_186678_a(MoreGelsMetal.attractsMetal(gel) ? force : -force));
        });
        if (pull[0].func_189985_c() > 1e-9) {
            prop.body.velocity(prop.body.velocity().func_178787_e(pull[0]));
        }
    }

    // MoreGels' pullOn pulls the entity's center toward each gel face point,
    // so a simulated prop keeps accelerating into the surface and jitters.
    // Re-scan faces here and fade each pull out as the prop's near face
    // reaches the gel, pinning it face-to-face instead.
    public static Vector3d faceAwareMetalPull(LivingEntity entity, AxisAlignedBB reach) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.body == null || prop.holder != null
            || !MoreGelsMetal.available()) {
            return null;
        }
        Vector3d center = prop.body.center();
        Vector3d pull = Vector3d.field_186680_a;
        for (BlockPos pos : BlockPos.func_218278_a(
            new BlockPos(reach.field_72340_a, reach.field_72338_b, reach.field_72339_c),
            new BlockPos(reach.field_72336_d, reach.field_72337_e, reach.field_72334_f))) {
            BlockState state = MoreGelsMetal.state(entity.field_70170_p, pos);
            if (state == null || !MoreGelsMetal.isMetalGel(state)) {
                continue;
            }
            boolean attracts = MoreGelsMetal.attractsMetal(state);
            for (Direction side : Direction.values()) {
                if (!state.func_177229_b(AbstractGelBlock.STATES.get(side))) {
                    continue;
                }
                // The flag points toward the backing block. The exposed face
                // lies inside this gel cell, with the opposite outward normal.
                Vector3d face = Vector3d.func_237489_a_(pos).func_178787_e(
                    Vector3d.func_237491_b_(side.func_176730_m())
                        .func_186678_a(.5 - PanelGel.THICKNESS));
                Vector3d offset = face.func_178788_d(center);
                double distance = offset.func_72433_c();
                if (distance > 5.0 || distance < 0.05) {
                    continue;
                }
                Vector3d normal = Vector3d.func_237491_b_(side.func_176730_m()).func_216371_e();
                double gap = center.func_178788_d(face).func_72430_b(normal)
                    - support(prop, normal.func_216371_e());
                double gate = attracts?contactGate(gap):1;
                if (gate <= 0) {
                    continue;
                }
                double falloff = 1.0 - distance / 5.0;
                double force = 0.14 * falloff * falloff * MoreGelsMetal.PULL_SCALE * gate;
                Vector3d toward=MoreGelsAdhesion.overlaps(bounds(prop,center,prop.body.rotation()),new AxisAlignedBB(pos),normal)
                    ?normal.func_216371_e():offset.func_72432_b();
                pull = pull.func_178787_e(toward
                    .func_186678_a(attracts ? force : -force));
            }
        }
        // Zero means handled: null would restore the original center-seeking pull.
        return pull;
    }

    // The coat pull aims at the coated entity's center, so a metal prop rams
    // into it and shoves it around. Fade the pull out by the remaining gap
    // between the two surfaces so they settle face-to-face instead. The mixin
    // passes pullAround's own source entity so the gap is measured to the
    // actual magnet, not a guessed one.
    public static boolean applyCoatPull(TestElementEntity entity, Vector3d velocity,
        LivingEntity source) {
        PropSimulation simulation = LEVELS.get(entity.field_70170_p);
        Prop prop = simulation == null ? null : simulation.props.get(entity);
        if (prop == null || prop.body == null || prop.holder != null || entity.isFizzling()) {
            return false;
        }
        Vector3d motion = entity.func_213322_ci();
        Vector3d pull = velocity.func_178788_d(motion);
        // Each coated source writes the entity separately, so accumulate on the
        // body: overwriting with motion + pull would erase the pull from every
        // source handled earlier in the tick.
        prop.body.velocity(prop.body.velocity().func_178787_e(
            safeVelocity(coatPullGate(simulation, prop, entity, source, pull))));
        return true;
    }

    private static Vector3d coatPullGate(PropSimulation simulation, Prop prop,
        TestElementEntity entity, LivingEntity source, Vector3d pull) {
        double magnitude = pull.func_72433_c();
        if (magnitude < 1e-9) {
            return pull;
        }
        Vector3d direction = pull.func_72432_b();
        Vector3d center = entity.func_213303_ch()
            .func_72441_c(0, entity.func_213302_cg() * 0.5, 0);
        Vector3d sourceCenter = source.func_213303_ch()
            .func_72441_c(0, source.func_213302_cg() * 0.5, 0);
        double toward = sourceCenter.func_178788_d(center).func_72430_b(direction);
        if (toward <= 0) {
            // Repel gel pushes away from the source; no contact fade needed.
            return pull;
        }
        Prop sourceProp = source instanceof TestElementEntity
            ? simulation.props.get(source) : null;
        double sourceExtent = sourceProp != null && sourceProp.body != null
            ? support(sourceProp, direction.func_216371_e())
            : extentAlong(source.func_174813_aQ(), direction);
        double gap = toward - sourceExtent - support(prop, direction);
        return pull.func_186678_a(contactGate(gap));
    }

    // The pull fades out across the last 0.12 of approach but keeps a little
    // force until the face presses slightly past the surface, so props settle
    // into contact instead of hovering a fraction of a block off the gel.
    private static final double CONTACT_UNDERSHOOT = 0.005;

    private static double contactGate(double gap) {
        return Math.min(1, Math.max(0, gap + CONTACT_UNDERSHOOT) / 0.12);
    }

    // Support distance from the body's pivot to its surface along dir.
    private static double support(Prop prop, Vector3d dir) {
        Vector3d local = Rotations.rotateBetween(prop.body.rotation(), IDENTITY, dir);
        AxisAlignedBB box = prop.localBox;
        return local.func_72430_b(box.func_189972_c())
            + Math.abs(local.field_72450_a) * box.func_216364_b() * .5
            + Math.abs(local.field_72448_b) * box.func_216360_c() * .5
            + Math.abs(local.field_72449_c) * box.func_216362_d() * .5;
    }

    private static double extentAlong(AxisAlignedBB box, Vector3d dir) {
        return Math.abs(dir.field_72450_a) * box.func_216364_b() * .5
            + Math.abs(dir.field_72448_b) * box.func_216360_c() * .5
            + Math.abs(dir.field_72449_c) * box.func_216362_d() * .5;
    }

    private void prepareCarry(Prop prop, Entity holder) {
        resolveHolderPortal(prop, holder);
        float yaw = holder.field_70177_z;
        if (prop.holder != holder || prop.carryTarget == null) {
            prop.carryRotation = Rotations.upright(yaw);
            prop.carryRoute.clear();
            prop.worldCarryBody = null;
            prop.worldCarryAim = null;
            Vector3d body = prop.body.center();
            prop.carryRoute.addAll(CarryRouting.routeToHeldBody(level, holder, body, prop.halfHeight));
            PortalEntity holderEntry = prop.holderPortal;
            if (holderEntry != null && prop.carryRoute.isEmpty()
                && Double.isFinite(carryCrossingDistance(holderEntry, body, holder.func_174813_aQ().func_189972_c(),
                    HOLDER_PORTAL_TRAVEL_SQUARED, holder.func_213302_cg() * 0.5 + 0.2))) {
                prop.carryRoute.add(holderEntry.getOtherPortal().get());
            }
            for (PortalEntity entry : prop.carryRoute) {
                prop.carryRotation = NativeSpace.rotateThrough(entry, prop.carryRotation);
            }
            prop.body.snapRotation(prop.carryRotation);
            prop.carryTarget = body;
            prop.carryAimRoute.clear();
            prop.carryAimRoute.addAll(prop.carryRoute);
            prop.rebaseCarryYaw = holderEntry == null ? 0 : 2;
            prop.epoch++;
        } else if (prop.rebaseCarryYaw == 0) {
            Vec3 carryUp = new Vec3(UP);
            for (PortalEntity entry : prop.carryRoute) {
                carryUp = entry.teleportVector(carryUp);
            }
            Vector3d up = prop.worldCarryBody == null ? carryUp.to3d() : prop.worldCarryBody.vector(carryUp.to3d());
            prop.carryRotation = Rotations.turnAround(prop.carryRotation, up, prop.carryYaw - yaw);
        } else {
            prop.rebaseCarryYaw--;
        }
        prop.carryYaw = yaw;
        if (prop.worldCarryBody != null && !prop.worldCarryBody.active(level)
            || prop.worldCarryAim != null && !prop.worldCarryAim.active(level)) {
            prop.worldCarryBody = null;
            prop.worldCarryAim = null;
            prop.carryTarget = prop.body.center();
        }
        if (prop.carryRoute.stream().anyMatch(portal -> !PropPortals.linkedHere(level, portal))) {
            prop.carryRoute.clear();
        }
        if (prop.carryAimRoute.stream().anyMatch(portal -> !PropPortals.linkedHere(level, portal))) {
            prop.carryAimRoute.clear();
            prop.carryAimRoute.addAll(prop.carryRoute);
            prop.carryTarget = prop.body.center();
        }
        // The first anchor in the new frame can arrive before the player's movement packet.
        CarryAim aim = prop.pendingAim;
        if (aim != null && prop.holderPortalOrigin == null) {
            prop.pendingAim = null;
            Vector3d target = aim.feet.func_72441_c(0, prop.halfHeight, 0);
            WorldPropPortals.Route worldAim = hasPortalModMod && aim.holder == holder && aim.route.isEmpty()
                ? WorldPropPortals.aim(holder, aim.feet) : null;
            if (worldAim != null) {
                prop.carryTarget = worldAim.point(worldAim.reverse().point(aim.feet).func_72441_c(0, prop.halfHeight, 0));
                prop.worldCarryAim = worldAim;
                prop.carryAimRoute.clear();
            } else if (aim.holder == holder && aim.route.stream().allMatch(portal -> PropPortals.linkedHere(level, portal))
                && CarryRouting.distance(holder.func_174824_e(1), target, aim.route) <= CarryRouting.MAX_SEARCH_DISTANCE + 1) {
                sableprops$debug("aim accepted: target=" + target);
                // The body's route changes only at a physical portal crossing.
                // A direct aim still pulls it back through the recorded exit.
                prop.carryTarget = target;
                prop.worldCarryAim = null;
                prop.carryAimRoute.clear();
                prop.carryAimRoute.addAll(aim.route);
            } else {
                sableprops$debug("aim rejected: holderMatch=" + (aim.holder == holder)
                    + " routeOk=" + aim.route.stream().allMatch(portal -> PropPortals.linkedHere(level, portal))
                    + " dist=" + CarryRouting.distance(holder.func_174824_e(1), target, aim.route));
            }
        } else if (aim != null) {
            sableprops$debug("aim blocked by holderPortalOrigin=" + prop.holderPortalOrigin);
        }
        prop.carryPath.clear();
        prop.carryPath.addAll(CarryRouting.between(prop.carryRoute, prop.carryAimRoute, entry -> entry.getOtherPortal().orElse(null)));
    }

    private static void updateCarryRange(Prop prop, Entity holder) {
        Vector3d eye = holder.func_174824_e(1);
        Vector3d velocity = prop.carryEye == null ? Vector3d.field_186680_a : eye.func_178788_d(prop.carryEye).func_186678_a(TPS);
        Vector3d body = prop.body.center();
        Vector3d motion = prop.body.velocity();
        if (prop.worldCarryBody != null) {
            WorldPropPortals.Route reverse = prop.worldCarryBody.reverse();
            body = reverse.point(body);
            motion = reverse.vector(motion);
        }
        double separation = CarryRouting.separatingSpeed(eye, body, velocity, motion, prop.carryRoute);
        if (!prop.carryRoute.isEmpty()) {
            Vector3d away = eye.func_178788_d(prop.carryRoute.get(0).func_213303_ch()).func_72432_b();
            separation = Math.max(separation, velocity.func_72430_b(away));
        }
        prop.carryRangeAllowance = CarryMotion.rangeAllowance(prop.carryRangeAllowance, separation);
        prop.carryEye = eye;
    }

    private void updateCarryRecovery(Prop prop, Entity holder) {
        Vector3d eye = prop.carryEye;
        Vector3d body = bodyInHolderFrame(prop);
        prop.recoveringCarry = false;
        prop.carryRecoveryTarget = null;
        if (body == null || prop.holderPortalOrigin != null) {
            return;
        }
        double gap = carrySeparation(prop, body);
        Vector3d origin = CarryRouting.aimOrigin(holder, prop.halfHeight);
        Vector3d look = holder.func_70040_Z();
        Vector3d crosshairTarget = origin.func_178787_e(look.func_186678_a(CarryRouting.HOLD_DISTANCE));
        Vector3d goal = origin.func_178787_e(look.func_186678_a(1.25));
        prop.recoveringCarry = prop.carryRecovery.update(gap, crosshairTarget.func_72438_d(body), level.func_82737_E(), prop.carryRangeAllowance);
        boolean awayFromPortal = !prop.carryRoute.isEmpty()
            && eye.func_72438_d(prop.carryRoute.get(0).func_213303_ch()) >= 3 + prop.carryRangeAllowance;
        if (!prop.recoveringCarry || prop.worldCarryAim != null || (!prop.carryAimRoute.isEmpty()
            && !awayFromPortal && prop.carryAimRoute.equals(CarryRouting.trace(level, origin, crosshairTarget, portal -> true)))) {
            return;
        }
        BlockRayTraceResult obstruction = level.func_217299_a(new RayTraceContext(eye, goal,
            RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, holder));
        if (obstruction.func_216346_c() != RayTraceResult.Type.MISS) {
            double clear = Math.max(0.2, eye.func_72438_d(obstruction.func_216347_e()) - prop.width * 0.5);
            goal = eye.func_178787_e(goal.func_178788_d(eye).func_72432_b().func_186678_a(clear));
        }
        prop.carryRecoveryTarget = goal;
    }

    private static Vector3d carryPoint(Prop prop) {
        Vector3d center = prop.body.center();
        if (prop.worldCarryAim != null || prop.worldCarryBody != null) {
            Vector3d target = prop.carryRecoveryTarget != null ? prop.carryRecoveryTarget
                : prop.worldCarryAim == null ? prop.carryTarget : prop.worldCarryAim.reverse().point(prop.carryTarget);
            return prop.worldCarryBody == null ? target : prop.worldCarryBody.point(target);
        }
        Vector3d target = prop.carryRecoveryTarget == null ? CarryRouting.unfold(prop.carryTarget, prop.carryPath)
            : CarryRouting.transformCenter(prop.carryRecoveryTarget, prop.carryRoute);
        if (target == null) {
            return center;
        }
        PortalEntity entry = carryEntrance(prop);
        if(entry!=null&&prop.carryPath.size()>1&&prop.carryPath.size()>prop.carryAimRoute.size()
            &&entry.getOtherPortal().flatMap(PortalEntity::getOtherPortal).orElse(null)!=entry) {
            Vector3d normal=PropPortals.normal(entry);
            Vector3d waypoint=entry.func_174813_aQ().func_189972_c();
            return waypoint.func_178788_d(normal.func_186678_a(PropPortals.depth(entry,waypoint)+.6));
        }
        PortalEntity portal = entry == null ? prop.exit : entry;
        if (portal == null || !prop.recoveringCarry) {
            return target;
        }
        Vector3d normal = PropPortals.normal(portal);
        Vector3d up = portal.getSourceBasis().getY().to3d();
        Vector3d origin = portal.func_213303_ch();
        AxisAlignedBB hull = bounds(prop, center, prop.body.rotation());
        return entry == null ? PortalFit.leave(center, target, hull, origin, up, normal, true)
            : PortalFit.approach(center, target, hull, origin, up, normal, true);
    }

    private static Vector3d bodyInHolderFrame(Prop prop) {
        return prop.worldCarryBody != null ? prop.worldCarryBody.reverse().point(prop.body.center())
            : CarryRouting.unfold(prop.body.center(), prop.carryRoute);
    }

    private static WorldPropPortals.Route worldCarryEntrance(Prop prop) {
        if (prop.worldCarryBody != null) {
            return prop.carryRecoveryTarget != null || !prop.worldCarryBody.same(prop.worldCarryAim)
                ? prop.worldCarryBody.reverse() : null;
        }
        return prop.carryRecoveryTarget == null ? prop.worldCarryAim : null;
    }

    private static PortalEntity carryEntrance(Prop prop) {
        if (prop.carryRecoveryTarget == null) {
            return prop.carryPath.isEmpty() ? null : prop.carryPath.get(0);
        }
        int last = prop.carryRoute.size() - 1;
        return last < 0 ? null : prop.carryRoute.get(last).getOtherPortal().orElse(null);
    }

    private static Quaternion carryOrientation(Prop prop) {
        if (!prop.recoveringCarry) {
            return prop.carryRotation;
        }
        PortalEntity entry = carryEntrance(prop);
        PortalEntity portal = entry == null ? prop.exit : entry;
        if (portal == null) {
            return prop.carryRotation;
        }
        Vector3d normal = PropPortals.normal(portal);
        Vector3d center = prop.body.center();
        AxisAlignedBB desired = bounds(prop, center, prop.carryRotation);
        double depth = PropPortals.depth(portal, center);
        if (depth > PortalFit.span(desired, normal) * .5 + (entry == null ? .05 : .55)) {
            return prop.carryRotation;
        }
        return PortalFit.nearestFit(prop.localBox, prop.carryRotation, portal.getSourceBasis().getY().to3d(), normal);
    }

    private static boolean advanceHeld(Prop prop) {
        WorldPropPortals.Route worldEntry = worldCarryEntrance(prop);
        if (worldEntry != null && worldEntry.hit(prop.carryStepFrom, prop.body.center()) >= 0) {
            teleportWorld(prop, worldEntry);
            Quaternion turn = worldEntry.rotation();
            turn.func_195890_a(prop.carryRotation);
            prop.carryRotation = turn;
            prop.worldCarryBody = prop.worldCarryBody == null ? worldEntry : null;
            prop.rebaseCarryYaw = 2;
            return true;
        }
        PortalEntity entry = carryEntrance(prop);
        if (entry == null || PropPortals.crossing(Collections.singletonList(entry), prop.carryStepFrom, prop.body.center()) == null) {
            return false;
        }
        prop.exit = entry.getOtherPortal().get();
        Vector3d center = entry.teleportPoint(new Vec3(prop.body.center())).to3d();
        Vector3d velocity = entry.teleportVector(new Vec3(prop.body.velocity())).to3d();
        prop.body.teleport(PropPortals.keepInFront(prop.exit, center), velocity, Collections.singletonList(entry));
        prop.carryRotation = NativeSpace.rotateThrough(entry, prop.carryRotation);
        CarryRouting.movePropThrough(prop.carryRoute, entry, prop.exit);
        CarryRouting.moveHolderThrough(prop.carryPath, entry, prop.exit);
        prop.rebaseCarryYaw = 2;
        prop.epoch++;
        return true;
    }

    private static void enforceCarryRange(Prop prop) {
        if (prop.body != null && prop.holder != null && prop.entity.func_184187_bx() == prop.holder
            && prop.entity.field_70170_p.func_82737_E() >= prop.holderPortalDeadline
            && exceedsCarryRange(prop)) {
            prop.entity.func_184210_p();
            if (prop.holder instanceof ServerPlayerEntity) {
                ServerPlayerEntity holder = (ServerPlayerEntity) prop.holder;
                if (holder.field_71135_a != null) {
                    holder.field_71135_a.func_147359_a(new SSetPassengersPacket(holder));
                }
            }
            move(prop.entity, bodyFeet(prop));
            resetCarry(prop);
        }
    }

    private static boolean exceedsCarryRange(Prop prop) {
        Vector3d body = bodyInHolderFrame(prop);
        return body == null || carrySeparation(prop, body) > CarryRouting.MAX_DISTANCE + prop.carryRangeAllowance;
    }

    private static double carrySeparation(Prop prop, Vector3d body) {
        double distance = body.func_72438_d(prop.carryEye);
        return prop.carryRoute.isEmpty() ? distance : Math.max(distance,
            prop.carryEye.func_72438_d(prop.carryRoute.get(0).func_213303_ch()));
    }

    private static void resetCarry(Prop prop) {
        prop.holder = null;
        prop.holderPortal = null;
        prop.holderPortalOrigin = null;
        prop.holderPortalDeadline = 0;
        prop.carryTarget = null;
        prop.carryEye = null;
        prop.recoveringCarry = false;
        prop.carryRecoveryTarget = null;
        prop.carryRecovery.reset();
        prop.pendingAim = null;
        prop.carryRoute.clear();
        prop.carryAimRoute.clear();
        prop.carryPath.clear();
        prop.worldCarryBody = null;
        prop.worldCarryAim = null;
    }

    private PortalEntity carryPortal(Vector3d previous, Vector3d target, PortalEntity preferred,
        double maxDistanceSquared, double arrivalAllowance) {
        double direct = previous.func_72436_e(target);
        if (!Double.isFinite(direct) || direct < 1e-6) {
            return null;
        }
        PortalEntity match = null;
        double best = direct;
        for (PortalEntity portal : PortalEntity.getOpenPortals(level,
            new AxisAlignedBB(previous, previous).func_186662_g(Math.sqrt(maxDistanceSquared)),
            entry -> PropPortals.linkedHere(level, entry))) {
            double distance = carryCrossingDistance(portal, previous, target, maxDistanceSquared, arrivalAllowance);
            if (distance < best || match != null && portal == preferred && distance == best) {
                match = portal;
                best = distance;
            }
        }
        return match;
    }

    private double carryCrossingDistance(PortalEntity portal, Vector3d previous, Vector3d target,
        double maxDistanceSquared, double arrivalAllowance) {
        if (!PropPortals.linkedHere(level, portal)) {
            return Double.POSITIVE_INFINITY;
        }
        PortalEntity exit = portal.getOtherPortal().get();
        Vector3d origin = portal.func_213303_ch();
        Vector3d normal = new Vec3(portal.getNormal()).to3d();
        // Unfold the exit-side anchor so the segment can be tested in the entrance frame.
        Vector3d unfolded = exit.teleportPoint(new Vec3(target)).to3d();
        double start = previous.func_178788_d(origin).func_72430_b(normal);
        double end = unfolded.func_178788_d(origin).func_72430_b(normal);
        double length = previous.func_72436_e(unfolded);
        if (start < -0.20 || end > arrivalAllowance || length > maxDistanceSquared
            || (end >= start - 0.005 && (arrivalAllowance <= 0.10 || end <= 0))) {
            return Double.POSITIVE_INFINITY;
        }
        double fraction = end > 0 ? 1 : Math.max(0, Math.min(1, start / (start - end)));
        Vector3d contact = previous.func_178787_e(unfolded.func_178788_d(previous).func_186678_a(fraction));
        return portal.arePointsAlignedToPortal(new Vec3(contact)) ? length : Double.POSITIVE_INFINITY;
    }

    private AxisAlignedBB searchBounds(Prop prop) {
        Vector3d sweep = prop.body.velocity().func_186678_a(1 / TPS);
        AxisAlignedBB physical = bounds(prop, prop.body.center(), prop.body.rotation());
        if (prop.carryTarget != null) {
            Vector3d target = carryPoint(prop);
            if (physical.func_189972_c().func_72436_e(target) < 16) {
                physical = physical.func_216361_a(target.func_178788_d(physical.func_189972_c()));
            }
        }
        return physical.func_216361_a(sweep).func_186662_g(1.5);
    }

    private void syncZones(List<Prop> active) {
        zoneBodies.entrySet().removeIf(entry->{if(active.contains(entry.getKey())&&entry.getKey().body!=null) return false;
            entry.getValue().values().forEach(space::remove);return true;});
        for(Prop prop:active) {
            if(prop.body==null) continue;
            Vector3d motion=prop.body.velocity().func_186678_a(1/(TPS*NativeSpace.STEPS_PER_TICK));
            if(prop.holder!=null&&prop.carryStepTarget!=null) motion=prop.carryStepTarget.func_178788_d(prop.body.center());
            List<AxisAlignedBB> walls=GlacierPhysics.zoneWalls(prop.entity,bounds(prop,prop.body.center(),prop.body.rotation()),motion);
            Map<AxisAlignedBB,NativeSpace.Body> previous=zoneBodies.computeIfAbsent(prop,key->new HashMap<>());
            previous.entrySet().removeIf(entry->{if(walls.contains(entry.getKey())) return false;space.remove(entry.getValue());return true;});
            for(AxisAlignedBB wall:walls) if(!previous.containsKey(wall)&&wall.func_216364_b()>1e-6&&wall.func_216360_c()>1e-6&&wall.func_216362_d()>1e-6) {
                NativeSpace.Body collider=space.create(wall,Box3D.b3_staticBody,null,null);
                collider.onlyEntity=prop.entity;previous.put(wall,collider);
            }
        }
    }

    private void updateTerrain(List<Prop> active) {
        Set<BlockPos> needed = new HashSet<>();
        List<AxisAlignedBB> searches = new ArrayList<>(active.size());
        for (Prop prop : active) {
            AxisAlignedBB search = searchBounds(prop);
            searches.add(search);
            BlockPos.func_239581_a_(search).forEach(pos -> needed.add(pos.func_185334_h()));
        }
        syncBridges(searches);
        syncPlatforms(searches);
        if (hasPortalModMod) {
            PanelCollisions.includeOrigins(level, searches, needed);
        }
        if (hasPortalModMod || Sculpture.present(level) || !movingPanels.isEmpty()) {
            syncMovingPanels(searches);
        }
        terrain.entrySet().removeIf(entry -> {
            if (needed.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().values().forEach(space::remove);
            return true;
        });
        for (BlockPos block : needed) {
            if (isLoaded(block)) {
                syncTerrain(block);
            } else {
                Map<AxisAlignedBB, NativeSpace.Body> unloaded = terrain.remove(block);
                if (unloaded != null) {
                    unloaded.values().forEach(space::remove);
                }
            }
        }
    }

    private void syncPlatforms(List<AxisAlignedBB> searches) {
        Map<Entity,List<PanelFrame>> needed=AperturePlatforms.near(level,searches);
        platformBodies.entrySet().removeIf(entry->{if(needed.containsKey(entry.getKey()))return false;entry.getValue().bodies.forEach(space::remove);return true;});
        needed.forEach((entity,frames)-> {
            PlatformMotion motion=platformBodies.get(entity);
            if(motion==null||motion.bodies.size()!=frames.size()) {
                if(motion!=null) motion.bodies.forEach(space::remove);
                motion=new PlatformMotion();
                for(PanelFrame frame:frames) motion.bodies.add(space.createMovingPanel(frame));
                motion.after=frames;platformBodies.put(entity,motion);
            }
            motion.before=motion.after;motion.after=frames;
        });
    }
    private void drivePlatforms(int step) {
        float start=(float)step/NativeSpace.STEPS_PER_TICK,end=(float)(step+1)/NativeSpace.STEPS_PER_TICK;
        for(PlatformMotion motion:platformBodies.values()) for(int i=0;i<motion.bodies.size();i++) {
            PanelFrame before=motion.before.get(i),after=motion.after.get(i);
            motion.bodies.get(i).drivePanel(before.interpolate(after,start),before.interpolate(after,end));
        }
    }
    private static final class PlatformMotion {
        final List<NativeSpace.Body> bodies=new ArrayList<>();List<PanelFrame> before,after;
    }

    private void syncBridges(List<AxisAlignedBB> searches) {
        if (!HardLightBridges.available() && bridgeBodies.isEmpty()) return;
        Map<Entity, PanelFrame> needed = new IdentityHashMap<>();
        for (AxisAlignedBB search : searches) {
            for (Entity bridge : level.func_175674_a(null, search, HardLightBridges::supports)) {
                PanelFrame frame = HardLightBridges.frame(bridge);
                if (frame != null) needed.put(bridge, frame);
            }
        }
        bridgeBodies.entrySet().removeIf(entry -> {
            if (needed.containsKey(entry.getKey())) return false;
            space.remove(entry.getValue()); return true;
        });
        needed.forEach((bridge, frame) -> {
            NativeSpace.Body body = bridgeBodies.get(bridge);
            if (body == null) bridgeBodies.put(bridge, space.createMovingPanel(frame));
            else body.drivePanel(frame, frame);
        });
    }

    private void syncMovingPanels(List<AxisAlignedBB> searches) {
        Map<BlockPos, PanelMotion.Sweep> sweeps = PanelMotion.sweeps(level);
        movingPanels.entrySet().removeIf(entry -> {
            if (sweeps.containsKey(entry.getKey())) {
                return false;
            }
            entry.getValue().values().forEach(space::remove);
            return true;
        });
        sweeps.forEach((pos, sweep) -> {
            Map<Object, NativeSpace.Body> bodies = movingPanels.remove(pos);
            Map<Object, NativeSpace.Body> previous = bodies == null ? Collections.emptyMap() : bodies;
            Map<Object, NativeSpace.Body> next = new HashMap<>();
            for (PanelMotion.Sweep part : sweep.parts()) {
                if (searches.stream().anyMatch(part.bounds::func_72326_a)) {
                    Object key = part.key;
                    NativeSpace.Body body = previous.get(key);
                    if (body != null) {
                        previous.remove(key);
                    } else if (part.isLinked() || part.sculpture) {
                        body = space.createLinkedPanelPart(part.before, pos);
                    } else {
                        body = part == sweep || part.key instanceof Integer
                            ? space.createMovingPanel(part.before, pos) : space.createMovingPanel(part.before);
                    }
                    space.material(body, part.material);
                    next.put(key, body);
                }
            }
            previous.values().forEach(space::remove);
            if (!next.isEmpty()) {
                movingPanels.put(pos, next);
            }
        });
    }

    private void driveMovingPanels(int step) {
        if (movingPanels.isEmpty()) {
            return;
        }
        Map<BlockPos, PanelMotion.Sweep> sweeps = PanelMotion.sweeps(level);
        float from = step / (float) NativeSpace.STEPS_PER_TICK;
        float to = (step + 1) / (float) NativeSpace.STEPS_PER_TICK;
        movingPanels.forEach((pos, bodies) -> {
            for (PanelMotion.Sweep part : sweeps.get(pos).parts()) {
                NativeSpace.Body body = bodies.get(part.key);
                if (body != null) {
                    body.drivePanel(part.before.interpolate(part.after, from), part.before.interpolate(part.after, to));
                }
            }
        });
    }

    private void syncTerrain(BlockPos block) {
        BlockState state = level.func_180495_p(block);
        GelType gel = GelType.surface(state.func_177230_c());
        if (state.func_177230_c() instanceof AbstractGelBlock) {
            syncGelFaces(block, state, gel);
            return;
        }
        Entity representative = props.isEmpty() ? null : props.keySet().iterator().next();
        List<AxisAlignedBB> shape = (representative != null && GlacierFields.isField(state)
            ? GlacierFields.physicsShape(level, block, state, representative)
            : hasPortalModMod ? PanelCollisions.shape(level, block, state,
            props.isEmpty() ? null : props.keySet().iterator().next()) : state.func_196952_d(level, block))
            .func_197756_d();
        Map<AxisAlignedBB, NativeSpace.Body> existing = terrain.get(block);
        if (existing != null && existing.keySet().containsAll(shape) && existing.size() == shape.size()
            && existing.values().stream().noneMatch(body -> body.gelTerrain)) {
            return;
        }
        if (existing != null) {
            existing.values().forEach(space::remove);
        }
        if (shape.isEmpty()) {
            terrain.remove(block);
            return;
        }
        Map<AxisAlignedBB, NativeSpace.Body> updated = new HashMap<>();
        for (AxisAlignedBB box : shape) {
            if (box.func_216364_b() > 1e-5 && box.func_216360_c() > 1e-5 && box.func_216362_d() > 1e-5) {
                NativeSpace.Body body=space.createTerrain(box, block);
                if(state.func_177230_c() instanceof SuperButtonBlock) space.friction(body,.02f);
                updated.put(box, body);
            }
        }
        terrain.put(block, updated);
    }

    private void syncGelFaces(BlockPos block, BlockState state, GelType gel) {
        Map<AxisAlignedBB, NativeSpace.Body> previous = terrain.getOrDefault(block, Collections.emptyMap());
        Map<AxisAlignedBB, NativeSpace.Body> faces = new HashMap<>();
        for (Direction side : Direction.values()) {
            if (state.func_177229_b(AbstractGelBlock.STATES.get(side))) {
                for (AxisAlignedBB bounds : AbstractGelBlock.SHAPES.get(side).getShape().func_197756_d()) {
                    NativeSpace.Body body = previous.get(bounds);
                    if (body == null || !body.gelTerrain) {
                        body = space.createTerrain(bounds, block, block.func_177972_a(side), gel);
                    } else {
                        space.material(body, gel);
                    }
                    faces.put(bounds, body);
                }
            }
        }
        previous.forEach((bounds, body) -> {
            if (faces.get(bounds) != body) {
                space.remove(body);
            }
        });
        if (faces.isEmpty()) {
            terrain.remove(block);
        } else {
            terrain.put(block, faces);
        }
    }

    private void updateProxies(List<Prop> active, boolean firstStep) {
        Set<Entity> nearby = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Prop prop : active) {
            nearby.addAll(level.func_175647_a(LivingEntity.class, searchBounds(prop), entity -> {
                Prop other = props.get(entity);
                return entity.func_70089_S() && !entity.func_175149_v() && !entity.field_70145_X && !AperturePlatforms.supports(entity)
                    && (other == null || other.body == null);
            }));
        }
        proxies.entrySet().removeIf(entry -> {
            if (nearby.contains(entry.getKey())) {
                return false;
            }
            space.remove(entry.getValue().body);
            return true;
        });
        for (Entity entity : nearby) {
            AxisAlignedBB bounds = entity.func_174813_aQ();
            Proxy proxy = proxies.get(entity);
            double width = bounds.func_216364_b();
            double height = bounds.func_216360_c();
            if (proxy != null && (proxy.width != width || proxy.height != height)) {
                space.remove(proxy.body);
                proxy = null;
                proxies.remove(entity);
            }
            if (proxy == null && width > 0 && height > 0 && bounds.func_216362_d() > 0) {
                proxy = new Proxy(width, height, space.create(bounds, Box3D.b3_kinematicBody, null, null));
                if (entity instanceof ServerPlayerEntity) {
                    proxy.body.playerProxy((ServerPlayerEntity) entity);
                }
                proxies.put(entity, proxy);
            }
            if (proxy != null) {
                Vector3d center = bounds.func_189972_c();
                proxy.motion = firstStep && proxy.center != null ? center.func_178788_d(proxy.center) : Vector3d.field_186680_a;
                if (!center.equals(proxy.center)) {
                    proxy.center = center;
                    proxy.body.moveTo(center);
                }
            }
        }
        for (Prop prop : active) {
            Set<Integer> ignored = new HashSet<>();
            AxisAlignedBB support = bounds(prop, prop.body.center(), prop.body.rotation());
            AxisAlignedBB entityBox = prop.entity.func_174813_aQ();
            Vector3d strongest = Vector3d.field_186680_a;
            AxisAlignedBB moving = null;
            boolean loose = firstStep && prop.holder == null && !prop.entity.isFizzling();
            for (Map.Entry<Entity, Proxy> entry : proxies.entrySet()) {
                Entity entity = entry.getKey();
                Proxy proxy = entry.getValue();
                AxisAlignedBB rider = entity.func_174813_aQ();
                if (entity == prop.holder || PhysicsProps.standsOn(rider, support) || PhysicsProps.standsOn(rider, entityBox)) {
                    ignored.add(proxy.body.shape());
                } else if (loose) {
                    Vector3d jolt = PhysicsProps.supportJolt(support, rider, proxy.motion);
                    if (jolt.func_189985_c() > strongest.func_189985_c()) {
                        strongest = jolt;
                        moving = rider;
                    }
                }
            }
            space.ignoreProxies(prop.body, ignored);
            if (moving != null) {
                double x = (Math.max(support.field_72340_a, moving.field_72340_a) + Math.min(support.field_72336_d, moving.field_72336_d)) * .5;
                double z = (Math.max(support.field_72339_c, moving.field_72339_c) + Math.min(support.field_72334_f, moving.field_72334_f)) * .5;
                AxisAlignedBB local = prop.localBox;
                double mass = local.func_216364_b() * local.func_216360_c() * local.func_216362_d();
                prop.body.impulse(strongest.func_186678_a(mass), new Vector3d(x, support.field_72338_b, z));
            }
        }
    }

    private void preparePortalOpenings(Prop prop) {
        Vector3d velocity = prop.body.velocity();
        Vector3d center = prop.body.center();
        prop.portals = PortalEntity.getOpenPortals(level, searchBounds(prop), portal -> PropPortals.linkedHere(level, portal));
        Set<BlockPos> openings = new HashSet<>();
        List<PortalEntity> linked = new ArrayList<>();
        Vector3d approach = center.func_178787_e(velocity.func_186678_a(1 / (TPS * NativeSpace.STEPS_PER_TICK)));
        for (PortalEntity portal : prop.portals) {
            Vector3d normal = PropPortals.normal(portal);
            double speed = velocity.func_72430_b(normal);
            boolean entering = prop.holder == null || carryEntrance(prop) == portal;
            double depth = PropPortals.depth(portal, center);
            double clearance = .002 + (normal.field_72448_b > .99 ? 1.0 / 64 : 0);
            boolean aimedThrough = prop.holder != null && PropPortals.depth(portal, prop.carryStepTarget) < 0
                && PropPortals.aligned(portal, prop.carryStepTarget);
            boolean toward = speed <= 1e-4 || aimedThrough;
            boolean linedUp = PropPortals.aligned(portal, approach)
                || aimedThrough && PropPortals.aligned(portal, center);
            if ((entering && toward && depth >= -clearance && linedUp)
                || (portal == prop.exit && PropPortals.aligned(portal, center))) {
                linked.add(portal);
                if (LinkedPanelPortals.owners(portal).isEmpty()) {
                    openings.addAll(portal.getBlocksBehind());
                    PropPortals.addSurfaceBacking(portal, openings);
                }
            }
        }
        if (!prop.portals.contains(prop.exit)) {
            prop.exit = null;
            ((ITeleportable2) prop.entity).removeJustUsedPortal();
        }
        if (hasPortalModMod) {
            if (prop.worldExit != null && (!prop.worldExit.active(level) || !prop.worldExit.nearExit(center))) {
                prop.worldExit = null;
            }
            WorldPropPortals.openings(level, center, approach, bounds(prop, center, prop.body.rotation()),
                worldCarryEntrance(prop), prop.worldExit, prop.holder == null, openings);
        }
        space.openings(prop.body, openings);
        space.linkedOpenings(prop.body, linked);
    }

    private boolean advance(Prop prop) {
        TestElementEntity entity = prop.entity;
        AxisAlignedBB before = entity.func_174813_aQ();
        Vector3d start = entity.func_213303_ch();
        Vector3d simulated = prop.body.center().func_72441_c(0, -prop.halfHeight, 0);
        Vector3d delta = simulated.func_178788_d(start);
        if (!Double.isFinite(delta.func_189985_c())) {
            suspend(prop);
            return false;
        }
        PortalEntity entry = PropPortals.crossing(prop.portals, center(prop), prop.body.center());
        if (hasPortalModMod) {
            Vector3d from = center(prop);
            Vector3d to = prop.body.center();
            WorldPropPortals.Route worldEntry = WorldPropPortals.crossing(level, from, to);
            if (worldEntry != null && (entry == null || worldEntry.hit(from, to) < PropPortals.planeFraction(entry, from, to))) {
                teleportWorld(prop, worldEntry);
                checkFizzlers(prop, before.func_216361_a(delta));
                if (prop.body != null) {
                    checkFizzlers(prop, entity.func_174813_aQ());
                }
                return true;
            }
        }
        if (entry != null) {
            prop.exit = entry.getOtherPortal().get();
            Vector3d destination = entry.teleportPoint(new Vec3(prop.body.center())).to3d();
            Vector3d velocity = entry.teleportVector(new Vec3(prop.body.velocity())).to3d();
            prop.body.teleport(PropPortals.keepInFront(prop.exit, destination), velocity, Collections.singletonList(entry));
            move(entity, bodyFeet(prop));
            entity.func_213317_d(velocity.func_186678_a(1 / TPS));
            ((ITeleportable) entity).setLastUsedPortal(entry.func_145782_y());
            ((ITeleportable2) entity).setJustUsedPortal(prop.exit.func_145782_y());
            ((ITeleportLerpable) entity).setHasUsedPortal(true);
            if (entity instanceof PortalHandler) {
                ((PortalHandler) entity).onTeleport(entry, prop.exit);
            }
            prop.epoch++;
            checkFizzlers(prop, before.func_216361_a(delta));
            if (prop.body != null) {
                checkFizzlers(prop, entity.func_174813_aQ());
            }
            return true;
        }
        entity.func_213317_d(prop.body.velocity().func_186678_a(1 / TPS));
        move(entity, simulated);
        checkFizzlers(prop, before.func_111270_a(entity.func_174813_aQ()));
        return false;
    }

    private static void teleportWorld(Prop prop, WorldPropPortals.Route entry) {
        Vector3d velocity = prop.body.velocity();
        Vector3d exitVelocity = entry.vector(velocity);
        prop.body.teleport(entry.destination(prop.body.center(), velocity), exitVelocity, entry.rotation());
        prop.exit = null;
        prop.worldExit = entry;
        prop.epoch++;
        move(prop.entity, bodyFeet(prop));
        prop.entity.func_213317_d(exitVelocity.func_186678_a(1 / TPS));
        entry.announce(prop.entity);
    }

    private boolean breakImpactGlass(Prop prop) {
        boolean broken = false;
        for (NativeSpace.SurfaceImpact impact : prop.body.takeSurfaceImpacts()) {
            if (!prop.entity.isFizzling() && isLoaded(impact.block)
                && PropImpacts.glass(level.func_180495_p(impact.block))
                && PropImpacts.breakGlass(level, impact.center, prop.entity)) {
                Vector3d motion = prop.body.velocity();
                double stopped = impact.velocity.func_178788_d(motion).func_72430_b(impact.normal);
                if (stopped < 0) {
                    prop.body.velocity(motion.func_178787_e(impact.normal.func_186678_a(stopped)));
                }
                broken = true;
            }
        }
        return broken;
    }

    private void publish(Prop prop) {
        prop.publishedPosition = prop.entity.func_213303_ch();
        if (!prop.entity.isFizzling()) {
            prop.body.takePlayerImpacts().forEach((player, speed) -> PropImpacts.hurt(prop.entity, player, speed));
        } else {
            prop.body.takePlayerImpacts();
        }
        if (prop.body.takeGelRebound()) {
            RepulsionGelBlock.playBounceSound(prop.entity);
        }
        Vector3d previousVelocity = prop.publishedVelocity;
        prop.publishedVelocity = prop.body.velocity().func_186678_a(1 / TPS);
        if (prop.holder == null) {
            prop.entity.func_213317_d(prop.publishedVelocity);
        }
        int capacity = prop.body.contactCapacity();
        boolean grounded = capacity > 0 && prop.body.grounded(new b3ContactData(capacity));
        prop.entity.func_230245_c_(grounded);
        Quaternion rotation = prop.body.rotation();
        if (prop.entity instanceof TurretEntity) {
            TurretEntity turret = (TurretEntity) prop.entity;
            tickTurretBurst(prop, turret, rotation);
            if (prop.holder == null && turret.getState().isStanding() && grounded && !prop.wasGrounded
                && previousVelocity != null && previousVelocity.field_72448_b < -0.40) {
                requestTurretTip(turret);
            }
        }
        prop.wasGrounded = grounded;
        Vector3d feet = bodyFeet(prop);
        Vector3d carryUp = UP;
        if (prop.holder != null) {
            for (PortalEntity entry : prop.carryRoute) {
                carryUp = entry.teleportVector(new Vec3(carryUp)).to3d();
            }
            if (prop.worldCarryBody != null) {
                carryUp = prop.worldCarryBody.vector(carryUp);
            }
        }
        prop.access.sableprops$publish(new PropPose(feet, rotation, prop.holder == null ? Vector3d.field_186680_a
            : feet.func_178788_d(prop.publishedPosition), prop.epoch, prop.recoveringCarry,
            prop.holder == null || prop.rebaseCarryYaw != 0 ? Float.NaN : prop.carryYaw, carryUp));
        prop.bodyBounds = bounds(prop, prop.body.center(), rotation);
    }

    private void tickTurretBurst(Prop prop, TurretEntity turret, Quaternion rotation) {
        if (turret.getState() == TurretState.DEAD) {
            prop.turretShutdownAt = 0;
            return;
        }
        long tick = level.func_82737_E();
        boolean canFire = prop.holder == null && !turret.isFizzling();
        if (prop.turretShutdownAt == 0) {
            if (turret.getState() == TurretState.FALLING) {
                turret.setState(TurretState.DEAD);
                return;
            }
            if (!canFire || !Rotations.tipped(rotation)) {
                return;
            }
            prop.turretShutdownAt = tick + TurretBurst.DURATION;
            turret.targetEntity = null;
            turret.previousTargetEntity = null;
            turret.setState(TurretState.FALLING);
            if (turret.getState() != TurretState.FALLING) {
                prop.turretShutdownAt = 0;
                return;
            }
        }
        if (tick >= prop.turretShutdownAt) {
            turret.setState(TurretState.DEAD);
            prop.turretShutdownAt = 0;
        } else {
            int elapsed = TurretBurst.DURATION - (int) (prop.turretShutdownAt - tick);
            if (canFire && elapsed % 2 == 0) {
                Vector3d muzzle = prop.body.center().func_178787_e(PropGeometry.rotate(rotation,
                    new Vector3d(0, 0.15, -prop.width * 0.5 - 0.04)));
                Vector3d direction = TurretBurst.direction(rotation, turret.func_70681_au());
                if (!hasPortalModMod || !BombTurretBurst.fire(level, turret, muzzle, direction, elapsed)) {
                    TurretBurst.fire(level, turret, muzzle, direction, elapsed);
                }
            }
        }
    }

    private void checkFizzlers(Prop prop, AxisAlignedBB movement) {
        TestElementEntity entity = prop.entity;
        long now = level.func_82737_E();
        if (prop.fieldContactTick != now) {
            prop.fieldContactTick = now;
            prop.fieldContacts.clear();
        }
        BlockPos.func_239581_a_(movement).forEach(pos -> {
            if (!isLoaded(pos) || prop.fieldContacts.contains(pos)) return;
            BlockState state = level.func_180495_p(pos);
            if (!GlacierFields.isField(state)) return;
            boolean touches = GlacierFields.fieldShape(state).func_197756_d().stream()
                .anyMatch(box -> box.func_186670_a(pos).func_72326_a(movement));
            if (!touches) return;
            prop.fieldContacts.add(pos.func_185334_h());
            AxisAlignedBB previous = entity.func_174813_aQ();
            try {
                entity.func_174826_a(movement);
                state.func_177230_c().func_196262_a(state, level, pos, entity);
                GlacierFields.customFizzlerScan(entity);
            } finally { entity.func_174826_a(previous); }
        });
        if (entity.shouldCheckForFizzlers()) {
            boolean hit = BlockPos.func_239581_a_(movement).anyMatch(pos ->
                isLoaded(pos) && entity.isInsideFizzler(pos, level.func_180495_p(pos), movement));
            if (hit) {
                entity.onTouchingFizzler();
                if (!entity.func_70089_S()) {
                    suspend(prop);
                }
            }
        }
    }

    private void washIfWet(Prop prop) {
        if (prop.access.sableprops$coating().gel == GelType.NONE) {
            return;
        }
        Vector3d pivot = prop.body.center();
        Quaternion rotation = prop.body.rotation();
        boolean wet = BlockPos.func_239581_a_(bounds(prop, pivot, rotation).func_186662_g(0.001)).anyMatch(pos -> {
            if (!isLoaded(pos)) {
                return false;
            }
            FluidState fluid = level.func_204610_c(pos);
            if (!fluid.func_206884_a(FluidTags.field_206959_a)) {
                return false;
            }
            AxisAlignedBB water = new AxisAlignedBB(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p(),
                pos.func_177958_n() + 1, pos.func_177956_o() + fluid.func_215679_a(level, pos), pos.func_177952_p() + 1);
            return PropGeometry.overlaps(prop.localBox, pivot, rotation, water.func_186662_g(0.001));
        });
        if (wet) {
            prop.access.sableprops$washGel();
            space.material(prop.body, GelType.NONE);
        }
    }

    private void notifyButtons(Prop prop) {
        if (prop.bodyBounds != null) {
            BlockPos.func_239581_a_(prop.bodyBounds.func_186662_g(0.08)).forEach(pos -> {
                if (isLoaded(pos)) {
                    BlockState state = level.func_180495_p(pos);
                    if (state.func_177230_c() instanceof SuperButtonBlock) {
                        SuperButtonBlock button = (SuperButtonBlock) state.func_177230_c();
                        if (overlaps(prop, button.getTrigger(state, pos))) {
                            button.func_196262_a(state, level, pos, prop.entity);
                        }
                    }
                }
            });
        }
    }

    private boolean isLoaded(BlockPos position) {
        return level.func_217354_b(position.func_177958_n() >> 4, position.func_177952_p() >> 4);
    }

    private static boolean overlaps(Prop prop, AxisAlignedBB trigger) {
        return PropGeometry.overlaps(prop.localBox, prop.body.center(), prop.body.rotation(), trigger);
    }

    private void suspend(Prop prop) {
        if (prop.body != null) {
            space.remove(prop.body);
            prop.body = null;
            prop.bodyBounds = null;
            prop.exit = null;
            resetCarry(prop);
            prop.publishedPosition = null;
            prop.publishedVelocity = null;
            prop.access.sableprops$publish(null);
        }
    }

    private void closeSpace() {
        if (space != null) {
            props.values().forEach(this::suspend);
            terrain.clear();
            movingPanels.clear();
            proxies.clear();
            bridgeBodies.clear();
            zoneBodies.clear();
            platformBodies.clear();
            space.close();
            space = null;
        }
    }

    private static Vector3d safeVelocity(Vector3d perTick) {
        double length = perTick.func_72433_c();
        if (!Double.isFinite(length)) {
            return Vector3d.field_186680_a;
        }
        double scale = length > NativeSpace.MAX_SPEED / TPS ? NativeSpace.MAX_SPEED / length : TPS;
        return perTick.func_186678_a(scale);
    }

    private static Vector3d center(Prop prop) {
        return prop.entity.func_213303_ch().func_72441_c(0, prop.halfHeight, 0);
    }

    private static Vector3d bodyFeet(Prop prop) {
        return prop.body.center().func_72441_c(0, -prop.halfHeight, 0);
    }

    private static AxisAlignedBB bounds(Prop prop, Vector3d center, Quaternion rotation) {
        return PropGeometry.worldBounds(prop.localBox, center, rotation);
    }

    private static void move(Entity entity, Vector3d position) {
        entity.func_70107_b(position.field_72450_a, position.field_72448_b, position.field_72449_c);
    }

    private static final class Prop {
        private Direction adhesionGravity;
        private final Set<BlockPos> fieldContacts = new HashSet<>();
        private long fieldContactTick = Long.MIN_VALUE;
        private final TestElementEntity entity;
        private final PropAccess access;
        private NativeSpace.Body body;
        private AxisAlignedBB bodyBounds;
        private AxisAlignedBB localBox;
        private List<PortalEntity> portals;
        private PortalEntity exit;
        private PortalEntity holderPortal;
        private Vector3d holderPortalOrigin;
        private long holderPortalDeadline;
        private final List<PortalEntity> carryRoute = new ArrayList<>();
        private final List<PortalEntity> carryAimRoute = new ArrayList<>();
        private final List<PortalEntity> carryPath = new ArrayList<>();
        private CarryAim pendingAim;
        private int rebaseCarryYaw;
        private Entity holder;
        private Vector3d carryTarget;
        private Vector3d carryStepFrom;
        private Vector3d carryStepTarget;
        private WorldPropPortals.Route worldCarryBody;
        private WorldPropPortals.Route worldCarryAim;
        private WorldPropPortals.Route worldExit;
        private Vector3d carryEye;
        private final CarryMotion.Recovery carryRecovery = new CarryMotion.Recovery();
        private boolean recoveringCarry;
        private Vector3d carryRecoveryTarget;
        private double carryRangeAllowance;
        private Quaternion carryRotation;
        private float carryYaw;
        private int epoch;
        private Vector3d publishedPosition;
        private Vector3d publishedVelocity;
        private double width;
        private double height;
        private double halfHeight;
        private boolean wasGrounded;
        private boolean tipRequested;
        private long nextTipTick;
        private long turretShutdownAt;

        private Prop(TestElementEntity entity) {
            this.entity = entity;
            this.access = (PropAccess) entity;
        }
    }

    private static final class CarryAim {
        final Entity holder;
        final Vector3d feet;
        final List<PortalEntity> route;

        CarryAim(Entity holder, Vector3d feet, List<PortalEntity> route) {
            this.holder = holder;
            this.feet = feet;
            this.route = route;
        }
    }

    private static final class Proxy {
        private final double width;
        private final double height;
        private final NativeSpace.Body body;
        private Vector3d center;
        private Vector3d motion;

        private Proxy(double width, double height, NativeSpace.Body body) {
            this.width = width;
            this.height = height;
            this.body = body;
        }
    }
}
