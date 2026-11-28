package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

/** Native geometry from Additions' public bridge basis, including shortened/ghost segments. */
final class HardLightBridges {
    private static final Class<?> TYPE = type();
    private static final Method AXES = method("getAxes"), CENTER = method("getPlateCenter"),
        WIDTH = method("getHalfWidth"), LENGTH = method("getHalfLength"), GHOST = method("isGhost");
    private HardLightBridges() {}
    static boolean available() { return TYPE != null; }
    static boolean supports(Entity entity) { return TYPE != null && TYPE.isInstance(entity) && entity.func_70089_S(); }
    static PanelFrame frame(Entity entity) {
        if (!supports(entity)) return null;
        try {
            if ((Boolean) GHOST.invoke(entity)) return null;
            Vector3d[] axes = (Vector3d[]) AXES.invoke(entity);
            Vector3d center = (Vector3d) CENTER.invoke(entity);
            double width = ((Number) WIDTH.invoke(entity)).doubleValue(), length = ((Number) LENGTH.invoke(entity)).doubleValue();
            if (length <= .0001) return null;
            return new PanelFrame(center, Rotations.fromAxes(axes[1], axes[2], axes[0]),
                new AxisAlignedBB(-width, -.005, -length, width, .005, length));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read Additions bridge geometry", error); }
    }
    private static Class<?> type() {
        try { return Class.forName("ua.axolotl.portalmodadditions.sorted.hardlightbridge.Hard_lightent"); }
        catch (ClassNotFoundException absent) { return null; }
    }
    private static Method method(String name) {
        if (TYPE == null) return null;
        try { return TYPE.getMethod(name); }
        catch (NoSuchMethodException missing) { throw new IllegalStateException("Unsupported Additions bridge API", missing); }
    }
}
