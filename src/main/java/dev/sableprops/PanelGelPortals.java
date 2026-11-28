package dev.sableprops;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.SlantedPlate;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.world.World;
import net.minecraft.block.BlockState;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalManager;

public final class PanelGelPortals {
    private static final double COATING_REACH = PanelGel.THICKNESS + .025;
    private PanelGelPortals() {}

    public static double offset(World world, Vector3d center, Vector3d normal, Vector3d up) {
        return PortalCoatingFit.offset(layers(world, center, normal, up));
    }

    public static boolean onCoating(World world, Vector3d center, Vector3d normal, Vector3d up) {
        List<PortalCoatingFit.Layer> layers = layers(world, center, normal, up);
        return !layers.isEmpty() && PortalCoatingFit.samePlane(PortalCoatingFit.offset(layers), 0);
    }

    private static List<PortalCoatingFit.Layer> layers(World world, Vector3d center, Vector3d normal, Vector3d up) {
        Vector3d right = up.func_72431_c(normal);
        Quaternion rotation = Rotations.fromAxes(right, up, normal);
        AxisAlignedBB search = PropGeometry.worldBounds(
            new AxisAlignedBB(-.5, -1, -COATING_REACH, .5, 1, COATING_REACH), center, rotation);
        List<PortalCoatingFit.Layer> layers = new ArrayList<>();
        blockGelLayers(world, search, center, normal, up, right, layers);
        for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
            PanelMotion.Sweep sweep = entry.getValue();
            if (sweep.sculpture || !sweep.bounds.func_72326_a(search)) {
                continue;
            }
            for (PanelMotion.Sweep part : sweep.parts()) {
                if (part.key instanceof Integer && part.bounds.func_72326_a(search)) {
                    PortalCoatingFit.Layer layer = panelLayer(part.after, part.outward, center, normal, up, right);
                    if (layer != null) {
                        layers.add(layer);
                    }
                }
            }
        }
        return layers;
    }

    private static void blockGelLayers(World world, AxisAlignedBB search, Vector3d center, Vector3d normal, Vector3d up,
        Vector3d right, List<PortalCoatingFit.Layer> layers) {
        Direction face = Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
        if (normal.func_72430_b(Vector3d.func_237491_b_(face.func_176730_m())) < .999) {
            return;
        }
        Direction side = face.func_176734_d();
        for (BlockPos cell : (Iterable<BlockPos>) BlockPos.func_239581_a_(search)::iterator) {
            if (!world.func_175667_e(cell)) {
                continue;
            }
            BlockState state = world.func_180495_p(cell);
            if (state.func_177230_c() instanceof AbstractGelBlock && state.func_177229_b(AbstractGelBlock.STATES.get(side))) {
                AxisAlignedBB shape = AbstractGelBlock.SHAPES.get(side).getShape().func_197752_a().func_186670_a(cell);
                int axis = face.func_176740_k().ordinal();
                Vector3d across = axis == 0 ? new Vector3d(0, shape.func_216360_c() * .5, 0) : new Vector3d(shape.func_216364_b() * .5, 0, 0);
                Vector3d along = axis == 2 ? new Vector3d(0, shape.func_216360_c() * .5, 0) : new Vector3d(0, 0, shape.func_216362_d() * .5);
                Vector3d surface = shape.func_189972_c().func_178787_e(normal.func_186678_a(PanelGel.THICKNESS * .5));
                PortalCoatingFit.Layer layer = layer(surface, across, along, center, normal, up, right);
                if (layer != null) {
                    layers.add(layer);
                }
            }
        }
    }

    private static PortalCoatingFit.Layer panelLayer(PanelFrame patch, Vector3d outward, Vector3d center,
        Vector3d normal, Vector3d up, Vector3d right) {
        Vector3d face = PropGeometry.rotate(patch.rotation, outward);
        if (face.func_72430_b(normal) < .999) {
            return null;
        }
        Vector3d across = PropGeometry.rotate(patch.rotation, new Vector3d(patch.localBox.func_216364_b() * .5, 0, 0));
        Vector3d along = PropGeometry.rotate(patch.rotation, new Vector3d(0, 0, patch.localBox.func_216362_d() * .5));
        Vector3d surface = patch.center.func_178787_e(face.func_186678_a(patch.localBox.func_216360_c() * .5));
        return layer(surface, across, along, center, normal, up, right);
    }

    private static PortalCoatingFit.Layer layer(Vector3d surface, Vector3d across, Vector3d along,
        Vector3d center, Vector3d normal, Vector3d up, Vector3d right) {
        Vector3d relative = surface.func_178788_d(center);
        double depth = relative.func_72430_b(normal);
        if (depth < -.025 || depth > COATING_REACH) {
            return null;
        }
        double x = relative.func_72430_b(right), y = relative.func_72430_b(up);
        Area footprint = footprint(x, y, across, along, right, up);
        if (!footprint.intersects(LinkedPortalFit.aperture(0, 0))) {
            return null;
        }
        double seam = LinkedPortalFit.SEAM_TOLERANCE;
        return new PortalCoatingFit.Layer(footprint(x, y,
            across.func_178787_e(across.func_72432_b().func_186678_a(seam)),
            along.func_178787_e(along.func_72432_b().func_186678_a(seam)), right, up), depth);
    }

    private static Area footprint(double x, double y, Vector3d across, Vector3d along, Vector3d right, Vector3d up) {
        double ax = across.func_72430_b(right), ay = across.func_72430_b(up);
        double bx = along.func_72430_b(right), by = along.func_72430_b(up);
        Path2D.Double rectangle = new Path2D.Double();
        rectangle.moveTo(x - ax - bx, y - ay - by);
        rectangle.lineTo(x + ax - bx, y + ay - by);
        rectangle.lineTo(x + ax + bx, y + ay + by);
        rectangle.lineTo(x - ax + bx, y - ay + by);
        rectangle.closePath();
        return new Area(rectangle);
    }

    static void coatingChanged(World world, PanelGel.Hit hit) {
        PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(hit.pos);
        if (sweep == null) {
            return;
        }
        PanelFrame frame = sweep.after;
        AxisAlignedBB patch = PanelGel.patch(frame.localBox, hit.slot);
        if (patch == null) {
            return;
        }
        PanelFrame coating = frame.patch(patch);
        Vector3d outward = new Vector3d(0, PanelGel.front(hit.slot) ? 1 : -1, 0);
        for (PortalEntity portal : PortalEntity.getPortals(world, coating.bounds().func_186662_g(2), p -> p.func_70089_S())) {
            Vector3d normal = PropPortals.normal(portal);
            Vector3d up = portal.getSourceBasis().getY().to3d();
            if (panelLayer(coating, outward, portal.func_213303_ch(), normal, up, up.func_72431_c(normal)) != null) {
                PortalManager.getInstance().scheduleRemoval(portal);
            }
        }
    }

    public static boolean occupied(World world, Vector3d center, Vector3d normal, Vector3d up, UUID gun, PortalEnd end) {
        Vector3d right = up.func_72431_c(normal);
        AxisAlignedBB search = new AxisAlignedBB(center, center).func_186662_g(3);
        return !PortalEntity.getPortals(world, search, portal -> {
            Vector3d oldNormal = PropPortals.normal(portal);
            Vector3d relative = portal.func_213303_ch().func_178788_d(center);
            if (!portal.func_70089_S() || gun.equals(portal.getGunUUID()) && end == portal.getEnd()
                || oldNormal.func_72430_b(normal) < .995 || Math.abs(relative.func_72430_b(normal)) > .14) {
                return false;
            }
            Vector3d oldUp = portal.getSourceBasis().getY().to3d();
            Vector3d oldRight = oldUp.func_72431_c(oldNormal);
            for (Vector3d axis : new Vector3d[]{right, up, oldRight, oldUp}) {
                double radius = .5 * (Math.abs(axis.func_72430_b(right)) + Math.abs(axis.func_72430_b(oldRight)))
                    + Math.abs(axis.func_72430_b(up)) + Math.abs(axis.func_72430_b(oldUp));
                if (Math.abs(relative.func_72430_b(axis)) >= radius - .003) {
                    return false;
                }
            }
            return true;
        }).isEmpty();
    }

    public static void addOwners(World world, PortalEntity portal, Set<BlockPos> openings) {
        Vector3d normal = PropPortals.normal(portal);
        Vector3d up = portal.getSourceBasis().getY().to3d();
        for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
            if (!entry.getValue().sculpture && nearPlate(entry.getValue().after, portal.func_213303_ch(), normal, up)) {
                openings.add(entry.getKey());
            }
        }
    }

    static boolean open(World world, PanelFrame frame, Entity entity, AxisAlignedBB travel) {
        if (entity == null) {
            return false;
        }
        return !PortalEntity.getOpenPortals(world, travel.func_186662_g(.24), portal -> portal.field_70170_p == world &&
            nearPlate(frame, portal.func_213303_ch(), PropPortals.normal(portal), portal.getSourceBasis().getY().to3d())
                && (PropPortals.aligned(portal, travel.func_189972_c()) || PropPortals.aligned(portal, entity.func_174813_aQ().func_189972_c()))
                && (portal.func_174813_aQ().func_72326_a(travel) || entity.func_213322_ci().func_72430_b(PropPortals.normal(portal)) <= 0)).isEmpty();
    }

    private static boolean nearPlate(PanelFrame frame, Vector3d center, Vector3d normal, Vector3d up) {
        Vector3d local = frame.localPoint(center);
        AxisAlignedBB box = frame.localBox;
        Vector3d right = up.func_72431_c(normal);
        Vector3d x = PropGeometry.rotate(frame.rotation, new Vector3d(1, 0, 0));
        Vector3d z = PropGeometry.rotate(frame.rotation, new Vector3d(0, 0, 1));
        double across = Math.abs(x.func_72430_b(right)) * .499 + Math.abs(x.func_72430_b(up)) * .999;
        double along = Math.abs(z.func_72430_b(right)) * .499 + Math.abs(z.func_72430_b(up)) * .999;
        return box.func_216364_b() > 0 && Math.abs(local.field_72448_b) < box.field_72337_e + .21
            && local.field_72450_a > box.field_72340_a - across && local.field_72450_a < box.field_72336_d + across
            && local.field_72449_c > box.field_72339_c - along && local.field_72449_c < box.field_72334_f + along
            && Math.abs(PropGeometry.rotate(frame.rotation, new Vector3d(0, 1, 0)).func_72430_b(normal)) > .96;
    }

    public static final class Panels {
        private Panels() {}

        public static boolean converts(World world, BlockPos pos, Direction face, int index) {
            PanelGel gel = PanelGel.at(world, pos);
            PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(pos);
            if (gel == null || sweep == null || sweep.after.localBox.func_216364_b() == 0) {
                return false;
            }
            PanelFrame frame = sweep.after;
            Vector3d up = PropGeometry.rotate(frame.rotation, new Vector3d(0, 1, 0));
            Vector3d normal = Vector3d.func_237491_b_(face.func_176730_m());
            if (world.func_175625_s(pos) instanceof AnimatedPanelTileEntity
                && ((AnimatedPanelTileEntity) world.func_175625_s(pos)).getAnimationMode().getPose(
                    world.func_180495_p(pos).func_177229_b(AnimatedPanelBlock.EXTENDED)).hasSlantedPlate()) {
                SlantedPlate plate = SlantedPlate.of(world, pos);
                if (plate != null) {
                    normal = plate.getNormal();
                }
            }
            boolean front = up.func_72430_b(normal) > 0;
            if (world.func_175625_s(pos) instanceof AnimatedPanelTileEntity
                && ((AnimatedPanelTileEntity) world.func_175625_s(pos)).getScreenCount() > 1) {
                for (int slot = front ? 0 : 2; slot < (front ? 2 : 4); slot++) {
                    AxisAlignedBB patch = PanelGel.patch(frame.localBox, slot);
                    if (patch != null) {
                        Vector3d point = frame.patch(patch).center;
                        if (AnimatedPanelBlock.screenTargetAt(world, pos, new BlockPos(point), point).getIndex() == index) {
                            return GelPortalability.conversion(gel.block(slot)) > 0;
                        }
                    }
                }
            }
            return GelPortalability.conversion(gel.block(index + (front ? 0 : 2))) > 0;
        }

        public static boolean convertsBoard(World world, SlantedPlate plate) {
            PanelGel gel = PanelGel.at(world, plate.getOwnerPos());
            if (gel == null) {
                return false;
            }
            return columnConverts(gel, 0) && (plate.getHalfRight() <= .75 || columnConverts(gel, 1));
        }

        private static boolean columnConverts(PanelGel gel, int across) {
            return GelPortalability.conversion(gel.block(across * 4)) > 0 && GelPortalability.conversion(gel.block(across * 4 + 1)) > 0;
        }

        public static Vector3d slantedPosition(World world, SlantedPlate plate, Vector3d spot) {
            if (spot == null) {
                return null;
            }
            Vector3d normal = plate.getNormal();
            double offset = offset(world, spot, normal, plate.getUp());
            return Double.isFinite(offset) ? spot.func_178787_e(normal.func_186678_a(offset)) : null;
        }
    }
}
