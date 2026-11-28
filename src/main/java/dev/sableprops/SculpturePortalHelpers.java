package dev.sableprops;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.core.math.Vec3;
import org.lex.apertureprops.entity.PortalPlacementHelperEntity;
import org.lex.apertureprops.item.PortalPlacementHelperItem;
import org.lex.apertureprops.slant.SlopePortals;
import org.lex.apertureprops.util.PortalPlacementHelperSupport;

/** Keeps ApertureProps helpers mounted in Sculpture coordinates. */
public final class SculpturePortalHelpers {
    public interface Mount {
        CompoundNBT sableprops$helperMount();
        void sableprops$helperMount(CompoundNBT mount);
    }

    private SculpturePortalHelpers() {}

    static boolean handles(ItemStack stack) {
        return stack.func_77973_b() instanceof PortalPlacementHelperItem;
    }

    static void place(ServerPlayerEntity player, Hand hand, Sculpture.Hit hit) {
        PortalPlacementHelperEntity helper = new PortalPlacementHelperEntity(player.field_70170_p);
        CompoundNBT mount = new CompoundNBT();
        mount.func_74768_a("Side", hit.side.func_176745_a());
        Vector3d local = hit.tile.frame().localPoint(hit.func_216347_e());
        AxisAlignedBB box = hit.tile.frame().localBox;
        mount.func_74780_a("U", (local.field_72450_a - box.field_72340_a) / box.func_216364_b());
        mount.func_74780_a("V", (local.field_72448_b - box.field_72338_b) / box.func_216360_c());
        mount.func_74780_a("W", (local.field_72449_c - box.field_72339_c) / box.func_216362_d());
        ((Mount) helper).sableprops$helperMount(mount);
        helper.initAt(hit.tile.func_174877_v(), new Vec3(hit.func_216347_e()), new Vec3(hit.worldNormal()));
        Vector3d position = hit.func_216347_e().func_178787_e(hit.worldNormal().func_186678_a(.01));
        helper.func_70107_b(position.field_72450_a, position.field_72448_b, position.field_72449_c);
        if (player.field_70170_p.func_217376_c(helper) && !player.field_71075_bZ.field_75098_d) {
            player.func_184586_b(hand).func_190918_g(1);
        }
    }

    static BlockRayTraceResult snap(World world, Vector3d from, BlockRayTraceResult hit) {
        return PortalPlacementHelperSupport.snap(world, from, hit, java.util.Collections.emptyList());
    }

    public static SlopePortals.Surface surface(World world, BlockPos anchor, CompoundNBT mount) {
        if (!mount.func_74764_b("Side") || !(Sculpture.at(world, anchor) instanceof Sculpture.Tile)) {
            return null;
        }
        Sculpture.Tile tile = (Sculpture.Tile) Sculpture.at(world, anchor);
        PanelFrame frame = tile.frame();
        AxisAlignedBB box = frame.localBox;
        Direction side = Direction.func_82600_a(mount.func_74762_e("Side"));
        Vector3d local = new Vector3d(box.field_72340_a + box.func_216364_b() * mount.func_74769_h("U"),
            box.field_72338_b + box.func_216360_c() * mount.func_74769_h("V"),
            box.field_72339_c + box.func_216362_d() * mount.func_74769_h("W"));
        Vector3d normal = tile.normal(side);
        Vector3d up = PropGeometry.rotate(frame.rotation, side.func_176740_k() == Direction.Axis.Y
            ? new Vector3d(0, 0, 1) : new Vector3d(0, 1, 0));
        Vector3d right = up.func_72431_c(normal);
        Vector3d point = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, local));
        double halfWidth = (side.func_176740_k() == Direction.Axis.X ? box.func_216362_d() : box.func_216364_b()) * .5;
        double halfHeight = (side.func_176740_k() == Direction.Axis.Y ? box.func_216362_d() : box.func_216360_c()) * .5;
        return new SlopePortals.Surface(new Vec3(normal), new Vec3(up), new Vec3(right), new Vec3(point), halfWidth, halfHeight);
    }
}
