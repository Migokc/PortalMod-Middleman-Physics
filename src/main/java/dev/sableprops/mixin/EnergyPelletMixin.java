package dev.sableprops.mixin;

import dev.sableprops.GlacierLaser;
import dev.sableprops.Sculpture;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Energy pellets raycast blocks with a collision clip that misses
 * no-collission sculpture blocks; substitute sculpture frame hits so pellets
 * impact them like solid blocks.
 */
@Pseudo
@Mixin(targets = "ua.axolotl.portalmodadditions.entity.EnergyPelletEntity", remap = false)
abstract class EnergyPelletMixin {
    @Unique
    private BlockRayTraceResult sableprops$lastHit;

    @Shadow
    private static Vector3d reflect(Vector3d motion, Direction face) {
        throw new AssertionError();
    }

    @Redirect(method = "func_70071_h_", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"),
        require = 0)
    private BlockRayTraceResult sableprops$pelletHitsSculptures(World world, RayTraceContext context) {
        BlockRayTraceResult hit = Sculpture.mergeRaycastHit(world, context,
            world.func_217299_a(context), candidate -> !candidate.tile.displayMaterial(candidate.square)
                .func_196952_d(world, candidate.func_216350_a()).func_197766_b());
        sableprops$lastHit = hit;
        if (hit instanceof Sculpture.Hit) {
            GlacierLaser.debugRare("pellet got sculpture hit " + hit.func_216347_e());
        }
        return hit;
    }

    // Cardinal faces bounce pellets into the body on rotated sculpture
    // surfaces; mirror off the hit square's exact world normal instead.
    @Redirect(method = "doBlockBounce", at = @At(value = "INVOKE",
        target = "Lua/axolotl/portalmodadditions/entity/EnergyPelletEntity;reflect(Lnet/minecraft/util/math/vector/Vector3d;Lnet/minecraft/util/Direction;)Lnet/minecraft/util/math/vector/Vector3d;"),
        require = 0)
    private Vector3d sableprops$bounceOffSurface(Vector3d motion, Direction face) {
        if (sableprops$lastHit instanceof Sculpture.Hit) {
            Vector3d normal = ((Sculpture.Hit) sableprops$lastHit).worldNormal();
            double dot = motion.func_72430_b(normal);
            return motion.func_178788_d(normal.func_186678_a(2 * dot));
        }
        return reflect(motion, face);
    }
}
