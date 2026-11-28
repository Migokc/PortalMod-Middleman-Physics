package dev.sableprops;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.entities.Fizzleable;

/** Delegates field policy to the installed Glacier version, including combination modes. */
public final class GlacierFields {
    private static final Map<Class<?>, Method> FIELD_SHAPES = new HashMap<>();
    private static final Map<Class<?>, Boolean> CUSTOM_SCANS = new HashMap<>();
    private static final Method REFLECT = laserMethod("shouldLaserReflect");
    private static final Method SOLID = laserMethod("shouldLaserForceSolid");
    private static final Method PASS = laserMethod("shouldLaserPassThrough");

    private GlacierFields() {}

    public static boolean isField(BlockState state) {
        ResourceLocation id = state.func_177230_c().getRegistryName();
        return id != null && "glacier".equals(id.func_110624_b())
            && state.func_177230_c().getClass().getSimpleName().endsWith("FieldBlock");
    }

    static VoxelShape physicsShape(World world, BlockPos pos, BlockState state, Entity prop) {
        // Cached shapes were built without a World/entity: barriers disappear,
        // while laser-only fields become incorrectly solid to physics props.
        return state.func_177230_c().func_220071_b(state, world, pos, ISelectionContext.func_216374_a(prop));
    }

    public static boolean reflects(BlockState state) { return policy(REFLECT, state); }
    public static boolean blocksLaser(World world, BlockPos pos, BlockState state) {
        // Match Glacier's reflection/forced-solid/pass-through precedence.
        return reflects(state) || absorbs(state) || !policy(PASS, state)
            && !state.func_196952_d(world, pos).func_197766_b();
    }
    public static boolean absorbs(BlockState state) {
        // The dedicated field blocks beams through its null-entity collision
        // shape; shouldLaserForceSolid only covers combination/config overrides.
        ResourceLocation id = state.func_177230_c().getRegistryName();
        return policy(SOLID, state) || new ResourceLocation("glacier", "light_disruption_field_field").equals(id);
    }

    static void customFizzlerScan(TestElementEntity entity) {
        boolean custom = CUSTOM_SCANS.computeIfAbsent(entity.getClass(), type -> {
            try {
                Class<?> owner = type.getMethod("checkForFizzlers", Entity.class).getDeclaringClass();
                return owner != TestElementEntity.class && owner != Fizzleable.class;
            }
            catch (NoSuchMethodException absent) { return false; }
        });
        // Fizzle-proof/copy cubes implement their exemptions and dedicated-field
        // scan here instead of relying on the base onTouchingFizzler callback.
        if (custom) entity.checkForFizzlers(entity);
    }

    public static BlockRayTraceResult clipLaser(World world, Vector3d from, Vector3d to, BlockRayTraceResult existing) {
        if (REFLECT == null && SOLID == null) return existing;
        double limit = existing.func_216346_c() == RayTraceResult.Type.BLOCK
            ? from.func_72436_e(existing.func_216347_e()) : Double.POSITIVE_INFINITY;
        RayTraceContext ray = new RayTraceContext(from, to, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null);
        BlockRayTraceResult field = IBlockReader.func_217300_a(ray, (context, pos) -> {
            BlockState state = world.func_180495_p(pos);
            if (!isField(state) || !reflects(state) && !absorbs(state)) return null;
            VoxelShape shape = state.func_177230_c().func_220071_b(state, world, pos, ISelectionContext.func_216377_a());
            if (shape.func_197766_b()) shape = fieldShape(state);
            BlockRayTraceResult hit = shape.func_212433_a(from, to, pos);
            return hit != null && from.func_72436_e(hit.func_216347_e()) <= limit + 1e-9 ? hit : null;
        }, context -> null);
        return field == null ? existing : field;
    }

    static VoxelShape fieldShape(BlockState state) {
        Class<?> type = state.func_177230_c().getClass();
        Method method;
        synchronized (FIELD_SHAPES) {
            if (!FIELD_SHAPES.containsKey(type)) {
                try { FIELD_SHAPES.put(type, type.getMethod("getFieldShape", BlockState.class)); }
                catch (NoSuchMethodException absent) { FIELD_SHAPES.put(type, null); }
            }
            method = FIELD_SHAPES.get(type);
        }
        if (method != null) {
            try { return (VoxelShape) method.invoke(state.func_177230_c(), state); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read Glacier field geometry", error); }
        }
        return VoxelShapes.func_197880_a();
    }

    private static Method laserMethod(String name) {
        try {
            Method method = Class.forName("net.glacier.common.sorted.laser.LaserEmitterTileEntity").getDeclaredMethod(name, BlockState.class);
            method.setAccessible(true);
            return method;
        } catch (ClassNotFoundException | NoSuchMethodException absent) { return null; }
    }

    private static boolean policy(Method method, BlockState state) {
        if (method == null) return false;
        try { return (Boolean) method.invoke(null, state); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read Glacier laser policy", error); }
    }
}
