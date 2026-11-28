package dev.sableprops;

import java.util.function.Predicate;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;

final class PistonMountSite {
    private PistonMountSite() {}

    static BlockPos find(PistonPose.Surface foot, BlockPos support, Direction facing, Predicate<BlockPos> available) {
        BlockPos outside = new BlockPos(foot.point.func_178787_e(foot.normal.func_186678_a(.01)));
        BlockPos preferred = outside.equals(support) ? support.func_177972_a(facing) : outside;
        if (available.test(preferred)) {
            return preferred;
        }

        // The block stores the piston. Its model still uses the exact surface anchor.
        Vector3d probe = foot.point.func_178787_e(foot.normal.func_186678_a(.125));
        BlockPos nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (BlockPos candidate : BlockPos.func_218278_a(outside.func_177982_a(-1, -1, -1), outside.func_177982_a(1, 1, 1))) {
            if (candidate.equals(support) || candidate.equals(preferred)) {
                continue;
            }
            double gap = probe.func_72436_e(Vector3d.func_237489_a_(candidate));
            if (gap < distance && available.test(candidate)) {
                nearest = candidate.func_185334_h();
                distance = gap;
            }
        }
        return nearest;
    }
}
