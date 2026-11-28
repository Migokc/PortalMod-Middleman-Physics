package dev.sableprops.mixin;

import dev.sableprops.GlacierLaser;
import dev.sableprops.PropPose;
import dev.sableprops.Sculpture;
import java.util.Optional;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.glacier.common.sorted.laser.LaserEmitterTileEntity", remap = false)
abstract class GlacierLaserEmitterMixin {
    // Glacier's laser model space only tracks yaw, so pitched props get
    // wrong clips, reflections and output points. Simulated props use the
    // physics pose instead.
    @Inject(method = "clipCubeVisualModel", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$clipPhysicsModel(Entity entity, Vector3d start, Vector3d end,
        CallbackInfoReturnable<Optional<Vector3d>> info) {
        PropPose pose = GlacierLaser.pose(entity);
        if (pose != null) {
            info.setReturnValue(GlacierLaser.clip(entity, start, end));
        }
    }

    @Inject(method = "getRedirectionLaserDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$physicsDirection(Entity entity, CallbackInfoReturnable<Vector3d> info) {
        PropPose pose = GlacierLaser.pose(entity);
        if (pose != null) {
            info.setReturnValue(GlacierLaser.physicsFront(entity, pose));
        }
    }

    @Inject(method = "getRedirectionLaserOutput", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$physicsOutput(Entity entity, Vector3d direction,
        CallbackInfoReturnable<Vector3d> info) {
        PropPose pose = GlacierLaser.pose(entity);
        if (pose != null) {
            info.setReturnValue(GlacierLaser.surface(pose, entity, direction));
        }
    }

    // Reflection-gel-coated props enter the reflective path through the
    // isReflectiveGlassCubeLaserEntity gate; simulated props get the
    // physics-pose reflection instead of Glacier's yaw-only model space.
    @Inject(method = "isReflectiveGlassCubeLaserEntity", at = @At("RETURN"), cancellable = true, require = 0)
    private static void sableprops$coatedReflectiveEntity(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (!Boolean.TRUE.equals(info.getReturnValue()) && GlacierLaser.isCoatedReflector(entity)) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "getReflectiveGlassCubeDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$reflectiveDirection(Entity entity, Vector3d incoming, Vector3d hit,
        CallbackInfoReturnable<Vector3d> info) {
        PropPose pose = GlacierLaser.pose(entity);
        if (pose != null && incoming != null && hit != null) {
            info.setReturnValue(GlacierLaser.reflect(pose, entity, incoming, hit));
        } else if (GlacierLaser.isCoatedReflector(entity)) {
            info.setReturnValue(GlacierLaser.direction(entity, incoming, hit));
        }
    }

    @Inject(method = "getReflectiveGlassCubeOutput", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$reflectiveOutput(Entity entity, Vector3d direction, Vector3d hit,
        CallbackInfoReturnable<Vector3d> info) {
        PropPose pose = GlacierLaser.pose(entity);
        if (pose == null && !GlacierLaser.isCoatedReflector(entity)) {
            return;
        }
        Vector3d out = GlacierLaser.output(entity, direction, hit);
        info.setReturnValue(out == null ? hit : out);
    }

    @Inject(method = "shouldLaserForceSolid", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$sculptureIsSolid(BlockState state, CallbackInfoReturnable<Boolean> info) {
        if (state.func_177230_c() instanceof Sculpture) {
            info.setReturnValue(true);
        }
    }

    @Shadow
    private static boolean shouldLaserReflect(BlockState state) {
        throw new AssertionError();
    }

    @Shadow
    private static Vector3d reflectDirection(Vector3d direction, Direction face) {
        throw new AssertionError();
    }

    @Redirect(method = "rebuildBeamPath", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"),
        require = 0)
    private BlockRayTraceResult sableprops$beamHitsSculptures(World world, RayTraceContext context) {
        BlockRayTraceResult hit = Sculpture.mergeRaycastHit(world, context, world.func_217299_a(context), candidate ->
            GlacierLaser.sculptureReflects(candidate) || dev.sableprops.GlacierFields.blocksLaser(
                world, candidate.func_216350_a(), candidate.tile.displayMaterial(candidate.square)));
        GlacierLaser.noteSculptureHit(hit);
        if (hit instanceof Sculpture.Hit) {
            GlacierLaser.debugRare("glacier beam got sculpture hit " + hit.func_216347_e());
        }
        return hit;
    }

    @Redirect(method = "rebuildBeamPath", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;shouldLaserReflect(Lnet/minecraft/block/BlockState;)Z"),
        require = 0)
    private boolean sableprops$beamReflectsSculptureGel(BlockState state) {
        return shouldLaserReflect(state) || GlacierLaser.sculptureHitReflects(state);
    }

    // Sculpture squares carry exact world normals; cardinal faces would bounce
    // the beam into the body on rotated sculptures.
    @Redirect(method = "rebuildBeamPath", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;reflectDirection(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/Direction;)Lnet/minecraft/util/math/vector/Vector3d;"),
        require = 0)
    private Vector3d sableprops$beamReflectsOffSurface(Vector3d direction, Direction face) {
        Vector3d reflected = GlacierLaser.sculptureReflection(direction);
        return reflected != null ? reflected : reflectDirection(direction, face);
    }

    @Redirect(method = "traceSchrodingerOutputRay", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"),
        require = 0)
    private static BlockRayTraceResult sableprops$schrodingerHitsSculptures(World world, RayTraceContext context) {
        BlockRayTraceResult hit = Sculpture.mergeRaycastHit(world, context, world.func_217299_a(context), candidate ->
            GlacierLaser.sculptureReflects(candidate) || dev.sableprops.GlacierFields.blocksLaser(
                world, candidate.func_216350_a(), candidate.tile.displayMaterial(candidate.square)));
        GlacierLaser.noteSculptureHit(hit);
        if (hit instanceof Sculpture.Hit) {
            GlacierLaser.debugRare("glacier schrodinger got sculpture hit " + hit.func_216347_e());
        }
        return hit;
    }

    @Redirect(method = "traceSchrodingerOutputRay", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;shouldLaserReflect(Lnet/minecraft/block/BlockState;)Z"),
        require = 0)
    private static boolean sableprops$schrodingerReflectsSculptureGel(BlockState state) {
        return shouldLaserReflect(state) || GlacierLaser.sculptureHitReflects(state);
    }

    @Redirect(method = "traceSchrodingerOutputRay", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;reflectDirection(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/Direction;)Lnet/minecraft/util/math/vector/Vector3d;"),
        require = 0)
    private static Vector3d sableprops$schrodingerReflectsOffSurface(Vector3d direction, Direction face) {
        Vector3d reflected = GlacierLaser.sculptureReflection(direction);
        return reflected != null ? reflected : reflectDirection(direction, face);
    }

    @Shadow private static Vector3d getReflectionTraceStart(Vector3d point, Vector3d direction, Direction face, BlockState state) {
        throw new AssertionError();
    }

    @Redirect(method = "rebuildBeamPath", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;getReflectionTraceStart(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/Direction;Lnet/minecraft/block/BlockState;)Lnet/minecraft/util/math/vector/Vector3d;"), require = 0)
    private Vector3d sableprops$resumeOutsideSculpture(Vector3d point, Vector3d direction, Direction face, BlockState state) {
        Vector3d start = state.func_177230_c() instanceof Sculpture ? GlacierLaser.sculptureReflectionStart(point, direction) : null;
        return start == null ? getReflectionTraceStart(point, direction, face, state) : start;
    }

    @Redirect(method = "traceSchrodingerOutputRay", at = @At(value = "INVOKE",
        target = "Lnet/glacier/common/sorted/laser/LaserEmitterTileEntity;getReflectionTraceStart(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/Direction;Lnet/minecraft/block/BlockState;)Lnet/minecraft/util/math/vector/Vector3d;"), require = 0)
    private static Vector3d sableprops$resumeSchrodingerOutsideSculpture(Vector3d point, Vector3d direction, Direction face, BlockState state) {
        Vector3d start = state.func_177230_c() instanceof Sculpture ? GlacierLaser.sculptureReflectionStart(point, direction) : null;
        return start == null ? getReflectionTraceStart(point, direction, face, state) : start;
    }
}
