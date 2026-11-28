package dev.sableprops;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.util.Hand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import org.lex.apertureprops.item.RedirectionCubeItem;
import org.lex.apertureprops.item.SchrodingerCubeItem;

public final class SculptureSpawning {
    private static final ThreadLocal<Placement> CURRENT = new ThreadLocal<>();
    private static final Quaternion UNROTATED = new Quaternion(0, 0, 0, 1);

    private SculptureSpawning() {}

    public static boolean handles(ItemStack stack) {
        Item item = stack.func_77973_b();
        if (AddonSupport.apertureProps() && ApertureItems.handles(item)) {
            return true;
        }
        return item instanceof SpawnEggItem;
    }

    static void use(ServerPlayerEntity player, Hand hand, Sculpture.Hit hit) {
        Placement previous = CURRENT.get();
        ItemStack stack = player.func_184586_b(hand);
        int count = stack.func_190916_E();
        Item item = stack.func_77973_b();
        EntityType<?> eggType = item instanceof SpawnEggItem ? ((SpawnEggItem) item).func_208076_b(stack.func_77978_p()) : null;
        CURRENT.set(new Placement(hit, eggType));
        try {
            stack.func_196084_a(new ItemUseContext(player, hand, hit));
        } finally {
            if (player.field_71075_bZ.field_75098_d) {
                stack.func_190920_e(count);
            }
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    private static final class ApertureItems {
        static boolean handles(Item item) {
            return item instanceof RedirectionCubeItem || item instanceof SchrodingerCubeItem;
        }
    }

    static void placeProp(EntityJoinWorldEvent event) {
        Placement placement = CURRENT.get();
        Entity entity = event.getEntity();
        if (placement == null || event.getWorld() != placement.hit.tile.func_145831_w()
            || placement.eggType != null && entity.func_200600_R() != placement.eggType) {
            return;
        }
        boolean physicsProp = PhysicsProps.supports(entity);
        if (!physicsProp && (placement.eggType == null || placement.first != null)) {
            return;
        }
        Vector3d normal = placement.hit.tile.normal(placement.hit.side).func_72432_b();
        Vector3d original = entity.func_213303_ch();
        if (placement.first == null) {
            placement.first = original;
        }
        Vector3d difference = original.func_178788_d(placement.first);
        Vector3d lateral = difference.func_178788_d(normal.func_186678_a(Math.min(0, difference.func_72430_b(normal))));
        Vector3d point = placement.hit.func_216347_e().func_178787_e(lateral);
        Vector3d feet;
        if (physicsProp) {
            Quaternion rotation = Rotations.upright(entity.field_70177_z);
            feet = outsideFace(point, normal, PropGeometry.localBox(entity), rotation)
                .func_72441_c(0, -entity.func_213302_cg() * .5, 0);
        } else {
            // Vanilla entity bounds are axis-aligned and relative to the feet.
            AxisAlignedBB local = entity.func_174813_aQ().func_191194_a(original.func_216371_e());
            feet = outsideFace(point, normal, local, UNROTATED);
        }
        entity.func_70012_b(feet.field_72450_a, feet.field_72448_b, feet.field_72449_c, entity.field_70177_z, entity.field_70125_A);
    }

    static Vector3d outsideFace(Vector3d point, Vector3d normal, AxisAlignedBB local, Quaternion rotation) {
        return point.func_178787_e(normal.func_186678_a(outerDistance(local, rotation, normal) + .018));
    }

    static double outerDistance(AxisAlignedBB box, Quaternion rotation, Vector3d outward) {
        Quaternion inverse = new Quaternion(rotation);
        inverse.func_195892_e();
        Vector3d normal = PropGeometry.rotate(inverse, outward);
        return -(normal.field_72450_a * (normal.field_72450_a < 0 ? box.field_72336_d : box.field_72340_a)
            + normal.field_72448_b * (normal.field_72448_b < 0 ? box.field_72337_e : box.field_72338_b)
            + normal.field_72449_c * (normal.field_72449_c < 0 ? box.field_72334_f : box.field_72339_c));
    }

    private static final class Placement {
        final Sculpture.Hit hit;
        final EntityType<?> eggType;
        Vector3d first;

        Placement(Sculpture.Hit hit, EntityType<?> eggType) {
            this.hit = hit;
            this.eggType = eggType;
        }
    }
}
