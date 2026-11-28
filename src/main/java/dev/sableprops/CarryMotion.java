package dev.sableprops;

import net.minecraft.util.math.vector.Vector3d;

final class CarryMotion {
    static final double MAX_EXTRA_RANGE = 2;
    private static final double ASSIST_DISTANCE = 3;
    private static final double RECOVERY_RESET_DISTANCE = 2.8;
    private static final double RECOVERY_GOAL_TOLERANCE = 0.65;
    private static final int RECOVERY_TICKS = 10;

    private CarryMotion() {}

    static double rangeAllowance(double previous, double separatingSpeed) {
        double extra = Math.min(MAX_EXTRA_RANGE, (separatingSpeed - 6) * 0.15);
        return Math.max(extra, Math.max(0, previous - 0.25));
    }

    static Vector3d springVelocity(Vector3d error, boolean recovering) {
        double gain = recovering ? 28 : 16;
        double limit = recovering ? 40 : 26;
        double distance = error.func_72433_c();
        return distance > 0 ? error.func_186678_a(Math.min(gain, limit / distance)) : error;
    }

    static final class Recovery {
        private long deadline;
        private boolean armed = true;

        boolean update(double distance, double distanceToGoal, long tick) {
            return update(distance, distanceToGoal, tick, 0);
        }

        boolean update(double distance, double distanceToGoal, long tick, double allowance) {
            distance -= Math.max(0, allowance);
            if (deadline > 0 && (tick >= deadline || distanceToGoal <= RECOVERY_GOAL_TOLERANCE)) {
                deadline = 0;
            }
            if (deadline == 0 && distance <= RECOVERY_RESET_DISTANCE) {
                armed = true;
            }
            if (armed && distance >= ASSIST_DISTANCE && Double.isFinite(distance)) {
                deadline = tick + RECOVERY_TICKS;
                armed = false;
            }
            return deadline > 0;
        }

        void reset() {
            deadline = 0;
            armed = true;
        }
    }
}
