package dev.sableprops;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.SoundInit;

/** Gel responses for Minecraft travel; never creates a native physics body. */
public final class VanillaPropGels {
    private static final String APEX = "SablePropsGelApex", AXIS = "SablePropsGelGravity";
    private static final double LAUNCH = launchSpeed(5);
    private VanillaPropGels() {}

    public static boolean owns(Entity entity, GelType type) {
        return PhysicsProps.coatable(entity) && !ModSettings.physics(entity.field_70170_p)
            && ((PropAccess) entity).sableprops$coating().gel == type;
    }

    public static Motion begin(Entity entity) {
        if (entity.field_70170_p.field_72995_K || !PhysicsProps.coatable(entity)
            || ModSettings.physics(entity.field_70170_p)) return null;
        if (PhysicsProps.inTube(entity) || entity.func_184218_aH() || ((TestElementEntity) entity).isPickedUp()
            || ((TestElementEntity) entity).isFizzling() || entity.field_70145_X) {
            reset(entity); return null;
        }
        GelType gel = ((PropAccess) entity).sableprops$coating().gel;
        return gel == GelType.NONE ? null : new Motion(entity, gel);
    }

    public static void finish(Entity entity, Motion motion) {
        if (motion == null) return;
        if (entity.func_70090_H()) { ((PropAccess) entity).sableprops$washGel(); return; }
        if (((PropAccess) entity).sableprops$coating().gel != motion.gel) return;
        Vector3d now = entity.func_213322_ci(), delta = entity.func_213303_ch().func_178788_d(motion.start);
        // Portal crossings retain the native teleport velocity instead of reading as a collision.
        if (delta.func_72433_c() > motion.before.func_72433_c() + 2) return;
        boolean collision = entity.field_70123_F || entity.field_70124_G || entity.func_233570_aj_();
        double[] before = components(motion.before), actual = components(delta), result = components(now);
        if (motion.gel == GelType.REPULSION) {
            Direction down = PropGravity.direction(entity);
            Vector3d up = Vector3d.func_237491_b_(down.func_176734_d().func_176730_m());
            double height = entity.func_213303_ch().func_72430_b(up);
            CompoundNBT data = entity.getPersistentData();
            if (!data.func_74764_b(APEX) || data.func_74762_e(AXIS) != down.func_176745_a()) {
                data.func_74780_a(APEX, height); data.func_74768_a(AXIS, down.func_176745_a());
            }
            double apex = Math.max(height, data.func_74769_h(APEX));
            data.func_74780_a(APEX, apex);
            GelSettings settings = GelHelper.at(entity.field_70170_p, entity.func_233580_cy_());
            boolean bounced = false;
            for (int axis = 0; axis < 3; axis++) {
                if (collision && Math.abs(before[axis]) > .025
                    && Math.abs(actual[axis]) + .01 < Math.abs(before[axis])) {
                    result[axis] = -Math.copySign(Math.max(Math.abs(before[axis]), LAUNCH)
                        * settings.reboundMultiplier(), before[axis]);
                    bounced = true;
                }
            }
            Vector3d velocity = new Vector3d(result[0], result[1], result[2]);
            boolean floor = down == Direction.DOWN ? entity.func_233570_aj_()
                : collision && delta.func_72430_b(up) > motion.before.func_72430_b(up) + .01;
            if (floor && motion.before.func_72430_b(up) <= .01) {
                double speed = Math.max(LAUNCH * settings.jumpMultiplier(), Math.max(launchSpeed(apex - height),
                    -motion.before.func_72430_b(up)) * settings.reboundMultiplier());
                velocity = velocity.func_178787_e(up.func_186678_a(speed - velocity.func_72430_b(up)));
                data.func_74780_a(APEX, height);
                bounced = true;
            }
            if (bounced) {
                entity.func_213317_d(velocity); entity.func_230245_c_(false); entity.field_70143_R = 0;
                entity.field_70160_al = true;
                entity.func_184185_a(SoundInit.REPULSION_GEL_BOUNCE.get(), 1, 1);
            }
        } else if (collision) {
            Vector3d up = Vector3d.func_237491_b_(PropGravity.direction(entity).func_176734_d().func_176730_m());
            double keep = motion.gel == GelType.FRICTIONLESS ? 1 : .995;
            double[] normal = components(up);
            for (int axis = 0; axis < 3; axis++) {
                // Preserve tangential momentum, never restore movement blocked by a wall.
                if (Math.abs(normal[axis]) < .5 && Math.abs(actual[axis]) + .005 >= Math.abs(before[axis])
                    && result[axis] * before[axis] >= 0 && Math.abs(result[axis]) < Math.abs(before[axis]) * keep)
                    result[axis] = before[axis] * keep;
            }
            entity.func_213317_d(new Vector3d(result[0], result[1], result[2]));
        }
    }

    public static void reset(Entity entity) {
        entity.getPersistentData().func_82580_o(APEX);
        entity.getPersistentData().func_82580_o(AXIS);
    }

    // Invert vanilla's 0.08 gravity / 0.98 vertical drag so the first hop rises five blocks.
    static double launchSpeed(double height) {
        double low = 0, high = Math.sqrt(Math.max(0, height) * .16) + Math.max(0, height) * .02 + .1;
        for (int i = 0; i < 24; i++) {
            double speed = (low + high) * .5, rise = 0;
            for (double v = speed; v > 0; v = (v - .08) * .98) rise += v;
            if (rise < height) low = speed; else high = speed;
        }
        return high;
    }
    private static double[] components(Vector3d value) { return new double[] {value.field_72450_a, value.field_72448_b, value.field_72449_c}; }
    public static final class Motion {
        final Vector3d start, before; final GelType gel;
        Motion(Entity entity, GelType gel) { start = entity.func_213303_ch(); before = entity.func_213322_ci(); this.gel = gel; }
    }
}
