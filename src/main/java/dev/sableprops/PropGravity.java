package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Direction;

public final class PropGravity {
    private PropGravity() {}

    public interface Directed {
        Direction sableprops$gravityDirection();
    }

    static boolean stuck(LivingEntity entity) {
        return entity.getPersistentData().func_74767_n("moregels:cube_stuck") && AddonSupport.loaded("moregels");
    }

    public static Direction direction(Entity entity) {
        Direction down = entity instanceof LivingEntity && AddonSupport.loaded("moregels")
            ? MoreGels.direction((LivingEntity) entity) : Direction.DOWN;
        down=GlacierPhysics.direction(entity,down);
        return down == Direction.DOWN && entity instanceof Directed
            ? ((Directed) entity).sableprops$gravityDirection() : down;
    }

    static void apply(NativeSpace.Body body, LivingEntity entity, boolean suspended, boolean stuck) {
        Direction direction = Direction.DOWN;
        float strength = 1;
        boolean weightless = entity.func_189652_ae();
        boolean moreGels = AddonSupport.loaded("moregels");
        if (moreGels) {
            direction = MoreGels.direction(entity);
            strength = MoreGels.strength(entity);
            weightless &= direction == Direction.DOWN;
        }
        if (entity instanceof Directed && direction == Direction.DOWN && !stuck) {
            direction = ((Directed) entity).sableprops$gravityDirection();
            weightless = false;
        }
        direction=GlacierPhysics.direction(entity,direction);
        strength=GlacierPhysics.strength(entity,strength);
        float medium = entity.func_70090_H() ? .22f : 1;
        body.gravity(direction, suspended || weightless || stuck ? 0 : strength * medium);
        if (stuck && !suspended) {
            body.stopForAdhesion();
        }
    }

    private static final class MoreGels {
        private static final Method DIRECTION = method("net.moregels.common.gravity.Gravity", "direction");
        private static final Method STRENGTH = method("net.moregels.common.gravity.Gravity", "strength");

        static Direction direction(LivingEntity entity) {
            return (Direction) call(DIRECTION, entity, Direction.DOWN);
        }

        static float strength(LivingEntity entity) {
            float value = ((Number) call(STRENGTH, entity, 1)).floatValue();
            return Float.isFinite(value) ? Math.max(0, value) : 1;
        }

        private static Method method(String owner, String name) {
            try {
                return Class.forName(owner).getMethod(name, LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return null;
            }
        }

        private static Object call(Method method, LivingEntity entity, Object fallback) {
            if (method != null) {
                try {
                    return method.invoke(null, entity);
                } catch (ReflectiveOperationException | LinkageError unavailable) {
                    return fallback;
                }
            }
            return fallback;
        }
    }
}
