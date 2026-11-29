package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalEntity;

/** Optional access to More Gels metal-gel traits (attraction/deflection). */
public final class MoreGelsMetal {
    // Shared with MoreGelsMetalForceMixin: simulated props need the stronger
    // pull or a gel block can't pin a body against gravity.
    public static final double PULL_SCALE = 3.0;

    private static final Method IS_METAL = method("isMetalGel");
    private static final Method ATTRACTS = method("attractsMetal");
    private static final Method GEL_STATE = gelState();
    private static final Method CONTEXT_ENTITY = contextEntityMethod();

    private MoreGelsMetal() {
    }

    public static LivingEntity contextEntity(Object context) {
        try {
            return CONTEXT_ENTITY == null ? null : (LivingEntity) CONTEXT_ENTITY.invoke(context);
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            return null;
        }
    }

    private static Method contextEntityMethod() {
        try {
            return Class.forName("net.moregels.api.GelContext").getMethod("entity");
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    /** The native signature changed in 1.3.5; missing optional targets must not abort loading. */
    public static Vector3d nativePull(LivingEntity entity, World world, Vector3d center,
        AxisAlignedBB box, PortalEntity beyond) {
        try {
            if (NativePull.CURRENT != null) return (Vector3d) NativePull.CURRENT.invoke(null, world, center, box, beyond);
            if (NativePull.PREVIOUS != null) return (Vector3d) NativePull.PREVIOUS.invoke(null, entity, box);
            throw new IllegalStateException("More Gels magnetic force entry point is unavailable");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("More Gels magnetic force failed", failure);
        }
    }

    private static final class NativePull {
        static final Method CURRENT = find(World.class, Vector3d.class, AxisAlignedBB.class, PortalEntity.class);
        static final Method PREVIOUS = find(LivingEntity.class, AxisAlignedBB.class);
        private static Method find(Class<?>... parameters) {
            try {
                Method method = Class.forName("net.moregels.common.MetalForceHandler").getDeclaredMethod("pullOn", parameters);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return null;
            }
        }
    }

    public static boolean available() {
        return AddonSupport.loaded("moregels") && IS_METAL != null;
    }

    public static boolean isMetalGel(Block block) {
        return call(IS_METAL, block.func_176223_P());
    }

    public static boolean attractsMetal(Block block) {
        return call(ATTRACTS, block.func_176223_P());
    }

    public static boolean isMetalGel(BlockState state) {
        return call(IS_METAL, state);
    }

    public static boolean attractsMetal(BlockState state) {
        return call(ATTRACTS, state);
    }

    /** GelLook.state(): gel state at a cell, or null when unavailable. */
    public static BlockState state(IBlockReader world, BlockPos pos) {
        try {
            return GEL_STATE == null ? null : (BlockState) GEL_STATE.invoke(null, world, pos);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }

    private static boolean call(Method method, BlockState state) {
        try {
            return method != null && (Boolean) method.invoke(null, state);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return false;
        }
    }

    private static Method method(String name) {
        try {
            Method method = Class.forName("net.moregels.common.GelTraits").getMethod(name, BlockState.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException missing) {
            return null;
        }
    }

    private static Method gelState() {
        try {
            Method method = Class.forName("net.moregels.common.gelentity.GelLook")
                .getMethod("state", IBlockReader.class, BlockPos.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException missing) {
            return null;
        }
    }
}
