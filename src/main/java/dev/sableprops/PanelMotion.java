package dev.sableprops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Spliterators;
import java.util.function.BiPredicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.PanelAnimationMode;
import net.mcreator.portalmodmod.block.PanelDeployDirection;
import net.mcreator.portalmodmod.block.PanelExtendPusher;
import net.minecraft.block.BlockState;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.world.World;
import net.portalmod.common.sorted.gel.IGelAffected;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.common.sorted.gel.CRepulsionGelBouncePacket;
import net.portalmod.common.sorted.faithplate.Flingable;
import net.portalmod.common.sorted.gel.RepulsionGelBlock;
import net.portalmod.core.init.PacketInit;
import net.mcreator.portalmodmod.block.PanelPortalOpening;

public final class PanelMotion {
    public static Boolean housingGelFace(Direction face, World world, BlockPos backing) {
        BlockState state = world.func_180495_p(backing);
        if (state.func_177230_c() instanceof AnimatedPanelBlock)
            return state.func_177229_b(AnimatedPanelBlock.FACING) != face;
        return null;
    }
    private static final double RAMP_CONTACT_REACH = .12;
    private static final Map<World, Map<BlockPos, Sweep>> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Sweep> PUSHING = new ThreadLocal<>();

    private PanelMotion() {}

    public static boolean active(World world, BlockPos pos) {
        Map<BlockPos, Sweep> sweeps = WORLDS.get(world);
        Sweep sweep = sweeps == null ? null : sweeps.get(pos);
        return sweep != null && sweep.plate;
    }

