package dev.sableprops;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.cube.Cube;

public final class PhysicsProps {
    static final ResourceLocation CHAIR = new ResourceLocation("portalmod_mod", "chair");
    private static final ResourceLocation ORBIT_CUBE = new ResourceLocation("glacier", "orbit_cube");
    private static final Set<ResourceLocation> TYPES = ConcurrentHashMap.newKeySet();

    static {
        register("portalmod", "storage_cube", "companion_cube", "vintage_cube", "gabe", "turret");
        register("apertureprops", "redirection_cube", "schrodinger_cube");
        register("portalmodbetterstuff", "cube", "dirty_storage_cube", "dirty_companion_cube",
            "dirty_reflection_cube", "radio");
        register("portalmod_mod", "camera_prop", "bomb_turret");
        register("portalmodadditions", "core", "core_variant2", "radio");
        register("portalmodadditions", "defective_turret");
        register("glacier", "grind_turret", "incendiary_turret");
        register(CHAIR);
    }

    private PhysicsProps() {}

    /** Register a PortalMod TestElementEntity type by its registry ID on both sides during setup. */
    public static void register(ResourceLocation id) {
        TYPES.add(id);
    }

    public static Set<ResourceLocation> registeredTypes() {
        return Collections.unmodifiableSet(new HashSet<>(TYPES));
    }

    public static boolean supports(Entity entity) {
        return coatable(entity) && ModSettings.physics(entity.field_70170_p);
    }

    /** Prop identity is independent of the optional rigid-body simulation. */
    public static boolean coatable(Entity entity) {
        if (!(entity instanceof TestElementEntity)) {
            return false;
        }
        ResourceLocation id = entity.func_200600_R().getRegistryName();
        return !ORBIT_CUBE.equals(id) && (entity instanceof Cube || id != null && TYPES.contains(id));
    }

    public static boolean inTube(Entity entity) {
        return entity.getPersistentData().func_74767_n("PortalmodVacuumTube");
    }

    public static boolean active(Entity entity) {
        return ModSettings.physics(entity.field_70170_p) && entity instanceof PropAccess && ((PropAccess) entity).sableprops$active() && !inTube(entity);
    }

    public static boolean standsOn(AxisAlignedBB rider, AxisAlignedBB support) {
        double feet = rider.field_72338_b;
        return feet >= support.field_72337_e - 0.14 && feet <= support.field_72337_e + 0.22
            && rider.field_72336_d > support.field_72340_a && rider.field_72340_a < support.field_72336_d
            && rider.field_72334_f > support.field_72339_c && rider.field_72339_c < support.field_72334_f;
    }

    static Vector3d supportJolt(AxisAlignedBB prop, AxisAlignedBB support, Vector3d displacement) {
        if (!standsOn(prop, support) || Math.abs(prop.field_72338_b - support.field_72337_e) > .075) {
            return Vector3d.field_186680_a;
        }
        Vector3d horizontal = new Vector3d(displacement.field_72450_a, 0, displacement.field_72449_c);
        double distance = horizontal.func_72433_c();
        if (distance > .8) {
            return Vector3d.field_186680_a;
        }
        // Approximate the curved top of a living entity without changing its side collision.
        Vector3d offset = prop.func_189972_c().func_178788_d(support.func_189972_c());
        Vector3d outward = new Vector3d(offset.field_72450_a, 0, offset.field_72449_c);
        double overhang = outward.func_72433_c();
        Vector3d slope = overhang > .04 ? outward.func_186678_a(Math.min((overhang - .04) * 2, .32) / overhang)
            : Vector3d.field_186680_a;
        return distance >= .01 ? slope.func_178787_e(horizontal.func_186678_a(Math.min(distance * 7, 1.6) / distance)) : slope;
    }

    private static void register(String namespace, String... paths) {
        for (String path : paths) {
            register(new ResourceLocation(namespace, path));
        }
    }
}
