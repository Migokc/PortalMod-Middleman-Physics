package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.entity.Entity;

/** The same live per-entity step allowance used by vanilla, including optional scaling. */
final class SculptureStepHeight {
    private static final Method SCALE = scaleMethod();

    private SculptureStepHeight() {}

    static double of(Entity entity) {
        double height = Math.max(0, entity.field_70138_W);
        if (SCALE != null) {
            try {
                double scale = ((Number) SCALE.invoke(null, entity, 1f)).doubleValue();
                if (Double.isFinite(scale) && scale >= 0) {
                    height *= scale;
                }
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Pehkui is optional; the live vanilla allowance is still valid.
            }
        }
        return height;
    }

    private static Method scaleMethod() {
        try {
            return Class.forName("virtuoel.pehkui.util.ScaleUtils").getMethod("getStepHeightScale", Entity.class, float.class);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }
}