    public static boolean isLinkedGelCell(World world, BlockPos gelPos, BlockPos backing) {
        for (BlockPos pos : sweeps(world).keySet()) {
            if (world.func_175625_s(pos) instanceof AnimatedPanelTileEntity) {
                AnimatedPanelTileEntity panel = (AnimatedPanelTileEntity) world.func_175625_s(pos);
                net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link link = panel.getLinkedBlocks().linkAt(pos, gelPos);
                if (link != null && link.getState().func_177230_c() instanceof AbstractGelBlock
                    && (net.mcreator.portalmodmod.block.PanelLinkedBlocks.isMovingBlocks()
                        || panel.getLinkedBlocks().linkAt(pos, backing) != null)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void remove(World world, BlockPos pos) {
        Map<BlockPos, Sweep> sweeps = WORLDS.get(world);
        if (sweeps != null) {
            sweeps.remove(pos);
        }
    }

    static void unload(World world) {
        WORLDS.remove(world);
    }

    static Map<BlockPos, Sweep> sweeps(World world) {
        return WORLDS.getOrDefault(world, Collections.emptyMap());
    }

    static void trackLeaning(World world, BlockPos pos, PanelFrame frame, PanelGel gel) {
        List<Sweep> coatings = new ArrayList<>();
        addCoatings(coatings, frame, frame, gel);
        Sweep sweep = new Sweep(frame, frame, true, coatings, frame.localBox);
        sweep.leaning = true;
        WORLDS.computeIfAbsent(world, ignored -> new HashMap<>()).put(pos.func_185334_h(), sweep);
    }

    static void trackSculpture(World world, BlockPos pos, Sculpture.Tile tile, PanelFrame before, float yawDelta) {
        PanelFrame body = tile.frame();
        List<Sweep> coatings = new ArrayList<>();
        tile.forEachGel((square, gel) -> {
            AxisAlignedBB box = square.bounds(body.localBox, PanelGel.THICKNESS);
            PanelFrame frame = body.patch(box);
            PanelFrame previous = before != null && square.exists(before.localBox)
                ? before.patch(square.bounds(before.localBox, PanelGel.THICKNESS)) : frame;
            Sweep part = new Sweep(previous, frame, true, Collections.emptyList(), java.util.Arrays.asList(square.key(), box));
            part.material = GelType.surface(gel);
            part.outward = Vector3d.func_237491_b_(square.side.func_176730_m());
            part.gelBlock = gel;
            part.sculpture = true;
            coatings.add(part);
        });
        Sweep sweep = new Sweep(before == null ? body : before, body, true, coatings, Sculpture.class);
        sweep.sculpture = true;
        WORLDS.computeIfAbsent(world, ignored -> new HashMap<>()).put(pos.func_185334_h(), sweep);
        if (before != null) {
            sweep.carry(world, yawDelta);
        }
    }

    static void trackPiston(World world, BlockPos pos, List<PanelFrame> previous, List<PanelFrame> frames) {
        if (frames.isEmpty()) { remove(world, pos); return; }
        List<Sweep> parts = new ArrayList<>();
        for (int i = 0; i < frames.size(); i++) {
            PanelFrame after = frames.get(i);
            PanelFrame before = previous != null && previous.size() == frames.size() ? previous.get(i) : after;
            Sweep part = new Sweep(before, after, true, Collections.emptyList(), java.util.Arrays.asList(HydraulicPiston.class, i));
            part.sculpture = true;
            parts.add(part);
        }
        Sweep first = parts.remove(0);
        Sweep group = new Sweep(first.before, first.after, true, parts, HydraulicPiston.class);
        group.sculpture = true;
        WORLDS.computeIfAbsent(world, ignored -> new HashMap<>()).put(pos.func_185334_h(), group);
        if (previous != null) group.carry(world, 0);
    }

    private static void addCoatings(List<Sweep> parts, PanelFrame before, PanelFrame after, PanelGel gel) {
        gel.forEach((slot, block) -> {
            AxisAlignedBB coating = PanelGel.patch(after.localBox, slot);
            if (coating != null) {
                Sweep part = new Sweep(before.patch(coating), after.patch(coating), true, Collections.emptyList(), slot);
                part.material = GelType.surface(block);
                part.outward = new Vector3d(0, PanelGel.front(slot) ? 1 : -1, 0);
                part.gelBlock = block;
                parts.add(part);
            }
        });
    }

    public static PanelFrameView plate(World world, BlockPos pos, float partial) {
        Sweep sweep = sweeps(world).get(pos);
        if (sweep == null || sweep.after.localBox.func_216364_b() == 0) {
            return null;
        }
        PanelFrame frame = sweep.before.interpolate(sweep.after, partial);
        return new PanelFrameView(frame.center, frame.rotation, frame.localBox);
    }

    public static final class PanelFrameView {
        public final Vector3d center;
        public final Quaternion rotation;
        public final AxisAlignedBB box;

        PanelFrameView(Vector3d center, Quaternion rotation, AxisAlignedBB box) {
            this.center = center;
            this.rotation = rotation;
            this.box = box;
        }
    }

    public static Iterator<VoxelShape> collisions(World world, AxisAlignedBB bounds, BiPredicate<BlockState, BlockPos> filter) {
        return collisions(world, bounds, filter, null);
    }

    public static Iterator<VoxelShape> collisions(World world, AxisAlignedBB bounds, BiPredicate<BlockState, BlockPos> filter, Entity entity) {
        return collisions(world, bounds, filter, entity, SculptureCollision.active());
    }

    private static Iterator<VoxelShape> collisions(World world, AxisAlignedBB bounds, BiPredicate<BlockState, BlockPos> filter,
        Entity entity, boolean exactSculptures) {
        Map<BlockPos, Sweep> sweeps = sweeps(world);
        if (sweeps.isEmpty()) {
            return Collections.emptyIterator();
        }
        List<VoxelShape> shapes = new ArrayList<>();
        sweeps.forEach((pos, sweep) -> {
            if (exactSculptures && sweep.sculpture || sweep == PUSHING.get() || !sweep.bounds.func_72326_a(bounds)
                || !sweep.plate && sweep.attachments.isEmpty()) {
                return;
            }
            BlockState state = world.func_180495_p(pos);
            // Sculpture blocks report canCollide=false (they are noCollission);
            // vanilla's spliterator predicate would drop their sweeps outright.
            boolean pass = sweep.sculpture || filter.test(state, pos) || state.func_177230_c() instanceof Sculpture;
            if (sweep != PUSHING.get() && (sweep.plate || !sweep.attachments.isEmpty())
                && sweep.bounds.func_72326_a(bounds) && pass) {
                boolean portalOpen = !sweep.sculpture && PanelGelPortals.open(world, sweep.after, entity, bounds);
                for (Sweep part : sweep.parts()) {
                    if (sweep.leaning && part == sweep || portalOpen && (part == sweep || part.key instanceof Integer)) {
                        continue;
                    }
                    if (entity != null && (part.isLinked() || part.sculpture) && LinkedPanelPortals.opens(world, pos, part.after, entity, bounds)) {
                        continue;
                    }
                    if (entity != null && part.key instanceof Integer
                        && part.after.faceGap(entity.func_174813_aQ(), PropGeometry.rotate(part.after.rotation, part.outward)) < -.045) {
                        continue;
                    }
                    if (part.bounds.func_72326_a(bounds) && part.after.overlaps(bounds)) {
                        for (AxisAlignedBB box : part.collisionBoxes(bounds)) {
                            if (box.func_72326_a(bounds)) {
                                shapes.add(VoxelShapes.func_197881_a(box));
                            }
                        }
                    }
                }
            }
        });
        return shapes.iterator();
    }

    public static boolean onPropulsion(LivingEntity entity) {
        if (PhysicsProps.active(entity)) {
            return false;
        }
        Vector3d normal = gelContact(entity, GelType.PROPULSION, null);
        return normal != null && normal.field_72448_b > .55 || propulsionSlope(entity) != null;
    }

    public static GelSettings propulsionSettings(LivingEntity entity, boolean panels) {
        World world = entity.field_70170_p;
        if (!GelHelper.present(world) || PhysicsProps.active(entity)) {
            return GelSettings.DEFAULT;
        }
        BlockPos pos = entity.func_233580_cy_();
        BlockState state = world.func_180495_p(pos);
        if (state.func_177230_c() instanceof net.portalmod.common.sorted.gel.PropulsionGelBlock
            && net.portalmod.common.sorted.gel.PropulsionGelBlock.actuallyOnSpeedGel(pos, state, entity)) {
            return GelHelper.at(world, Vector3d.func_237489_a_(pos));
        }
        if (panels) {
            GelContact contact = gelSurface(entity, GelType.PROPULSION, null);
            if (contact == null || contact.normal.field_72448_b <= .35) {
                contact = propulsionSlopeContact(entity);
            }
            if (contact != null) {
                return contact.settings(world);
            }
        }
        return GelSettings.DEFAULT;
    }

    public static BlockState gelStep(Entity entity) {
        if (PUSHING.get() != null || PhysicsProps.active(entity) || !entity.func_233570_aj_()) {
            return null;
        }
        AxisAlignedBB feet = entity.func_174813_aQ();
        for (Sweep group : sweeps(entity.field_70170_p).values()) {
            if (!group.bounds.func_72326_a(feet.func_186662_g(.15)) || PanelGelPortals.open(entity.field_70170_p, group.after, entity, feet)) {
                continue;
            }
            for (Sweep part : group.attachments) {
                if (part.gelBlock != null && part.outward != null) {
                    Vector3d normal = PropGeometry.rotate(part.after.rotation, part.outward);
                    if (normal.field_72448_b > .55 && part.after.surfaceNormal(feet, normal) != null) {
                        return part.gelBlock.func_176223_P();
                    }
                }
            }
        }
        return null;
    }

    public static boolean onRepulsionLanding(Entity entity) {
        Vector3d normal = PUSHING.get() == null && !PhysicsProps.active(entity) && !entity.func_225608_bj_()
            ? gelContact(entity, GelType.REPULSION, new Vector3d(0, -1, 0)) : null;
        return normal != null && normal.field_72448_b > .55;
    }

    public static void applyGelContact(Entity entity, Vector3d incoming, Vector3d start, float fall, boolean wasGrounded) {
        if (PUSHING.get() != null || PhysicsProps.active(entity) || !(entity instanceof IGelAffected)
            || entity.func_225608_bj_() || entity.func_175149_v()) {
            return;
        }
        Vector3d travelled = entity.func_213303_ch().func_178788_d(start);
        Vector3d blocked = incoming.func_178788_d(travelled);
        GelContact surface = gelSurface(entity, GelType.REPULSION, incoming);
        Vector3d normal = surface == null ? null : surface.normal;
        IGelAffected affected = (IGelAffected) entity;
        Vector3d motion = entity.func_213322_ci();
        boolean grounded = entity.func_233570_aj_();
        if (wasGrounded && incoming.field_72448_b > .2 && motion.field_72448_b > .2
            && !affected.getBounced() && Sculpture.present(entity.field_70170_p)) {
            AxisAlignedBB before = entity.func_174813_aQ().func_191194_a(travelled.func_216371_e());
            GelContact takeoff = gelSurface(entity, before, GelType.REPULSION, null, true);
            if (takeoff != null && takeoff.normal.field_72448_b > .55) {
                bounceUp(entity, affected, takeoff, 0, motion, true);
                return;
            }
        }
        if (!affected.getBounced() && incoming.field_72448_b < .08 && (grounded || incoming.field_72448_b >= -.12)
            && fastEnoughToBounce(incoming, affected.getPropulsionTicks())
            && fastEnoughToBounce(travelled, affected.getPropulsionTicks())) {
            GelContact up = normal != null && normal.field_72448_b > .55 ? surface : repulsionFloor(entity);
            if (up != null) {
                bounceUp(entity, affected, up, 0, travelled, true);
                return;
            }
        }
        if (normal == null) {
            return;
        }
        double approach = -incoming.func_72430_b(normal);
        boolean upward = normal.field_72448_b > .55;
        double height = Math.max(fall, affected.getLastNeutralHeight() - entity.func_226278_cu_());
        boolean impact = upward && surface.sculpture
            && sculptureLanding(incoming.field_72448_b, blocked.field_72448_b, height, wasGrounded);
        if (!impact && (approach < .001 || blocked.func_72430_b(normal) >= -.0001)) {
            return;
        }
        if (upward) {
            if (affected.getBounced() || !impact && (!grounded || fall <= .1)) {
                return;
            }
            bounceUp(entity, affected, surface, height, motion, false);
            return;
        } else {
            if (approach <= .1 || affected.getHorizontalBounced()) {
                return;
            }
            Vector3d cross = normal.func_72431_c(new Vector3d(0, 1, 0)).func_72432_b();
            double along = incoming.func_72430_b(cross);
            double boost = Math.abs(along) < 2 ? 1.4 : 1;
            Vector3d kick = normal.func_186678_a(Math.max(.7, approach) * surface.settings(entity.field_70170_p).reboundMultiplier());
            Vector3d up = cross.func_72431_c(normal).func_72432_b();
            double lift = up.func_189985_c() > 0 ? Math.max(.25, motion.func_72430_b(up)) : 0;
            entity.func_213317_d(kick.func_178787_e(cross.func_186678_a(along * boost)).func_178787_e(up.func_186678_a(lift)));
            affected.setHorizontalBounced(true);
        }
        RepulsionGelBlock.playBounceSound(entity);
    }

    static boolean fastEnoughToBounce(Vector3d motion) {
        return fastEnoughToBounce(motion, 0);
    }

    static boolean sculptureLanding(double vertical, double blocked, double height, boolean wasGrounded) {
        return !wasGrounded && vertical < -.001 && blocked < -.0001 && (height > .1 || vertical < -.1);
    }

    static boolean fastEnoughToBounce(Vector3d motion, int propulsionTicks) {
        double speed = propulsionTicks >= 8 ? .20 : .46;
        return motion.field_72450_a * motion.field_72450_a + motion.field_72449_c * motion.field_72449_c >= speed * speed;
    }

    private static GelContact repulsionFloor(Entity entity) {
        AxisAlignedBB body = entity.func_174813_aQ();
        double y = body.field_72338_b;
        AxisAlignedBB feet = new AxisAlignedBB(body.field_72340_a, y - .10, body.field_72339_c,
            body.field_72336_d, y + .015, body.field_72334_f);
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.func_239581_a_(feet)::iterator) {
            BlockState state = entity.field_70170_p.func_180495_p(pos);
            if (state.func_177230_c() instanceof RepulsionGelBlock && state.func_177229_b(AbstractGelBlock.DOWN)
                && AbstractGelBlock.SHAPES.get(Direction.DOWN).getShape().func_197752_a().func_186670_a(pos).func_72326_a(feet)) {
                return new GelContact(new Vector3d(0, 1, 0), Vector3d.func_237489_a_(pos));
            }
        }
        return null;
    }

    public static void gelJump(LivingEntity entity, boolean panels) {
        if (!(entity instanceof IGelAffected) || PhysicsProps.active(entity) || entity.func_225608_bj_()
            || entity.func_175149_v()) {
            return;
        }
        GelContact contact = panels ? gelSurface(entity, GelType.REPULSION, null) : null;
        if (contact == null && GelHelper.present(entity.field_70170_p)) {
            GelContact floor = repulsionFloor(entity);
            if (floor != null && floor.settings(entity.field_70170_p).firstJump != 100) {
                contact = floor;
            }
        }
        if (contact != null && contact.normal.field_72448_b > .55) {
            bounceUp(entity, (IGelAffected) entity, contact, 0, entity.func_213322_ci(), true);
        }
    }

    private static void bounceUp(Entity entity, IGelAffected affected, GelContact surface, double height, Vector3d motion,
        boolean first) {
        Vector3d normal = surface.normal;
        GelSettings settings = surface.settings(entity.field_70170_p);
        double speed = verticalGelSpeed(height, RepulsionGelBlock.minBounceHeight,
            entity instanceof Flingable && ((Flingable) entity).isFlinging())
            * (first ? settings.jumpMultiplier() : settings.reboundMultiplier());
        Vector3d tangent = motion.func_216372_d(1, 0, 1);
        tangent = tangent.func_178788_d(normal.func_186678_a(tangent.func_72430_b(normal)));
        Vector3d launch = tangent.func_178787_e(normal.func_186678_a(speed));
        entity.func_213293_j(launch.field_72450_a, launch.field_72448_b, launch.field_72449_c);
        entity.func_230245_c_(false);
        affected.setBounced(true);
        // Match PortalMod 1.3.2: a C2S report describes the sender, never a remote replica.
        if (entity.field_70170_p.field_72995_K && entity instanceof PlayerEntity
            && ((PlayerEntity) entity).func_175144_cb()) {
            PacketInit.INSTANCE.sendToServer(new CRepulsionGelBouncePacket(true));
        }
        affected.setLastNeurtalHeight(0);
        entity.field_70143_R = 0;
        RepulsionGelBlock.playBounceSound(entity);
    }

    public static Vector3d propulsionSlope(Entity entity) {
        GelContact contact = propulsionSlopeContact(entity);
        return contact == null ? null : contact.normal;
    }

    public static Vector3d panelSlope(Entity entity) {
        GelContact contact = slopeContact(entity, false);
        return contact == null ? null : contact.normal;
    }

    static boolean walkableSlope(Vector3d normal) {
        return normal != null && normal.field_72448_b > SculptureCollision.MIN_WALK_UP && normal.field_72448_b < .998;
    }

    private static GelContact propulsionSlopeContact(Entity entity) {
        return slopeContact(entity, true);
    }

    private static GelContact slopeContact(Entity entity, boolean propulsion) {
        AxisAlignedBB body = entity.func_174813_aQ();
        double feet = body.field_72338_b;
        AxisAlignedBB reach = rampProbe(body, feet - RAMP_CONTACT_REACH, feet + RAMP_CONTACT_REACH);
        World world = entity.field_70170_p;
        for (Map.Entry<BlockPos, Sweep> entry : sweeps(world).entrySet()) {
            Sweep group = entry.getValue();
            if (!group.bounds.func_72326_a(reach)) {
                continue;
            }
            boolean plateOpen = !group.sculpture && PanelGelPortals.open(world, group.after, entity, body);
            for (Sweep part : group.parts()) {
                if (propulsion != (part.material == GelType.PROPULSION) || !part.bounds.func_72326_a(reach)) {
                    continue;
                }
                Vector3d normal = part.rampNormal(body, null);
                if (walkableSlope(normal) && rampSolid(entity, entry.getKey(), body, group, part, plateOpen)
                    && (part.sculpture ? Double.isFinite(SculptureCollision.pathSupportHeight(part.rampSupportFrame(), body,
                        Vector3d.field_186680_a, feet - RAMP_CONTACT_REACH, feet + RAMP_CONTACT_REACH))
                        : PanelFrame.hasSupportAt(part.collisionBoxes(reach), body, RAMP_CONTACT_REACH))) {
                    return new GelContact(normal, part.after.center, part.isLinked());
                }
            }
        }
        return null;
    }

    public static Vector3d climbSlope(Entity entity, Vector3d movement, Vector3d normal) {
        AxisAlignedBB feetBox = entity.func_174813_aQ();
        for (Map.Entry<BlockPos, Sweep> entry : sweeps(entity.field_70170_p).entrySet()) {
            Sweep sweep = entry.getValue();
            if (sweep.sculpture && sweep.bounds.func_72326_a(feetBox.func_186662_g(RAMP_CONTACT_REACH))
                && !LinkedPanelPortals.opens(entity.field_70170_p, entry.getKey(), sweep.after, entity, feetBox)
                && Double.isFinite(SculptureCollision.pathSupportHeight(sweep.after, feetBox, Vector3d.field_186680_a,
                    feetBox.field_72338_b - RAMP_CONTACT_REACH, feetBox.field_72338_b + RAMP_CONTACT_REACH))) {
                // The exact sweep climbs as one vector; no intermediate X/Z stair lift is needed.
                return movement;
            }
        }
        Vector3d horizontal = movement.func_216372_d(1, 0, 1);
        double rise = -Math.min(horizontal.func_72430_b(normal),
            PanelFrame.firstHorizontalLeg(horizontal).func_72430_b(normal)) / normal.field_72448_b;
        if (rise <= .001 || movement.field_72448_b > .12) {
            return movement;
        }
        AxisAlignedBB body = entity.func_174813_aQ();
        double feet = body.field_72338_b;
        double top = rampPathHeight(entity, body, horizontal, normal, feet - RAMP_CONTACT_REACH,
            feet + rise + rampStepTolerance(normal));
        return top - feet > .0001 ? horizontal.func_72441_c(0, top - feet + .0002, 0) : movement;
    }

    public static void followDownhillSlope(Entity entity, Vector3d normal, Vector3d start, Vector3d requested) {
        if (SculptureCollision.contact(entity) != null) {
            return;
        }
        if (requested.field_72448_b > .12
            || entity.func_213322_ci().field_72448_b > .12 || entity.field_70123_F) {
            return;
        }
        Vector3d travelled = entity.func_213303_ch().func_178788_d(start);
        double downhill = travelled.func_216372_d(1, 0, 1).func_72430_b(normal) / normal.field_72448_b;
        double fall = downhill + travelled.field_72448_b;
        if (downhill <= .001 || fall <= .001) {
            return;
        }
        AxisAlignedBB body = entity.func_174813_aQ();
        double feet = body.field_72338_b;
        double top = rampPathHeight(entity, body, Vector3d.field_186680_a, normal,
            feet - fall - rampStepTolerance(normal), feet);
        if (Double.isFinite(top) && (top < feet - .0002 || !entity.func_233570_aj_())) {
            entity.func_213315_a(MoverType.SHULKER, new Vector3d(0, top - feet - .0002, 0));
        }
    }

    static double rampStepTolerance(Vector3d normal) {
        // The vertical equivalent of the contact margin grows with the incline.
        return Math.max(.24, RAMP_CONTACT_REACH / normal.field_72448_b + .06);
    }

    private static AxisAlignedBB rampProbe(AxisAlignedBB body, double minY, double maxY) {
        return new AxisAlignedBB(body.field_72340_a, minY, body.field_72339_c,
            body.field_72336_d, maxY, body.field_72334_f);
    }

    private static double rampPathHeight(Entity entity, AxisAlignedBB body, Vector3d horizontal, Vector3d normal,
        double minHeight, double maxHeight) {
        AxisAlignedBB swept = rampProbe(body, minHeight - .001, maxHeight + .001).func_216361_a(horizontal);
        AxisAlignedBB travel = body.func_216361_a(horizontal);
        World world = entity.field_70170_p;
        double top = Double.NEGATIVE_INFINITY;
        for (Map.Entry<BlockPos, Sweep> entry : sweeps(world).entrySet()) {
            Sweep group = entry.getValue();
            if (!group.bounds.func_72326_a(swept)) {
                continue;
            }
            boolean plateOpen = !group.sculpture && PanelGelPortals.open(world, group.after, entity, travel);
            for (Sweep part : group.parts()) {
                if (part.bounds.func_72326_a(swept) && part.rampNormal(body, normal) != null
                    && rampSolid(entity, entry.getKey(), travel, group, part, plateOpen)) {
                    // A fast step can finish beyond the lip. Clear the surface crossed on the way there.
                    double height = part.sculpture
                        ? SculptureCollision.pathSupportHeight(part.after, body, horizontal, minHeight, maxHeight)
                        : PanelFrame.sweptSupportHeight(part.collisionBoxes(swept), body, horizontal, maxHeight);
                    if (height >= minHeight) {
                        top = Math.max(top, height);
                    }
                }
            }
        }
        return top;
    }

    private static boolean rampSolid(Entity entity, BlockPos pos, AxisAlignedBB reach, Sweep group, Sweep part, boolean plateOpen) {
        return (!group.leaning || part != group) && (!plateOpen || part != group && !(part.key instanceof Integer))
            && (!(part.isLinked() || part.sculpture) || !LinkedPanelPortals.opens(entity.field_70170_p, pos, part.after, entity, reach));
    }

    public static Vector3d slopeGroundVelocity(Vector3d motion, Vector3d input, Vector3d travelled, float damping) {
        Vector3d intended = input.func_216372_d(1, 0, 1);
        if (intended.func_189985_c() < .0025 || travelled.func_72438_d(intended) > 1e-6) {
            return motion;
        }
        return new Vector3d(travelled.field_72450_a * damping, motion.field_72448_b, travelled.field_72449_c * damping);
    }

    public static Vector3d rampVelocity(Vector3d velocity, Vector3d normal) {
        Vector3d horizontal = velocity.func_216372_d(1, 0, 1);
        double speed = horizontal.func_72433_c();
        if (speed < .09) {
            return velocity;
        }
        double rise = -horizontal.func_72430_b(normal) / normal.field_72448_b;
        if (rise <= 0) {
            return velocity;
        }
        // The collision path already climbs by rise while retaining X/Z speed.
        // Renormalizing to horizontal speed discards that upward momentum at the lip.
        Vector3d tangent = horizontal.func_72441_c(0, rise, 0);
        return new Vector3d(tangent.field_72450_a, Math.max(velocity.field_72448_b, tangent.field_72448_b), tangent.field_72449_c);
    }

    static double verticalGelSpeed(double height, double minBounceHeight, boolean flinging) {
        double limited = height >= 193 ? Math.pow(height - 193, 2.0 / 3) + 192 : height;
        double bounceHeight = Math.max(limited, minBounceHeight);
        return flinging ? Math.sqrt(.16 * bounceHeight)
            : .0178 * bounceHeight + .294 * Math.sqrt(bounceHeight) + .134 * Math.cbrt(bounceHeight);
    }

    private static Vector3d gelContact(Entity entity, GelType material, Vector3d incoming) {
        GelContact contact = gelSurface(entity, material, incoming);
        return contact == null ? null : contact.normal;
    }

    private static GelContact gelSurface(Entity entity, GelType material, Vector3d incoming) {
        return gelSurface(entity, entity.func_174813_aQ(), material, incoming, false);
    }

    private static GelContact gelSurface(Entity entity, AxisAlignedBB body, GelType material, Vector3d incoming, boolean sculpturesOnly) {
        GelContact best = null;
        double strength = 0;
        AxisAlignedBB reach = body.func_186662_g(.15);
        for (Sweep group : sweeps(entity.field_70170_p).values()) {
            if (sculpturesOnly && !group.sculpture || !group.bounds.func_72326_a(reach)
                || PanelGelPortals.open(entity.field_70170_p, group.after, entity, body)) {
                continue;
            }
            for (Sweep part : group.attachments) {
                if (part.material != material || part.outward == null || !part.bounds.func_72326_a(reach)) {
                    continue;
                }
                Vector3d normal = PropGeometry.rotate(part.after.rotation, part.outward);
                double approach = incoming == null ? normal.field_72448_b : Math.max(-incoming.func_72430_b(normal), normal.field_72448_b * .001);
                if (approach > strength && (part.after.surfaceNormal(body, normal) != null
                    || part.sculpture && normal.field_72448_b > .55 && part.after.touchesVoxelTop(body))) {
                    best = new GelContact(normal, part.after.center, part.isLinked(), part.sculpture);
                    strength = approach;
                }
            }
        }
        return best;
    }

    private static final class GelContact {
        final Vector3d normal;
        final Vector3d center;
        final boolean linked;
        final boolean sculpture;

        GelContact(Vector3d normal, Vector3d center) {
            this(normal, center, false);
        }

        GelContact(Vector3d normal, Vector3d center, boolean linked) {
            this(normal, center, linked, false);
        }

        GelContact(Vector3d normal, Vector3d center, boolean linked, boolean sculpture) {
            this.normal = normal;
            this.center = center;
            this.linked = linked;
            this.sculpture = sculpture;
        }

        GelSettings settings(World world) {
            return GelHelper.at(world, center);
        }
    }

    public static void settleRider(Entity entity, Vector3d previousPosition) {
        if (PUSHING.get() != null || PhysicsProps.active(entity) || entity.field_70145_X || entity.func_175149_v()
            || entity.func_184218_aH() || entity.func_213322_ci().field_72448_b > .12) {
            return;
        }
        AxisAlignedBB box = entity.func_174813_aQ();
        World world = entity.field_70170_p;
        for (Map.Entry<BlockPos, Sweep> entry : sweeps(world).entrySet()) {
            Sweep sweep = entry.getValue();
            if (sweep.sculpture || !sweep.bounds.func_72326_a(box) || sweep.after.localBox.func_216364_b() == 0) {
                continue;
            }
            if (sweep.sculpture ? LinkedPanelPortals.opens(world, entry.getKey(), sweep.after, entity, box)
                : PanelPortalOpening.isOpen(entry.getKey(), world.func_180495_p(entry.getKey()), ISelectionContext.func_216374_a(entity))
                    || PanelGelPortals.open(world, sweep.after, entity, box)) {
                continue;
            }
            double top = sweep.sculpture ? sweep.after.sculptureRiderTop(box) : sweep.after.supportHeight(box);
            if (sweep.sculpture && top > box.field_72338_b) {
                AxisAlignedBB previous = box.func_191194_a(previousPosition.func_178788_d(entity.func_213303_ch()));
                double previousTop = sweep.before.sculptureRiderTop(previous);
                if (!Double.isFinite(previousTop) || previous.field_72338_b < previousTop - .035) {
                    continue;
                }
            }
            for (Sweep attachment : sweep.attachments) {
                if (attachment.key instanceof Integer && attachment.after.supports(box)
                    && PropGeometry.rotate(attachment.after.rotation, attachment.outward).field_72448_b > .55) {
                    top = Math.max(top, attachment.after.supportHeight(box));
                }
            }
            double correction = top - box.field_72338_b;
            if (correction > .0002 && correction < .13) {
                PUSHING.set(sweep);
                try {
                    entity.func_213315_a(MoverType.SHULKER, new Vector3d(0, correction + .0002, 0));
                    if (entity.func_174813_aQ().field_72338_b >= top) {
                        entity.func_230245_c_(true);
                        entity.field_70143_R = 0;
                    }
                } finally {
                    PUSHING.remove();
                }
                return;
            }
        }
    }

    public static Stream<VoxelShape> collisionStream(World world, AxisAlignedBB bounds, Entity entity) {
        Iterator<VoxelShape> iterator = collisions(world, bounds, (state, pos) -> true, entity);
        return iterator.hasNext() ? StreamSupport.stream(Spliterators.spliteratorUnknownSize(iterator, 0), false) : null;
    }

    public static Stream<VoxelShape> movementCollisionStream(World world, AxisAlignedBB bounds, Entity entity) {
        Iterator<VoxelShape> iterator = collisions(world, bounds, (state, pos) -> true, entity, true);
        return iterator.hasNext() ? StreamSupport.stream(Spliterators.spliteratorUnknownSize(iterator, 0), false) : null;
    }

    static List<PanelFrame> sculptureFrames(World world, Entity entity, AxisAlignedBB travel, AxisAlignedBB reach) {
        List<PanelFrame> frames = new ArrayList<>();
        for (Map.Entry<BlockPos, Sweep> entry : sweeps(world).entrySet()) {
            Sweep sweep = entry.getValue();
            if (sweep.sculpture && sweep != PUSHING.get() && sweep.bounds.func_72326_a(reach)
                && !LinkedPanelPortals.opens(world, entry.getKey(), sweep.after, entity, travel)) {
                if (sweep.key == HydraulicPiston.class) {
                    for (Sweep part : sweep.parts()) frames.add(part.after);
                } else frames.add(sweep.after);
            }
        }
        return frames;
    }

    public static final class Clock {
        private PanelAnimationMode lastMode;
        private PanelDeployDirection lastDirection;
        private BlockState lastState;
        private boolean wasExtended;
        private double progress;
        private PanelFrame previous;
        private PanelIkPose ikPose;
        private final PanelAttachments attachments = new PanelAttachments();
        private Sweep cachedSweep;
        private long cachedLinks = -1;
        private long cachedGel = -1;

        public void tick(AnimatedPanelTileEntity panel) {
            World world = panel.func_145831_w();
            if (world == null) {
                return;
            }
            BlockPos pos = panel.func_174877_v();
            BlockState state = panel.func_195044_w();
            PanelAnimationMode mode = panel.getAnimationMode();
            boolean straight = mode.carriesEntities();
            if (!(state.func_177230_c() instanceof AnimatedPanelBlock)) {
                clear(world, pos);
                return;
            }
            if (panel.isIkOn() || panel.getIkBody().isMoving()) {
                if (ikPose == null) {
                    ikPose = new PanelIkPose();
                    previous = PanelIkPose.folded(pos, state);
                }
                PanelFrame current = ikPose.sample(panel, pos, state);
                update(panel, previous, current, panel.getIkBody().isMoving(), previous != current);
                previous = current;
                lastMode = null;
                return;
            }
            if (ikPose != null) {
                ikPose = null;
                previous = null;
            }
            PanelClip clip = straight ? null : PanelClip.of(mode);
            if (!straight && clip == null) {
                PanelFrame resting = PanelFrame.linkPose(pos, panel.getLinkedBlocks().getDrawFrame());
                if (resting != null) {
                    update(panel, resting, resting, false, false);
                } else {
                    clear(world, pos);
                }
                return;
            }

            boolean extended = state.func_177229_b(AnimatedPanelBlock.EXTENDED);
            PanelDeployDirection direction = panel.getDeployDirection();
            boolean reset = previous == null || lastMode != mode || lastDirection != direction
                || lastState.func_177229_b(AnimatedPanelBlock.FACING) != state.func_177229_b(AnimatedPanelBlock.FACING)
                || !lastState.func_177229_b(AnimatedPanelBlock.ROTATION).equals(state.func_177229_b(AnimatedPanelBlock.ROTATION));
            double before = reset ? initial(mode, extended) : progress;
            double amount = straight ? 0 : panel.getAnimationSpeedFactor(extended) / (20 * clip.length());
            progress = straight ? panel.getDeployProgress() : advance(mode, extended, before, amount, reset);
            PanelFrame current = !reset && before == progress ? previous : straight
                ? PanelClip.straight(pos, state, mode, direction, PanelExtendPusher.travel(mode, progress), !panel.getLinkedBlocks().isEmpty())
                : clip.sample(pos, state, mode, direction, progress);
            boolean moving = straight ? panel.isPanelTravelling(extended) || (!reset && before != progress)
                : (!reset && before != progress) || (mode.getKind() == PanelAnimationMode.Kind.LOOP && (extended || progress > 0));
            boolean restarted = mode.getKind() == PanelAnimationMode.Kind.ONE_SHOT && before >= 1 && progress == 0;
            update(panel, reset || restarted ? current : previous, current, moving,
                !reset && before != progress && !restarted);
            previous = current;
            lastMode = mode;
            lastDirection = direction;
            lastState = state;
            wasExtended = extended;
        }

        private void update(AnimatedPanelTileEntity panel, PanelFrame before, PanelFrame after,
            boolean plate, boolean carry) {
            World world = panel.func_145831_w();
            BlockPos pos = panel.func_174877_v();
            List<PanelAttachments.Piece> geometry = attachments.geometry(panel.getLinkedBlocks());
            PanelGel gel = PanelGel.of(panel);
            if (!carry && before == after && cachedSweep != null && cachedSweep.before == after
                && cachedSweep.after == after && cachedSweep.plate == plate
                && cachedLinks == attachments.revision && cachedGel == gel.revision) {
                return;
            }
            List<Sweep> links = new ArrayList<>();
            for (PanelAttachments.Piece piece : geometry) {
                Sweep part = new Sweep(before.attachment(piece.frame, piece.box), after.attachment(piece.frame, piece.box),
                    true, Collections.emptyList(), piece.key);
                part.material = piece.material;
                part.outward = piece.outward;
                part.gelBlock = piece.gelBlock;
                if (piece.gelBlock == null) {
                    part.linkedTop = PropGeometry.rotate(part.after.rotation, new Vector3d(0, 1, 0));
                }
                links.add(part);
            }
            addCoatings(links, before, after, gel);
            Sweep sweep = new Sweep(before, after, plate, links, after.localBox);
            cachedSweep = sweep;
            cachedLinks = attachments.revision;
            cachedGel = gel.revision;
            WORLDS.computeIfAbsent(world, ignored -> new HashMap<>()).put(pos.func_185334_h(), sweep);
            if (carry) {
                sweep.carry(world, 0);
            }
        }

        private void clear(World world, BlockPos pos) {
            remove(world, pos);
            previous = null;
            lastState = null;
        }

        private double initial(PanelAnimationMode mode, boolean extended) {
            switch (mode.getKind()) {
                case LOOP: return 0;
                case ONE_SHOT: return 1;
                default: return extended ? 0 : 1;
            }
        }

        private double advance(PanelAnimationMode mode, boolean extended, double before, double amount, boolean reset) {
            if (reset) {
                return before;
            }
            switch (mode.getKind()) {
                case LOOP: return extended ? (before + amount) % 1 : before;
                case ONE_SHOT: return extended && !wasExtended && before >= 1 ? 0 : Math.min(1, before + amount);
                default: return extended ? Math.max(0, before - amount) : Math.min(1, before + amount);
            }
        }
    }

    static final class Sweep {
        final PanelFrame before;
        final PanelFrame after;
        final AxisAlignedBB bounds;
        final boolean plate;
        final Object key;
        GelType material = GelType.NONE;
        Vector3d outward;
        Vector3d linkedTop;
        Block gelBlock;
        boolean leaning;
        boolean sculpture;
        final List<Sweep> attachments;
        private List<Sweep> cachedParts;
        private List<AxisAlignedBB> boxes;
        private PanelFrame rampSupport;

        Sweep(PanelFrame before, PanelFrame after) {
            this(before, after, true, Collections.emptyList(), after.localBox);
        }

        Sweep(PanelFrame before, PanelFrame after, boolean plate, List<Sweep> attachments, Object key) {
            this.before = before;
            this.after = after;
            this.plate = plate;
            this.attachments = attachments;
            this.key = key;
            AxisAlignedBB region = before.bounds().func_111270_a(after.bounds()).func_186662_g(0.15);
            for (Sweep attachment : attachments) {
                region = region.func_111270_a(attachment.bounds);
            }
            this.bounds = region;
        }

        List<Sweep> parts() {
            if (!plate) {
                return attachments;
            }
            if (attachments.isEmpty()) {
                return Collections.singletonList(this);
            }
            if (cachedParts == null) {
                cachedParts = new ArrayList<>(attachments);
                cachedParts.add(this);
            }
            return cachedParts;
        }

        boolean isLinked() {
            return key instanceof List;
        }

        List<AxisAlignedBB> boxes() {
            if (boxes == null) {
                boxes = after.collisionBoxes();
            }
            return boxes;
        }

        List<AxisAlignedBB> collisionBoxes(AxisAlignedBB reach) {
            // The Sculpture body provides solidity. Coating volumes supply gel contact only;
            // separate tile edges otherwise become extra walls in vanilla's axis solver.
            if (sculpture && outward != null) {
                return Collections.emptyList();
            }
            return sculpture ? after.hull().queryBoxes(reach) : boxes();
        }

        PanelFrame rampSupportFrame() {
            if (!sculpture || gelBlock == null || outward == null) {
                return after;
            }
            if (rampSupport == null) {
                // Coatings do not add a second solid hull to Sculptures. Probe
                // their backing face, where the entity stands. The outer face's
                // vertical gap grows as thickness / normal.y on steep slopes.
                Vector3d inward = PropGeometry.rotate(after.rotation, outward).func_186678_a(-PanelGel.THICKNESS);
                rampSupport = new PanelFrame(after.center.func_178787_e(inward), after.rotation, after.localBox);
            }
            return rampSupport;
        }

        Vector3d rampNormal(AxisAlignedBB body, Vector3d requested) {
            if (sculpture && gelBlock == null) {
                Vector3d closest = null;
                double distance = .20;
                for (Direction side : Direction.values()) {
                    Vector3d normal = PropGeometry.rotate(after.rotation, Vector3d.func_237491_b_(side.func_176730_m()));
                    if (!walkableSlope(normal)) {
                        continue;
                    }
                    if (requested != null) {
                        if (requested.func_72430_b(normal) > .995) {
                            return normal;
                        }
                    } else {
                        double gap = Math.abs(after.faceGap(body, normal));
                        if (gap < distance) {
                            closest = normal;
                            distance = gap;
                        }
                    }
                }
                return closest;
            }
            Vector3d normal = outward != null ? PropGeometry.rotate(after.rotation, outward) : linkedTop;
            if (normal == null && !isLinked()) {
                normal = PropGeometry.rotate(after.rotation, new Vector3d(0, 1, 0));
                if (normal.field_72448_b < 0) {
                    normal = normal.func_216371_e();
                }
            }
            return normal != null && (requested == null || requested.func_72430_b(normal) > .995) ? normal : null;
        }

        void carry(World world, float yawDelta) {
            List<Entity> entities = world.func_72839_b(null, bounds);
            entities.removeIf(entity -> PhysicsProps.active(entity) || entity.field_70145_X
                || entity.func_175149_v() || entity.func_184218_aH()
                || sculpture && (entity instanceof PlayerEntity
                    ? !world.field_72995_K || !(entity instanceof SculptureRider) : world.field_72995_K));
            if (entities.isEmpty()) {
                return;
            }
            Sweep previous = PUSHING.get();
            PUSHING.set(this);
            try {
                List<Sweep> parts = new ArrayList<>(parts());
                // The plate carries an entity once. Coatings move with its surface and need no second side push.
                parts.removeIf(part -> part.key instanceof Integer || part.sculpture && part.gelBlock != null);
                Map<Entity, Sweep> riders = new HashMap<>();
                for (Entity entity : entities) {
                    AxisAlignedBB box = entity.func_174813_aQ();
                    for (Sweep part : parts) {
                        if (part.sculpture ? Double.isFinite(part.before.sculptureRiderTop(box)) : part.before.supports(box)) {
                            riders.put(entity, part);
                            break;
                        }
                    }
                }
                for (int i = 1; i <= 3; i++) {
                    List<PanelFrame> start = new ArrayList<>(parts.size());
                    List<PanelFrame> end = new ArrayList<>(parts.size());
                    for (Sweep part : parts) {
                        start.add(part.before.interpolate(part.after, (i - 1) / 3f));
                        end.add(part.before.interpolate(part.after, i / 3f));
                    }
                    for (Entity entity : entities) {
                        if (PhysicsProps.active(entity) || entity.field_70145_X || entity.func_175149_v() || entity.func_184218_aH()) {
                            continue;
                        }
                        AxisAlignedBB box = entity.func_174813_aQ();
                        Sweep support = riders.get(entity);
                        if (support != null) {
                            int part = parts.indexOf(support);
                            PanelFrame from = start.get(part);
                            PanelFrame to = end.get(part);
                            Vector3d foot = box.func_189972_c().func_72441_c(0, -box.func_216360_c() / 2, 0);
                            Vector3d delta = support.sculpture && entity.func_225608_bj_() && !from.rotation.equals(to.rotation)
                                ? from.crouchingRiderMotion(box, foot, to) : from.motionOf(from.closestPoint(foot), to);
                            AxisAlignedBB shifted = box.func_191194_a(new Vector3d(delta.field_72450_a, 0, delta.field_72449_c));
                            double correction = (support.sculpture ? to.sculptureRiderTop(shifted) : to.supportHeight(shifted))
                                - box.field_72338_b - delta.field_72448_b;
                            if (support.sculpture && !from.localBox.equals(to.localBox) && Double.isFinite(correction)) {
                                delta = delta.func_72441_c(0, correction + .0001, 0);
                            } else if (support.sculpture) {
                                double nextTop = to.sculptureRiderTop(box.func_191194_a(delta));
                                if (Double.isFinite(nextTop)) {
                                    delta = new Vector3d(delta.field_72450_a, nextTop - box.field_72338_b + .0001, delta.field_72449_c);
                                }
                            } else if (correction > .0001 && correction < .21) {
                                delta = delta.func_72441_c(0, Math.min(.075, correction) + .0001, 0);
                            }
                            if (delta.func_189985_c() > 1e-10) {
                                boolean grounded = entity.func_233570_aj_();
                                entity.func_213315_a(MoverType.SHULKER, delta);
                                entity.func_230245_c_(support.sculpture ? Double.isFinite(to.sculptureRiderTop(entity.func_174813_aQ()))
                                    : grounded || to.supports(entity.func_174813_aQ()));
                                if (entity.func_233570_aj_()) {
                                    entity.field_70143_R = 0;
                                }
                            }
                            if (yawDelta != 0 && Double.isFinite(to.sculptureRiderTop(entity.func_174813_aQ()))) {
                                turnRider(entity, yawDelta / 3);
                            }
                            continue;
                        }
                        for (int part = 0; part < parts.size(); part++) {
                            PanelFrame from = start.get(part);
                            PanelFrame to = end.get(part);
                            if (!to.overlaps(box)) {
                                continue;
                            }
                            Vector3d delta = from.localBox.equals(to.localBox) ? Vector3d.field_186680_a : from.expansionPush(box, to);
                            if (delta.func_189985_c() <= 1e-10) {
                                delta = from.motionOf(from.closestPoint(box.func_189972_c()), to);
                            }
                            if (delta.func_189985_c() > 1e-10) {
                                entity.func_213315_a(MoverType.SHULKER, delta);
                                break;
                            }
                        }
                    }
                }
            } finally {
                if (previous == null) {
                    PUSHING.remove();
                } else {
                    PUSHING.set(previous);
                }
            }
        }

        private static void turnRider(Entity entity, float yaw) {
            boolean client = entity.field_70170_p.field_72995_K;
            // The controlling client sends player yaw to the server in its normal movement packet.
            if (entity instanceof PlayerEntity ? client && ((PlayerEntity) entity).func_175144_cb() : !client) {
                entity.field_70177_z += yaw;
                if (entity instanceof SculptureRider) {
                    ((SculptureRider) entity).sableprops$addSculptureYaw(yaw);
                }
                if (entity instanceof LivingEntity) {
                    LivingEntity living = (LivingEntity) entity;
                    living.field_70759_as += yaw;
                    living.field_70761_aq += yaw;
                }
            }
        }
    }
}
