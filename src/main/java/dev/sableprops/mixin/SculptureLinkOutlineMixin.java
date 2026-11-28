package dev.sableprops.mixin;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.Sculpture;
import dev.sableprops.client.SculptureLinkOutline;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.client.renderer.PanelLinkageMarkRenderer", remap = false)
abstract class SculptureLinkOutlineMixin {
    @Redirect(method = "onRenderWorldLast", at = @At(value = "INVOKE", target =
        "Lnet/mcreator/portalmodmod/block/LinkTargets;cells(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)[Lnet/minecraft/util/math/BlockPos;"), require = 0)
    private static BlockPos[] sableprops$keepSculptureAddress(World world, BlockPos pos) {
        return Sculpture.at(world, pos) != null ? new BlockPos[]{pos} : net.mcreator.portalmodmod.block.LinkTargets.cells(world, pos);
    }
    @Inject(method = "drawCube", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sableprops$outlineStructure(IVertexBuilder vertices, Matrix4f matrix, BlockPos pos,
        Vector3d camera, CallbackInfo info) {
        if (SculptureLinkOutline.draw(vertices, matrix, pos, camera)) info.cancel();
    }
}
