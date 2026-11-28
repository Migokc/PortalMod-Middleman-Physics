package dev.sableprops.mixin;

import dev.sableprops.Sculpture;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ActiveRenderInfo.class, remap = false)
abstract class SculptureCameraMixin {
    @Redirect(method = "func_216779_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/IBlockReader;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"))
    private BlockRayTraceResult sableprops$cameraHitsSculptures(IBlockReader reader, RayTraceContext ray) {
        BlockRayTraceResult hit = reader.func_217299_a(ray);
        return reader instanceof World ? Sculpture.mergeRaycastHit((World) reader, ray, hit) : hit;
    }
}
