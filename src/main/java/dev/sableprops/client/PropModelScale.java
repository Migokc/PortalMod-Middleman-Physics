package dev.sableprops.client;

import java.lang.reflect.Method;
import net.minecraft.entity.Entity;

final class PropModelScale {
    private static final Method WIDTH = method("getModelWidthScale");
    private static final Method HEIGHT = method("getModelHeightScale");
    private static final Method BOX_HEIGHT = method("getBoundingBoxHeightScale");
    private PropModelScale() {}

    static float width(Entity entity, float partial) { return read(WIDTH, entity, partial); }
    static float height(Entity entity, float partial) { return read(HEIGHT, entity, partial); }
    static float boxHeight(Entity entity) { return read(BOX_HEIGHT, entity, 1); }
    private static Method method(String name) {
        try { return Class.forName("virtuoel.pehkui.util.ScaleUtils").getMethod(name, Entity.class, float.class); }
        catch (ClassNotFoundException | NoSuchMethodException missing) { return null; }
    }
    private static float read(Method method, Entity entity, float partial) {
        if (method == null) return 1;
        try {
            float value = ((Number) method.invoke(null, entity, partial)).floatValue();
            return Float.isFinite(value) && value > 1e-6f ? value : 1;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read Pehkui model scale", error); }
    }
}
