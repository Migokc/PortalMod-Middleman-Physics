package dev.sableprops;

import dev.sableprops.mixin.PanelIkBodyAccessor;
import java.util.Arrays;
import java.util.Map;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.PanelAnimationMode;
import net.mcreator.portalmodmod.block.PanelDeployDirection;
import net.mcreator.portalmodmod.block.PanelIkMotion;
import net.mcreator.portalmodmod.client.model.PanelIkSolver;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import software.bernie.geckolib3.core.processor.IBone;

final class PanelIkPose {
    private final double[] joints = new double[PanelIkSolver.JOINTS];
    private double[] lastKnobs;
    private boolean settled;
    private double lastWeight = -1;
    private BlockState lastState;
    private PanelFrame lastFrame;

    static PanelFrame folded(BlockPos pos, BlockState state) {
        PanelAnimationMode home = ((AnimatedPanelBlock) state.func_177230_c()).defaultAnimationMode();
        return PanelClip.of(home).sample(pos, state, home, PanelDeployDirection.getDefault(), 1);
    }

    PanelFrame sample(AnimatedPanelTileEntity panel, BlockPos pos, BlockState state) {
        PanelAnimationMode home = ((AnimatedPanelBlock) state.func_177230_c()).defaultAnimationMode();
        PanelClip clip = PanelClip.of(home);
        PanelIkMotion.Body body = panel.getIkBody();
        double weight = ((PanelIkBodyAccessor) (Object) body).sableprops$weight();
        double[] knobs = body.getKnobs();
        if (weight == lastWeight && state == lastState && (weight == 0 || settled && Arrays.equals(lastKnobs, knobs))) {
            return lastFrame;
        }
        Map<String, IBone> bones = clip.ikHome(home);
        lastWeight = weight;
        lastState = state;
        if (weight <= 0) {
            lastKnobs = null;
            lastFrame = clip.ikPlate(pos, state, home, PanelIkSolver.plateOf(bones::get), 0);
            return lastFrame;
        }
        if (!settled || !Arrays.equals(lastKnobs, knobs)) {
            PanelIkSolver solver = PanelIkSolver.of(bones::get);
            if (lastKnobs == null) {
                Arrays.fill(joints, 0);
                for (int i = 1; i < 12; i++) {
                    double[] partial = knobs.clone();
                    for (int axis = 0; axis < partial.length; axis++) {
                        partial[axis] *= i / 12.0;
                    }
                    solve(solver, partial);
                }
            }
            int rounds = lastKnobs == null ? 20 : 1;
            for (int i = 0; i < rounds; i++) {
                double[] before = joints.clone();
                solve(solver, knobs);
                settled = true;
                for (int j = 0; j < joints.length; j++) {
                    settled &= Math.abs(joints[j] - before[j]) < 1e-6;
                }
                if (settled) {
                    break;
                }
            }
            lastKnobs = knobs;
        }
        PanelIkSolver.apply(joints, bones::get, weight * weight * (3 - 2 * weight));
        lastFrame = clip.ikPlate(pos, state, home, PanelIkSolver.plateOf(bones::get), knobs[6]);
        return lastFrame;
    }

    private void solve(PanelIkSolver solver, double[] knobs) {
        double[][] axes = PanelIkMotion.orientation(knobs[3], knobs[4], knobs[5]);
        solver.solve(joints, PanelIkMotion.centre(knobs), axes[0], axes[1]);
    }
}
