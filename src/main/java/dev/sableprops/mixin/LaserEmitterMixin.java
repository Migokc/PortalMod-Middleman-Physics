package dev.sableprops.mixin;

import dev.sableprops.GlacierLaser;
import dev.sableprops.GlacierFields;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropGeometry;
import dev.sableprops.PropPose;
import dev.sableprops.ReflectionGelAdapter;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.lex.apertureprops.tile.LaserEmitterTileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.tile.LaserEmitterTileEntity", remap = false)
abstract class LaserEmitterMixin {
    // Upstream allows only MAX_LASER_REDIRECTS/MAX_PORTAL_PASSES (8) per beam,
    // which a reflection-gel bounce budget blows through fast. Raise both caps
    // so gel mirrors behave like Glacier's far more generous beam loop.
    @ModifyConstant(method = "runLaserRaycast", constant = @Constant(intValue = 8), require = 0)
    private int sableprops$raiseBeamPassLimits(int original) {
        return 32;
    }

    @Unique private BlockRayTraceResult sableprops$gelHit;
    @Unique private Vector3d sableprops$gelNormal;

    @Inject(method = "clipBlockingBlock", at = @At("RETURN"), cancellable = true)
    private void sableprops$clipGlacierFields(World world, Vector3d from, Vector3d to, CallbackInfoReturnable<BlockRayTraceResult> info) {
        info.setReturnValue(GlacierFields.clipLaser(world, from, to, info.getReturnValue()));
    }

    @Shadow
    protected abstract BlockRayTraceResult clipBlockingBlock(World world, Vector3d from, Vector3d to);

    @Shadow
    protected abstract boolean blocksLaser(World world, net.minecraft.block.BlockState state,
        net.minecraft.util.math.BlockPos pos);

    @Redirect(method = "clipBlockingBlock", at = @At(value = "INVOKE",
        target = "Lorg/lex/apertureprops/tile/LaserEmitterTileEntity;blocksLaser(Lnet/minecraft/world/World;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean sableprops$sculptureBlocksLaser(LaserEmitterTileEntity self, World world,
        net.minecraft.block.BlockState state, net.minecraft.util.math.BlockPos pos) {
        return state.func_177230_c() instanceof dev.sableprops.Sculpture
            || blocksLaser(world, state, pos);
    }

    @Redirect(method = "clipBlockingBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"))
    private BlockRayTraceResult sableprops$clipBlockingSculptures(World world, RayTraceContext context) {
        BlockRayTraceResult hit = dev.sableprops.Sculpture.mergeRaycastHit(world, context,
            world.func_217299_a(context), candidate -> {
                net.minecraft.block.BlockState material = candidate.tile.displayMaterial(candidate.square);
                return GlacierLaser.sculptureReflects(candidate)
                    || blocksLaser(world, material, candidate.func_216350_a());
            });
        if (hit instanceof dev.sableprops.Sculpture.Hit) {
            GlacierLaser.debugRare("ap clip got sculpture hit " + hit.func_216347_e());
        }
        return hit;
    }

    @Redirect(method = "runLaserRaycast", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_175674_a(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> sableprops$includeRotatedBodies(World world, Entity excluded, AxisAlignedBB beam, Predicate<Entity> filter) {
        List<Entity> entities = GlacierLaser.adapt(world.func_175674_a(excluded, beam.func_186662_g(1.5), filter));
        // A reflection-gel block the beam hits is offered as a redirect target
        // so the segment bounces instead of ending.
        if (sableprops$gelHit != null) {
            GlacierLaser.debug("offering gel adapter at " + sableprops$gelHit.func_216347_e()
                + " face " + sableprops$gelHit.func_216354_b());
            entities.add(sableprops$gelNormal == null
                ? new ReflectionGelAdapter(world, sableprops$gelHit.func_216347_e(),
                    sableprops$gelHit.func_216354_b())
                : new ReflectionGelAdapter(world, sableprops$gelHit.func_216347_e(),
                    sableprops$gelNormal));
        }
        return entities;
    }

    @Redirect(method = "runLaserRaycast", at = @At(value = "INVOKE",
        target = "Lorg/lex/apertureprops/tile/LaserEmitterTileEntity;clipBlockingBlock(Lnet/minecraft/world/World;Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/math/vector/Vector3d;)Lnet/minecraft/util/math/BlockRayTraceResult;"))
    private BlockRayTraceResult sableprops$watchReflectingBlocks(LaserEmitterTileEntity self, World world,
        Vector3d from, Vector3d to) {
        BlockRayTraceResult hit = clipBlockingBlock(world, from, to);
        sableprops$gelHit = null;
        sableprops$gelNormal = null;
        if (hit.func_216346_c() == RayTraceResult.Type.BLOCK
            && GlacierFields.isField(world.func_180495_p(hit.func_216350_a()))
            && GlacierFields.reflects(world.func_180495_p(hit.func_216350_a()))) {
            sableprops$gelHit = hit;
            sableprops$gelNormal = Vector3d.func_237491_b_(hit.func_216354_b().func_176730_m());
            return hit;
        }
        if (hit instanceof dev.sableprops.Sculpture.Hit
            && GlacierLaser.sculptureReflects((dev.sableprops.Sculpture.Hit) hit)) {
            dev.sableprops.Sculpture.Hit sculpture = (dev.sableprops.Sculpture.Hit) hit;
            sableprops$gelHit = hit;
            sableprops$gelNormal = sculpture.worldNormal();
            return hit;
        }
        // AP's clip only reports blocks it considers laser-blocking, which
        // reflection gel may not be. Raycast outline shapes ourselves and take
        // the first block hit; if it reflects, the gel adapter is offered.
        BlockRayTraceResult first = world.func_217299_a(new RayTraceContext(from, to,
            RayTraceContext.BlockMode.OUTLINE, RayTraceContext.FluidMode.NONE, null));
        if (first.func_216346_c() == RayTraceResult.Type.BLOCK) {
            double outlineDist = first.func_216347_e().func_72436_e(from);
            double blockDist = hit.func_216346_c() == RayTraceResult.Type.BLOCK
                ? hit.func_216347_e().func_72436_e(from) : Double.MAX_VALUE;
            boolean reflects = GlacierLaser.shouldReflectBlock(world, first.func_216350_a());
            // A ray starting inside the gel exits through a back face; offering
            // an adapter there bounces the beam back into the host block.
            boolean backFace = to.func_178788_d(from).func_72430_b(
                Vector3d.func_237491_b_(first.func_216354_b().func_176730_m())) >= 0;
            GlacierLaser.debug("outline hit " + world.func_180495_p(first.func_216350_a())
                .func_177230_c().getRegistryName() + " outlineD=" + outlineDist + " blockD="
                + blockDist + " reflects=" + reflects + " back=" + backFace);
            if (outlineDist <= blockDist + 1e-9 && reflects && !backFace) {
                sableprops$gelHit = first;
            }
        }
        return hit;
    }

    @Redirect(method = "runLaserRaycast", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;func_174813_aQ()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB sableprops$clipPhysicsShape(Entity entity) {
        if (!PhysicsProps.active(entity)) {
            return entity.func_174813_aQ();
        }
        PropPose pose = ((PropAccess) entity).sableprops$renderPose(1);
        return pose == null ? entity.func_174813_aQ() : PropGeometry.rayBox(entity, pose);
    }
}
