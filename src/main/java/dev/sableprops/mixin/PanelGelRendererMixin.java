package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PanelGel;
import dev.sableprops.client.PanelGelModels;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.client.renderer.AnimatedPanelRenderer", remap = false)
abstract class PanelGelRendererMixin {
    @Inject(method = "func_225616_a_(Lnet/minecraft/tileentity/TileEntity;FLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;II)V",
        at = @At("HEAD"), cancellable = true)
    private void sableprops$cullPanel(TileEntity tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers,
        int light, int overlay, CallbackInfo info) {
        if (!dev.sableprops.client.RenderViewCulling.visible(tile, partial)) {
            info.cancel();
        }
    }

    @Redirect(method = "renderLive", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/PanelLinkedBlocks;isEmpty()Z"))
    private boolean sableprops$captureCoatedPlate(PanelLinkedBlocks links) {
        // PortalMod records the actual animated bone pose at this point, including IK and easing.
        return false;
    }

    @Inject(method = "func_225616_a_(Lnet/minecraft/tileentity/TileEntity;FLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;II)V",
        at = @At("TAIL"))
    private void sableprops$renderGel(TileEntity tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers,
        int light, int overlay, CallbackInfo info) {
        if (!(tile instanceof AnimatedPanelTileEntity) || !(tile.func_195044_w().func_177230_c() instanceof AnimatedPanelBlock)) {
            return;
        }
        AnimatedPanelTileEntity panel = (AnimatedPanelTileEntity) tile;
        double[] frame = panel.getLinkedBlocks().getDrawFrame();
        PanelGel coating = PanelGel.of(panel);
        coating.setVisualFrame(panel, frame);
        if (frame == null || coating.isEmpty()) {
            return;
        }
        Matrix4f plate = new Matrix4f(new float[]{
            (float) frame[3], (float) frame[6], (float) frame[9], (float) frame[0],
            (float) frame[4], (float) frame[7], (float) frame[10], (float) frame[1],
            (float) frame[5], (float) frame[8], (float) frame[11], (float) frame[2],
            0, 0, 0, 1});
        AxisAlignedBB bounds = PanelGel.modelBounds(panel);
        stack.func_227860_a_();
        stack.func_227866_c_().func_227870_a_().func_226595_a_(plate);
        stack.func_227866_c_().func_227872_b_().func_226118_b_(new Matrix3f(plate));
        coating.forEach((slot, block) -> PanelGelModels.renderLayer(block, bounds, slot, stack, buffers, light, overlay));
        stack.func_227865_b_();
    }
}
