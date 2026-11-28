package dev.sableprops;

import java.lang.reflect.Field;
import java.util.Deque;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Pose;
import net.minecraft.entity.player.PlayerEntity;

/** Restores Glacier's context depth after the complete, transformed pose query. */
public final class GlacierPoseScopes {
    private static final ThreadLocal<?> ACTIVE = active();
    private GlacierPoseScopes() {}

    private static ThreadLocal<?> active() {
        try {
            Field field = Class.forName("net.glacier.common.OrbitRiderPoseCollisionContext").getDeclaredField("ACTIVE");
            field.setAccessible(true);
            return (ThreadLocal<?>) field.get(null);
        } catch (ClassNotFoundException absent) { return null; }
        catch (ReflectiveOperationException | RuntimeException incompatible) {
            org.apache.logging.log4j.LogManager.getLogger("SableProps").warn("Cannot enable Glacier pose-scope cleanup", incompatible);
            return null;
        }
    }

    public static Snapshot begin(Entity entity, Pose pose) {
        if (ACTIVE == null || !(entity instanceof PlayerEntity) || pose != Pose.STANDING && pose != Pose.CROUCHING)
            return null;
        Object value = ACTIVE.get();
        return new Snapshot(value instanceof Deque ? ((Deque<?>) value).size() : 0);
    }

    public static void close(Snapshot snapshot) {
        if (snapshot == null || ACTIVE == null) return;
        Object value = ACTIVE.get();
        if (!(value instanceof Deque)) return;
        Deque<?> stack = (Deque<?>) value;
        while (stack.size() > snapshot.depth) stack.pop();
        if (stack.isEmpty()) ACTIVE.remove();
    }

    public static final class Snapshot {
        private final int depth;
        private Snapshot(int depth) { this.depth = depth; }
    }
}
