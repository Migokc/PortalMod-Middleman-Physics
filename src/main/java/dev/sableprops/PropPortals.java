package dev.sableprops;

import java.util.List;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.core.math.Vec3;

public final class PropPortals {
    private static final double CLEARANCE = 0.002;

    private PropPortals() {}

    public static boolean linkedHere(World world, PortalEntity portal) {
        return portal.func_70089_S() && portal.isOpen() && portal.field_70170_p == world
            && portal.getOtherPortal().map(exit -> exit.field_70170_p == world && exit.func_70089_S()).orElse(false);
    }

    static PortalEntity crossing(List<PortalEntity> portals, Vector3d from, Vector3d to) {
        PortalEntity entry = null;
        double nearest = 1;
        for (PortalEntity portal : portals) {
            double start = depth(portal, from);
            double end = depth(portal, to);
            double clearance = normal(portal).field_72448_b > .99 ? CLEARANCE + 1.0 / 64 : CLEARANCE;
            if (start >= -clearance && end < 0 && end < start) {
                double fraction = planeFraction(start, end);
                Vector3d intersection = from.func_178787_e(to.func_178788_d(from).func_186678_a(fraction));
                if (fraction < nearest && aligned(portal, intersection)) {
                    entry = portal;
                    nearest = fraction;
                }
            }
        }
        return entry;
    }

    static double planeFraction(PortalEntity portal, Vector3d from, Vector3d to) {
        return planeFraction(depth(portal, from), depth(portal, to));
    }

    private static double planeFraction(double start, double end) {
        return Math.max(0, start / (start - end));
    }

    static Vector3d keepInFront(PortalEntity portal, Vector3d center) {
        double depth = depth(portal, center);
        return depth >= CLEARANCE ? center : center.func_178787_e(normal(portal).func_186678_a(CLEARANCE - depth));
    }

    static double depth(PortalEntity portal, Vector3d point) {
        return point.func_178788_d(portal.func_213303_ch()).func_72430_b(normal(portal));
    }

    static Vector3d normal(PortalEntity portal) {
        return new Vec3(portal.getNormal()).to3d();
    }

    public static boolean aligned(PortalEntity portal, Vector3d center) {
        return portal.arePointsAlignedToPortal(new Vec3(center));
    }

    static boolean overlapsBacking(PortalEntity portal, PanelFrame frame) {
        for (BlockPos cell : portal.getBlocksBehind()) {
            if (frame.overlaps(new AxisAlignedBB(cell).func_186662_g(.002))) {
                return true;
            }
        }
        return false;
    }

    public static BeamEntry beamEntry(World world, Vector3d from, Vector3d to, PortalEntity skip) {
        Vector3d ray = to.func_178788_d(from);
        double nearest = 1;
        BeamEntry hit = null;
        for (PortalEntity portal : PortalEntity.getOpenPortals(world, new AxisAlignedBB(from, to).func_186662_g(.08),
            candidate -> candidate != skip && candidate.field_70170_p == world && candidate.getOtherPortal().isPresent())) {
            double approach = ray.func_72430_b(normal(portal));
            if (approach >= -1e-7) {
                continue;
            }
            double fraction = -depth(portal, from) / approach;
            if (fraction > 1e-7 && fraction <= nearest) {
                Vector3d point = from.func_178787_e(ray.func_186678_a(fraction));
                if (aligned(portal, point)) {
                    nearest = fraction;
                    hit = new BeamEntry(portal, point);
                }
            }
        }
        return hit;
    }

    public static Vector3d beamExit(PortalEntity entry, PortalEntity exit, Vector3d point) {
        Vector3d position = entry.teleportPoint(new Vec3(point)).to3d();
        return position.func_178787_e(normal(exit).func_186678_a(CLEARANCE - depth(exit, position)));
    }

    public static final class BeamEntry {
        public final PortalEntity portal;
        public final Vector3d point;

        private BeamEntry(PortalEntity portal, Vector3d point) {
            this.portal = portal;
            this.point = point;
        }
    }

    static void addSurfaceBacking(PortalEntity portal, Set<BlockPos> openings) {
        Vector3d normal = normal(portal);
        Direction face = Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
        if (normal.func_72430_b(Vector3d.func_237491_b_(face.func_176730_m())) < .999) {
            return;
        }
        double offset = portal.getPersistentData().func_74769_h("SablePropsPanelGelOffset");
        AxisAlignedBB footprint = portal.func_174813_aQ().func_186664_h(.002)
            .func_191194_a(normal.func_186678_a(-.018 - Math.max(0, offset)));
        // The visible aperture can be in the gel cell while Box3D keys its contact to the block behind that face.
        Set<BlockPos> backing = new java.util.HashSet<>(portal.getBlocksBehind());
        BlockPos.func_239581_a_(footprint).forEach(pos -> backing.add(pos.func_185334_h()));
        BlockPos.func_239581_a_(footprint.func_191194_a(normal.func_186678_a(.065)))
            .forEach(pos -> backing.add(pos.func_185334_h()));
        for (BlockPos cell : backing) {
            BlockState state = portal.field_70170_p.func_180495_p(cell);
            if (state.func_177230_c() instanceof AbstractGelBlock
                && state.func_177229_b(AbstractGelBlock.STATES.get(face.func_176734_d()))) {
                openings.add(cell.func_177972_a(face.func_176734_d()));
                openings.add(cell);
            } else if (Math.abs(normal.field_72448_b) > .999 && new AxisAlignedBB(cell).func_72326_a(footprint)) {
                openings.add(cell);
            }
        }
    }
}
