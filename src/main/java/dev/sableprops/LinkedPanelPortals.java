package dev.sableprops;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import dev.sableprops.mixin.PanelLinkAccess;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.network.PacketDistributor;
import net.portalmod.common.blocks.PortalableBlock;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalManager;
import net.portalmod.common.sorted.portal.SPortalShotPacket;
import net.portalmod.core.init.PacketInit;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.ModUtil;
import org.lex.apertureprops.slant.SlantSpawner;

public final class LinkedPanelPortals {
    private static final String SUPPORT = "SablePropsLinkedPortalFaces";
    private static final String MOUNT = "SablePropsLinkedAperture";
    private static final double PORTAL_GAP = .006;
    private static final AxisAlignedBB CELL = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

    private LinkedPanelPortals() {}

    public static Set<BlockPos> owners(PortalEntity portal) {
        return ((LinkedPortalAccess) portal).sableprops$linkedPanels();
    }

    public static MountedPortalFrame savedFrame(PortalEntity portal) {
        return MountedPortalFrame.read(portal.getPersistentData().func_74775_l(MOUNT));
    }

    public static BlockRayTraceResult clip(World world, RayTraceContext ray, BlockRayTraceResult old) {
        Vector3d from = ray.func_222253_b(), to = ray.func_222250_a();
        AxisAlignedBB search = new AxisAlignedBB(from, to).func_186662_g(.001);
        double nearest = old == null || old.func_216346_c() == RayTraceResult.Type.MISS
            ? from.func_72436_e(to) + 1e-7 : from.func_72436_e(old.func_216347_e());
        BlockRayTraceResult hit = old;
        double length = from.func_72438_d(to);
        if (length > 1e-7) {
            Sculpture.Hit sculpture = Sculpture.trace(world, from, to, Math.sqrt(nearest) / length, candidate -> {
                Block gel = candidate.tile.gel(candidate.square);
                BlockState state = gel == null ? candidate.tile.displayMaterial(candidate.square) : gel.func_176223_P();
                return !state.func_235714_a_(net.portalmod.core.init.BlockTagInit.PORTAL_TRANSPARENT);
            });
            if (sculpture != null) {
                hit = sculpture;
                nearest = from.func_72436_e(hit.func_216347_e());
            }
        }
        for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
            if (entry.getValue().sculpture || !entry.getValue().bounds.func_72326_a(search)) {
                continue;
            }
            for (PanelMotion.Sweep part : entry.getValue().parts()) {
                if (!part.isLinked() || !part.bounds.func_72326_a(search)) {
                    continue;
                }
                PanelFrame frame = part.after;
                Vector3d point = PropGeometry.clip(frame.localBox, frame.center, frame.rotation, from, to).orElse(null);
                if (point == null) {
                    point = PropGeometry.clip(frame.localBox.func_186662_g(LinkedPortalFit.SEAM_TOLERANCE),
                        frame.center, frame.rotation, from, to).orElse(null);
                }
                if (point == null || from.func_72436_e(point) >= nearest) {
                    continue;
                }
                Vector3d local = frame.localPoint(point);
                Vector3d travel = frame.localPoint(to).func_178788_d(frame.localPoint(from));
                Vector3d normal = PropGeometry.rotate(frame.rotation, unit(surfaceSide(frame.localBox, local, travel)));
                if (to.func_178788_d(from).func_72430_b(normal) < 0) {
                    hit = new BlockRayTraceResult(point, cardinal(normal), new BlockPos(point.func_178788_d(normal.func_186678_a(.002))), false);
                    nearest = from.func_72436_e(point);
                }
            }
        }
        return hit instanceof Sculpture.Hit && AddonSupport.apertureProps()
            ? SculpturePortalHelpers.snap(world, from, hit) : hit;
    }

    static Direction surfaceSide(AxisAlignedBB box, Vector3d local, Vector3d travel) {
        double[] distance = {local.field_72448_b - box.field_72338_b, box.field_72337_e - local.field_72448_b,
            local.field_72449_c - box.field_72339_c, box.field_72334_f - local.field_72449_c,
            local.field_72450_a - box.field_72340_a, box.field_72336_d - local.field_72450_a};
        int closest = 0;
        double incidence = -travel.func_72430_b(unit(Direction.func_82600_a(closest)));
        for (int i = 1; i < distance.length; i++) {
            double approach = -travel.func_72430_b(unit(Direction.func_82600_a(i)));
            if (distance[i] < distance[closest] - 1e-6
                || Math.abs(distance[i] - distance[closest]) <= 1e-6 && approach > incidence) {
                closest = i;
                incidence = approach;
            }
        }
        return Direction.func_82600_a(closest);
    }

    public static Face target(World world, Vector3d hit, Direction shotFace) {
        Face target = null;
        double gap = .075;
        Vector3d shotNormal = unit(shotFace);
        AxisAlignedBB search = new AxisAlignedBB(hit, hit).func_186662_g(gap);
        for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
            if (!entry.getValue().bounds.func_72326_a(search)) {
                continue;
            }
            for (Face face : faces(world, entry.getKey(), entry.getValue(), search)) {
                Vector3d relative = hit.func_178788_d(face.center);
                double depth = Math.abs(relative.func_72430_b(face.normal));
                double alignment = face.normal.func_72430_b(shotNormal);
                if (alignment <= .45 || Math.abs(relative.func_72430_b(face.up)) > face.halfHeight + .001
                    || Math.abs(relative.func_72430_b(face.right)) > face.halfWidth + .001) {
                    continue;
                }
                boolean preferred = depth < gap;
                if (target != null && Math.abs(depth - gap) <= .001) {
                    double oldAlignment = target.normal.func_72430_b(shotNormal);
                    if (Math.abs(alignment - oldAlignment) > .001) {
                        preferred = alignment > oldAlignment;
                    } else {
                        boolean portalable = face.portalable(world), previousPortalable = target.portalable(world);
                        preferred = portalable != previousPortalable ? portalable : depth < gap;
                    }
                }
                if (preferred) {
                    gap = depth;
                    target = face;
                }
            }
        }
        return target;
    }

    public static PortalEntity place(World world, Face face, Vector3d hit, Direction shotUp, PortalEnd end, String hue, UUID gun) {
        if (!(world instanceof ServerWorld) || !face.portalable(world)) {
            return null;
        }
        PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(face.owner);
        if (sweep == null || moving(world, face.owner, sweep)) {
            return null;
        }
        Vector3d up = axisUp(face, unit(shotUp));
        Vector3d right = up.func_72431_c(face.normal);
        Vector3d relative = hit.func_178788_d(face.center);
        List<Face> valid = new ArrayList<>();
        AxisAlignedBB search = new AxisAlignedBB(hit, hit).func_186662_g(3);
        for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
            if (entry.getValue().bounds.func_72326_a(search) && !moving(world, entry.getKey(), entry.getValue())) {
                valid.addAll(validFaces(world, faces(world, entry.getKey(), entry.getValue(), search), face.center, face.normal, up));
            }
        }
        List<Rectangle2D.Double> rectangles = rectangles(valid, face.center, right, up);
        for (Vector3d candidate : LinkedPortalFit.candidates(rectangles, relative.func_72430_b(right), relative.func_72430_b(up))) {
            if (!LinkedPortalFit.covered(rectangles, candidate.field_72450_a, candidate.field_72448_b)) {
                continue;
            }
            Vector3d surface = face.center.func_178787_e(right.func_186678_a(candidate.field_72450_a))
                .func_178787_e(up.func_186678_a(candidate.field_72448_b));
            List<Face> support = supportFaces(valid, surface, right, up);
            Vector3d center = surface.func_178787_e(face.normal.func_186678_a(PORTAL_GAP));
            if (PanelGelPortals.occupied(world, center, face.normal, up, gun, end) || !clear(world, surface, face.normal, up)) {
                continue;
            }
            PortalEntity portal = AddonSupport.apertureProps()
                ? ApertureSpawner.spawn((ServerWorld) world, gun, end, hue, center, face.normal, up)
                : spawnMounted((ServerWorld) world, gun, end, hue, center, face.normal, up);
            if (portal != null) {
                portal.getPersistentData().func_74778_a(SUPPORT, signature(support, true));
                CompoundNBT mount = new CompoundNBT();
                writeVector(mount, "Center", center);
                writeVector(mount, "Normal", face.normal);
                writeVector(mount, "Up", up);
                portal.getPersistentData().func_218657_a(MOUNT, mount);
                Set<BlockPos> owners = new LinkedHashSet<>();
                support.forEach(part -> owners.add(part.owner));
                ((LinkedPortalAccess) portal).sableprops$linkedPanels(owners);
                world.func_184148_a(null, center.field_72450_a, center.field_72448_b, center.field_72449_c,
                    SoundInit.PORTAL_OPEN.get(), SoundCategory.NEUTRAL, 1, ModUtil.randomSlightSoundPitch());
                PacketInit.INSTANCE.send(PacketDistributor.ALL.noArg(), new SPortalShotPacket(portal.func_145782_y()));
            }
            return portal;
        }
        return null;
    }

    private static PortalEntity spawnMounted(ServerWorld world, UUID gun, PortalEnd end, String hue,
        Vector3d center, Vector3d normal, Vector3d up) {
        MountedPortalFrame frame = MountedPortalFrame.of(normal, up);
        if (frame == null) {
            return null;
        }
        Direction facing = cardinal(normal);
        Direction vertical = Direction.UP;
        double best = -Double.MAX_VALUE;
        for (Direction candidate : Direction.values()) {
            double alignment = unit(candidate).func_72430_b(up);
            if (candidate.func_176740_k() != facing.func_176740_k() && alignment > best) {
                vertical = candidate;
                best = alignment;
            }
        }
        PortalEntity portal = new PortalEntity(world);
        portal.setDirection(facing);
        portal.setUpVector(vertical);
        portal.setGunUUID(gun);
        portal.setEnd(end);
        portal.setHue(hue);
        portal.func_70107_b(center.field_72450_a, center.field_72448_b, center.field_72449_c);
        ((LinkedPortalAccess) portal).sableprops$mountedFrame(frame);
        PortalManager.getInstance().put(gun, end, portal);
        world.func_217376_c(portal);
        return portal;
    }

    private static final class ApertureSpawner {
        static PortalEntity spawn(ServerWorld world, UUID gun, PortalEnd end, String hue, Vector3d at, Vector3d normal, Vector3d up) {
            return SlantSpawner.spawn(world, gun, end, hue, new Vec3(at), new Vec3(normal), new Vec3(up));
        }
    }

    public static boolean survives(PortalEntity portal) {
        World world = portal.field_70170_p;
        CompoundNBT data = portal.getPersistentData();
        CompoundNBT mount = data.func_74775_l(MOUNT);
        boolean savedMount = mount.func_150297_b("CenterX", 99);
        Vector3d normal = savedMount ? readVector(mount, "Normal") : PropPortals.normal(portal);
        Vector3d up = savedMount ? readVector(mount, "Up") : portal.getSourceBasis().getY().to3d();
        Vector3d center = savedMount ? readVector(mount, "Center") : portal.func_213303_ch();
        Vector3d right = up.func_72431_c(normal);
        Vector3d surface = center.func_178788_d(normal.func_186678_a(PORTAL_GAP));
        List<Face> valid = new ArrayList<>();
        AxisAlignedBB search = new AxisAlignedBB(surface, surface).func_186662_g(2);
        boolean waiting = false;
        for (BlockPos owner : owners(portal)) {
            if (!world.func_175667_e(owner)) {
                waiting = true;
                continue;
            }
            PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(owner);
            if (sweep == null && portal.getAge() < 4 && supportTile(world.func_175625_s(owner))) {
                waiting = true;
                continue;
            }
            if (sweep == null || moving(world, owner, sweep)) {
                return false;
            }
            List<Face> support = supportFaces(validFaces(world, faces(world, owner, sweep, search), surface, normal, up), surface, right, up);
            if (support.isEmpty()) {
                return false;
            }
            valid.addAll(support);
        }
        if (waiting) {
            return true;
        }
        String saved = portal.getPersistentData().func_74779_i(SUPPORT);
        String current = signature(valid, true);
        boolean legacy = portal.getPersistentData().func_74764_b("SablePropsLinkedPanel") && owners(portal).size() == 1;
        if ((!current.equals(saved) && !(legacy && signature(valid, false).equals(saved)))
            || !LinkedPortalFit.covered(rectangles(valid, surface, right, up), 0, 0) || !clear(world, surface, normal, up)) {
            return false;
        }
        if (legacy) {
            portal.getPersistentData().func_74778_a(SUPPORT, current);
            portal.getPersistentData().func_82580_o("SablePropsLinkedPanel");
        }
        return true;
    }

    public static boolean hasMount(PortalEntity portal) {
        return portal.getPersistentData().func_150297_b(MOUNT, 10);
    }

    public static boolean moved(PortalEntity portal) {
        Vector3d mounted = readVector(portal.getPersistentData().func_74775_l(MOUNT), "Center");
        return moved(mounted, portal.func_213303_ch());
    }

    static boolean moved(Vector3d mounted, Vector3d current) {
        return mounted.func_72436_e(current) > 1e-8;
    }

    private static void writeVector(CompoundNBT tag, String name, Vector3d value) {
        MountedPortalFrame.writeVector(tag, name, value);
    }

    private static Vector3d readVector(CompoundNBT tag, String name) {
        return MountedPortalFrame.readVector(tag, name);
    }

    private static boolean moving(World world, BlockPos owner, PanelMotion.Sweep sweep) {
        return !sweep.sculpture && (!AddonSupport.portalModMod() || Panels.moving(world, owner, sweep));
    }

    private static boolean supportTile(TileEntity tile) {
        return tile instanceof Sculpture.Tile || AddonSupport.portalModMod() && Panels.isPanel(tile);
    }

    private static boolean sameRotation(Quaternion a, Quaternion b) {
        double dot = a.func_195889_a() * b.func_195889_a() + a.func_195891_b() * b.func_195891_b()
            + a.func_195893_c() * b.func_195893_c() + a.func_195894_d() * b.func_195894_d();
        return Math.abs(dot) > .999999;
    }

    private static List<Face> validFaces(World world, List<Face> faces, Vector3d center, Vector3d normal, Vector3d up) {
        List<Face> valid = new ArrayList<>();
        for (Face face : faces) {
            if (face.coplanar(center, normal, up) && face.portalable(world)) {
                valid.add(face);
            }
        }
        return valid;
    }

    private static boolean clear(World world, Vector3d surface, Vector3d normal, Vector3d up) {
        Vector3d right = up.func_72431_c(normal);
        AxisAlignedBB opening = new AxisAlignedBB(-.499, -.999, .007, .499, .999, .07);
        Quaternion rotation = Rotations.fromAxes(right, up, normal);
        AxisAlignedBB bounds = PropGeometry.worldBounds(opening, surface, rotation);
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.func_239581_a_(bounds)::iterator) {
            if (!world.func_175667_e(pos)) {
                return false;
            }
            for (AxisAlignedBB box : world.func_180495_p(pos).func_196952_d(world, pos).func_197756_d()) {
                if (PropGeometry.overlaps(opening, surface, rotation, box.func_186670_a(pos))) {
                    return false;
                }
            }
        }
        for (PanelMotion.Sweep sweep : PanelMotion.sweeps(world).values()) {
            if (!sweep.bounds.func_72326_a(bounds)) {
                continue;
            }
            for (PanelMotion.Sweep part : sweep.parts()) {
                if (part.after.localBox.func_216364_b() > 0
                    && reachesOpening(part.after, surface, right, up, normal, .007, .07, .499, .999)) {
                    return false;
                }
            }
        }
        return true;
    }

    static boolean reachesOpening(PanelFrame frame, Vector3d center, Vector3d right, Vector3d up, Vector3d normal,
        double minDepth, double maxDepth, double halfWidth, double halfHeight) {
        Vector3d offset = frame.center.func_178788_d(center);
        Vector3d pivot = new Vector3d(offset.func_72430_b(right), offset.func_72430_b(up), offset.func_72430_b(normal));
        Quaternion rotation = Rotations.fromAxes(right, up, normal);
        rotation.func_195892_e();
        rotation.func_195890_a(frame.rotation);
        AxisAlignedBB opening = new AxisAlignedBB(-halfWidth, -halfHeight, minDepth, halfWidth, halfHeight, maxDepth);
        return PropGeometry.overlaps(frame.localBox, pivot, rotation, opening);
    }

    static boolean opens(World world, BlockPos owner, PanelFrame part, Entity entity, AxisAlignedBB travel) {
        if (entity == null) {
            return false;
        }
        return !PortalEntity.getOpenPortals(world, travel.func_186662_g(.24), portal -> {
            Vector3d normal = PropPortals.normal(portal), up = portal.getSourceBasis().getY().to3d();
            Vector3d right = up.func_72431_c(normal), center = portal.func_213303_ch();
            if (!PortalPassage.aligned(travel.func_189972_c(), center, right, up)
                && !PortalPassage.aligned(entity.func_174813_aQ().func_189972_c(), center, right, up)) {
                return false;
            }
            // A Sculpture underneath the actual support block is backing too, even
            // when its anchor/shape is absent from the portal's block ownership list.
            return (portal.func_174813_aQ().func_72326_a(travel) || entity.func_213322_ci().func_72430_b(normal) <= 0)
                && reachesOpening(part, center, right, up, normal, -1.10, .07, .498, .998);
        }).isEmpty();
    }

    private static List<Face> faces(World world, BlockPos owner, PanelMotion.Sweep sweep, AxisAlignedBB search) {
        TileEntity tile = Sculpture.at(world, owner) != null ? Sculpture.at(world, owner) : world.func_175625_s(owner);
        if (tile instanceof Sculpture.Tile) {
            Sculpture.Tile sculpture = (Sculpture.Tile) tile;
            List<Face> result = new ArrayList<>();
            if (sculpture.ghost()) return result;
            String pose = sculpture.transform().write().toString();
            PanelFrame frame = sculpture.frame();
            for (Direction side : Direction.values()) {
                SculptureSquare axes = new SculptureSquare(side, 0, 0);
                for (int v = 0; v < axes.height(frame.localBox); v++) {
                    for (int u = 0; u < axes.width(frame.localBox); u++) {
                        SculptureSquare square = new SculptureSquare(side, u, v);
                        PanelFrame patch = frame.patch(square.bounds(frame.localBox, 0));
                        if (!patch.bounds().func_186662_g(.075).func_72326_a(search)) {
                            continue;
                        }
                        BlockState state = sculpture.displayMaterial(square);
                        Direction source = sculpture.source(square);
                        Block gel = sculpture.gel(square);
                        String key = square.key() + "/" + pose + "/" + state + "/" + source + "/" + gel;
                        result.add(new Face(owner, patch, side, gel, state, source, key));
                    }
                }
            }
            return result;
        }
        return AddonSupport.portalModMod() ? Panels.faces(tile, owner, sweep, search) : Collections.emptyList();
    }

    private static List<Rectangle2D.Double> rectangles(List<Face> faces, Vector3d center, Vector3d right, Vector3d up) {
        List<Rectangle2D.Double> result = new ArrayList<>();
        for (Face face : faces) {
            result.add(face.rectangle(center, right, up));
        }
        return result;
    }

    private static List<Face> supportFaces(List<Face> faces, Vector3d center, Vector3d right, Vector3d up) {
        List<Face> result = new ArrayList<>();
        Rectangle2D aperture = LinkedPortalFit.aperture(0, 0);
        for (Face face : faces) {
            if (face.rectangle(center, right, up).intersects(aperture)) {
                result.add(face);
            }
        }
        return result;
    }

    private static String signature(List<Face> faces, boolean includeOwner) {
        List<String> values = new ArrayList<>();
        for (Face face : faces) {
            values.add((includeOwner ? face.owner.func_218275_a() + "/" : "") + face.signature());
        }
        Collections.sort(values);
        return String.join("|", values);
    }

    private static Vector3d axisUp(Face face, Vector3d desired) {
        double up = desired.func_72430_b(face.up), across = desired.func_72430_b(face.right);
        return Math.abs(up) >= Math.abs(across) ? face.up.func_186678_a(up < 0 ? -1 : 1) : face.right.func_186678_a(across < 0 ? -1 : 1);
    }

    private static Direction cardinal(Vector3d normal) {
        return Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
    }

    private static Vector3d unit(Direction side) {
        return Vector3d.func_237491_b_(side.func_176730_m());
    }

    public static final class Face {
        final BlockPos owner;
        private final Block coating;
        private final BlockState backing;
        private final Direction source;
        private final String signature;
        final double halfWidth, halfHeight;
        final Vector3d base, center, normal, up, right;

        Face(BlockPos owner, PanelFrame frame, Direction side, Block coating, BlockState backing, Direction source, String signature) {
            this.owner = owner;
            this.backing = backing;
            this.source = source;
            this.signature = signature;
            this.coating = coating;
            normal = PropGeometry.rotate(frame.rotation, unit(side)).func_72432_b();
            Vector3d localUp = side.func_176740_k() == Direction.Axis.Y ? unit(Direction.NORTH) : unit(Direction.UP);
            up = PropGeometry.rotate(frame.rotation, localUp).func_72432_b();
            right = up.func_72431_c(normal);
            AxisAlignedBB box = frame.localBox;
            Vector3d mid = box.func_189972_c();
            halfWidth = (side.func_176740_k() == Direction.Axis.X ? box.func_216362_d() : box.func_216364_b()) * .5;
            halfHeight = (side.func_176740_k() == Direction.Axis.Y ? box.func_216362_d() : box.func_216360_c()) * .5;
            double depth = side.func_176740_k() == Direction.Axis.X ? box.func_216364_b()
                : side.func_176740_k() == Direction.Axis.Y ? box.func_216360_c() : box.func_216362_d();
            base = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, mid)).func_178787_e(normal.func_186678_a(depth * .5));
            center = coating == null ? base : base.func_178787_e(normal.func_186678_a(PanelGel.THICKNESS));
        }

        boolean portalable(World world) {
            if (coating != null) {
                int conversion = GelPortalability.conversion(coating);
                if (conversion != 0) {
                    return conversion > 0;
                }
            }
            return PortalableBlock.isPortalable(backing, source, world);
        }

        boolean coplanar(Vector3d origin, Vector3d normal, Vector3d up) {
            return this.normal.func_72430_b(normal) > .9999
                && PortalCoatingFit.samePlane(center.func_178788_d(origin).func_72430_b(normal), 0)
                && Math.max(Math.abs(up.func_72430_b(this.up)), Math.abs(up.func_72430_b(right))) > .9999;
        }

        Rectangle2D.Double rectangle(Vector3d origin, Vector3d x, Vector3d y) {
            Vector3d offset = center.func_178788_d(origin);
            double hx = Math.abs(x.func_72430_b(right)) * halfWidth + Math.abs(x.func_72430_b(up)) * halfHeight;
            double hy = Math.abs(y.func_72430_b(right)) * halfWidth + Math.abs(y.func_72430_b(up)) * halfHeight;
            return new Rectangle2D.Double(offset.func_72430_b(x) - hx, offset.func_72430_b(y) - hy, 2 * hx, 2 * hy);
        }

        String signature() {
            return signature;
        }

    }

    static final class Panels {
        static void coatingChanged(AnimatedPanelTileEntity panel, Link backing, Direction side) {
            World world = panel.func_145831_w();
            BlockPos owner = panel.func_174877_v();
            PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(owner);
            if (sweep == null) {
                return;
            }
            Face changed = linkedFace(owner, backing, sweep.after.attachment(backing.getLocal(), CELL), side, null);
            AxisAlignedBB search = new AxisAlignedBB(changed.base, changed.base).func_186662_g(2);
            for (PortalEntity portal : PortalEntity.getPortals(world, search, p -> p.func_70089_S() && owners(p).contains(owner))) {
                Vector3d normal = PropPortals.normal(portal), up = portal.getSourceBasis().getY().to3d();
                Vector3d surface = portal.func_213303_ch().func_178788_d(normal.func_186678_a(PORTAL_GAP));
                Vector3d bare = surface.func_178788_d(normal.func_186678_a(PanelGel.THICKNESS));
                if ((changed.coplanar(surface, normal, up) || changed.coplanar(bare, normal, up))
                    && changed.rectangle(surface, up.func_72431_c(normal), up).intersects(LinkedPortalFit.aperture(0, 0))) {
                    PortalManager.getInstance().scheduleRemoval(portal);
                }
            }
        }

        private static boolean moving(World world, BlockPos owner, PanelMotion.Sweep sweep) {
            TileEntity tile = Sculpture.at(world, owner) != null ? Sculpture.at(world, owner) : world.func_175625_s(owner);
            return !(tile instanceof AnimatedPanelTileEntity)
                || ((AnimatedPanelTileEntity) tile).isPortalPlacementMoving()
                || sweep.before.center.func_72436_e(sweep.after.center) > 1e-8
                || !sameRotation(sweep.before.rotation, sweep.after.rotation);
        }

        static boolean isPanel(TileEntity tile) {
            return tile instanceof AnimatedPanelTileEntity;
        }

        static int conversion(Block block) {
            return GelPortalability.conversion(block);
        }

        static List<Face> faces(TileEntity tile, BlockPos owner, PanelMotion.Sweep sweep, AxisAlignedBB search) {
            if (!(tile instanceof AnimatedPanelTileEntity)) {
                return Collections.emptyList();
            }
            AnimatedPanelTileEntity panel = (AnimatedPanelTileEntity) tile;
            List<Face> result = new ArrayList<>();
            for (Link link : panel.getLinkedBlocks().getLinks()) {
                if (!link.isDrawn() || LinkedPanelGel.isGel(link)) {
                    continue;
                }
                PanelFrame frame = sweep.after.attachment(link.getLocal(), CELL);
                if (!frame.bounds().func_186662_g(.07).func_72326_a(search)) {
                    continue;
                }
                for (Direction side : Direction.values()) {
                    if (LinkedPanelGel.holdsGel(link, side)) {
                        Block coating = LinkedPanelGel.current(panel, link, side);
                        Face face = linkedFace(owner, link, frame, side, coating);
                        if (coating == null) {
                            coating = alignedCoating(panel, sweep.after, face.base, face.normal);
                        }
                        result.add(coating == face.coating ? face : linkedFace(owner, link, frame, side, coating));
                    }
                }
            }
            return result;
        }

        private static Block alignedCoating(AnimatedPanelTileEntity panel, PanelFrame pose, Vector3d base, Vector3d normal) {
            Vector3d sample = base.func_178787_e(normal.func_186678_a(PanelGel.THICKNESS * .5));
            for (Link link : panel.getLinkedBlocks().getLinks()) {
                if (!link.isDrawn() || !LinkedPanelGel.isGel(link)) {
                    continue;
                }
                PanelFrame frame = pose.attachment(link.getLocal(), CELL);
                Vector3d local = frame.localPoint(sample);
                Direction outward = cardinal(frame.localPoint(sample.func_178787_e(normal)).func_178788_d(local));
                Direction side = outward.func_176734_d();
                if (link.getState().func_177229_b(AbstractGelBlock.STATES.get(side))
                    && PropGeometry.rotate(frame.rotation, unit(outward)).func_72430_b(normal) > .999
                    && AbstractGelBlock.SHAPES.get(side).getShape().func_197752_a()
                        .func_186662_g(.002).func_72318_a(local.func_72441_c(.5, .5, .5))) {
                    return link.getState().func_177230_c();
                }
            }
            return null;
        }

        private static Face linkedFace(BlockPos owner, Link backing, PanelFrame frame, Direction side, Block coating) {
            return new Face(owner, frame, side, coating, backing.getState(), side, linkSignature(backing, side, coating));
        }

        private static String linkSignature(Link backing, Direction side, Block coating) {
            double[] frame = backing.getLocal();
            return ((PanelLinkAccess) (Object) backing).sableprops$id() + ":" + Math.round(frame[0] * 10000)
                + "," + Math.round(frame[1] * 10000) + "," + Math.round(frame[2] * 10000)
                + ":" + side + ":" + backing.getState() + ":" + (coating == null ? "" : coating.getRegistryName());
        }
    }
}
