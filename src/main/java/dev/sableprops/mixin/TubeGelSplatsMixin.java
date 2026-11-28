package dev.sableprops.mixin;

import dev.sableprops.GelType;
import dev.sableprops.PanelGel;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropGeometry;
import dev.sableprops.PropPose;
import dev.sableprops.TubeGelWorld;
import java.util.ArrayList;
import java.util.List;
import net.mcreator.portalmodmod.block.TubeGel.Colour;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.block.Block;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.sorted.turret.TurretEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.TubeGelSplats", remap = false)
abstract class TubeGelSplatsMixin {
    @Unique private static final ThreadLocal<Boolean> SABLEPROPS_PAINTED_PANEL = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Boolean> SABLEPROPS_WASHED_PANEL = new ThreadLocal<>();
    @Shadow
    private static List<int[]> coats(World world, BlockPos hit, Direction face, boolean avoidPortals) {
        throw new AssertionError();
    }

    @Inject(method = "wash", at = @At("RETURN"), cancellable = true)
    private static void sableprops$reportPanelWash(World world, BlockPos hit, Direction face, CallbackInfoReturnable<Boolean> info) {
        boolean washed = Boolean.TRUE.equals(SABLEPROPS_WASHED_PANEL.get());
        SABLEPROPS_WASHED_PANEL.remove();
        if (washed && !info.getReturnValue()) {
            world.func_184133_a(null, hit.func_177972_a(face), SoundEvents.field_187547_bF, SoundCategory.BLOCKS, .4f, 1.4f);
            info.setReturnValue(true);
        }
    }

    @Redirect(method = "wash", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/TubeGelSplats;coats(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/Direction;Z)Ljava/util/List;"))
    private static List<int[]> sableprops$washPanelsInSplash(World world, BlockPos hit, Direction face, boolean avoidPortals) {
        PanelGel.Hit impact = TubeGelWorld.PANEL_IMPACT.get();
        if (impact == null) {
            impact = PanelGel.atSplashFace(world, hit, face);
        }
        boolean washed = PanelGel.splashLinked(world, impact, null) || impact != null && PanelGel.washFromTube(world, impact);
        List<int[]> coats = coats(world, hit, face, avoidPortals);
        for (int[] coat : coats) {
            Direction side = Direction.func_82600_a(coat[3]);
            BlockPos support = new BlockPos(coat[0], coat[1], coat[2]).func_177972_a(side);
            PanelGel.Hit nearby = PanelGel.atSplashFace(world, support, side.func_176734_d());
            if (nearby != null) {
                washed |= PanelGel.washFromTube(world, nearby);
            }
        }
        SABLEPROPS_WASHED_PANEL.set(washed);
        return coats;
    }

    @Inject(method = "splat", at = @At("RETURN"), cancellable = true)
    private static void sableprops$reportPanelCoating(World world, BlockPos hit, Direction face, Colour colour,
        CallbackInfoReturnable<Boolean> info) {
        boolean painted = Boolean.TRUE.equals(SABLEPROPS_PAINTED_PANEL.get());
        SABLEPROPS_PAINTED_PANEL.remove();
        if (painted && !info.getReturnValue()) {
            info.setReturnValue(true);
        }
    }

    @Redirect(method = "splat", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/TubeGelSplats;coats(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/Direction;Z)Ljava/util/List;"))
    private static List<int[]> sableprops$coatTurretsInSplash(World world, BlockPos hit, Direction face, boolean avoidPortals,
        World originalWorld, BlockPos originalHit, Direction originalFace, Colour colour) {
        List<int[]> coats = new ArrayList<>(coats(world, hit, face, avoidPortals));
        Block material = TubeGelBlockAccess.sableprops$blockFor(colour);
        PanelGel.Hit impact = TubeGelWorld.PANEL_IMPACT.get();
        List<int[]> footprintCoats = new ArrayList<>(coats);
        PanelGel.Hit target = impact != null ? impact : PanelGel.atSplashFace(world, hit, face);
        if (target != null && material != null
            && (PanelGel.splashLinked(world, target, material) || PanelGel.change(world, target, material))) {
            SABLEPROPS_PAINTED_PANEL.set(true);
        }
        coats.removeIf(coat -> {
            Direction side = Direction.func_82600_a(coat[3]);
            BlockPos support = new BlockPos(coat[0], coat[1], coat[2]).func_177972_a(side);
            if (target != null && target.isLinked() && hit.equals(support) && face == side.func_176734_d()) {
                return true;
            }
            PanelGel.Hit panel = PanelGel.atSplashFace(world, support, side.func_176734_d());
            if (panel == null && !PanelGel.ownsSplashFace(world, support, side.func_176734_d())) {
                return false;
            }
            if (panel != null && material != null && PanelGel.change(world, panel, material)) {
                SABLEPROPS_PAINTED_PANEL.set(true);
            }
            return true;
        });
        GelType gel = colour == Colour.PROPULSION ? GelType.PROPULSION
            : colour == Colour.REPULSION ? GelType.REPULSION : GelType.NONE;
        if (world.field_72995_K || gel == GelType.NONE) {
            return coats;
        }
        List<AxisAlignedBB> footprint = new ArrayList<>(coats.size());
        AxisAlignedBB area = new AxisAlignedBB(hit);
        if (Boolean.TRUE.equals(SABLEPROPS_PAINTED_PANEL.get())) {
            footprint.add(area.func_191194_a(Vector3d.func_237491_b_(face.func_176730_m())));
            area = area.func_111270_a(footprint.get(0));
        }
        for (int[] coat : footprintCoats) {
            AxisAlignedBB cell = new AxisAlignedBB(new BlockPos(coat[0], coat[1], coat[2]));
            footprint.add(cell);
            area = area.func_111270_a(cell);
        }
        for (TurretEntity turret : world.func_175647_a(TurretEntity.class, area.func_186662_g(1.5),
            entity -> PhysicsProps.active(entity) && entity.func_70089_S() && !entity.isFizzling())) {
            PropAccess access = (PropAccess) turret;
            PropPose pose = access.sableprops$renderPose(1);
            if (pose != null) {
                Vector3d pivot = PropGeometry.pivot(turret, pose);
                AxisAlignedBB box = PropGeometry.localBox(turret);
                if (footprint.stream().anyMatch(cell -> PropGeometry.overlaps(box, pivot, pose.rotation, cell))) {
                    access.sableprops$applyGel(gel, colour.rgb);
                }
            }
        }
        return coats;
    }
}
