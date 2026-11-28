package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.LeaningPanels;
import dev.sableprops.PanelGel;
import dev.sableprops.PanelMotion;
import net.mcreator.portalmodmod.block.AbsorbableTileEntity;
import net.mcreator.portalmodmod.init.PortalmodModModBlockEntities;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.fml.client.registry.ClientRegistry;

public final class LeaningGelRenderer extends TileEntityRenderer<AbsorbableTileEntity> {
    public LeaningGelRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    static void register() {
        ClientRegistry.bindTileEntityRenderer(PortalmodModModBlockEntities.ABSORBABLE_COVERING.get(), LeaningGelRenderer::new);
    }

    @Override
    public void func_225616_a_(AbsorbableTileEntity tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        PanelGel coating = PanelGel.of(tile);
        if (coating.isEmpty()) {
            return;
        }
        PanelMotion.PanelFrameView frame = LeaningPanels.localFrame(tile.func_195044_w());
        if (frame == null) {
            return;
        }
        Vector3d center = frame.center;
        stack.func_227860_a_();
        stack.func_227861_a_(center.field_72450_a, center.field_72448_b, center.field_72449_c);
        stack.func_227863_a_(frame.rotation);
        coating.forEach((slot, block) -> PanelGelModels.renderLayer(block, frame.box, slot, stack, buffers, light, overlay));
        stack.func_227865_b_();
    }
}
