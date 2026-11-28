package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PanelGel;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.client.model.data.EmptyModelData;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

public final class PanelGelModels {
    private PanelGelModels() {}

    public static void renderLayer(Block block, AxisAlignedBB bounds, int slot, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        AxisAlignedBB layer = PanelGel.patch(bounds, slot);
        if (layer == null) {
            return;
        }
        boolean front = PanelGel.front(slot);
        BlockState state = block.func_176223_P();
        for (net.minecraft.util.Direction side : net.minecraft.util.Direction.values()) {
            state = state.func_206870_a(AbstractGelBlock.STATES.get(side),
                side == (front ? net.minecraft.util.Direction.DOWN : net.minecraft.util.Direction.UP));
        }
        stack.func_227860_a_();
        stack.func_227861_a_(layer.field_72340_a, front ? bounds.field_72337_e + .001 : bounds.field_72338_b - 1.001,
            layer.field_72339_c);
        Minecraft.func_71410_x().func_175602_ab().renderBlock(state, stack, buffers, light, overlay, EmptyModelData.INSTANCE);
        stack.func_227865_b_();
    }
}
