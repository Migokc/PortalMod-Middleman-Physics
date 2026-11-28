package dev.sableprops.mixin;

import dev.sableprops.LinkedPanelPortals;
import dev.sableprops.Sculpture;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.world.World;
import net.minecraft.world.IBlockReader;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.portalgun.PortalGun;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = PortalGun.class, remap = false, priority = 1100)
abstract class LinkedPortalGunMixin {
    @Redirect(method = "customClip", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/IBlockReader;func_217300_a(Lnet/minecraft/util/math/RayTraceContext;Ljava/util/function/BiFunction;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private static Object sableprops$hitLinkedBlocks(RayTraceContext ray, BiFunction<RayTraceContext, BlockPos, BlockRayTraceResult> blocks,
        Function<RayTraceContext, BlockRayTraceResult> miss, World world, RayTraceContext original) {
        BlockRayTraceResult hit = IBlockReader.func_217300_a(ray, blocks, miss);
        return ModList.get().isLoaded("portalmod_mod") || Sculpture.present(world) ? LinkedPanelPortals.clip(world, ray, hit) : hit;
    }
}
