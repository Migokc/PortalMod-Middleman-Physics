package dev.sableprops.client;

import net.minecraft.client.renderer.RenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/** Emissive markers still test/write depth and retain their texture alpha. */
final class SculptureAxisLayer extends RenderState {
    static final RenderType TYPE = RenderType.func_228633_a_("sableprops_sculpture_axes",
        DefaultVertexFormats.field_227849_i_, 7, 256, false, true,
        RenderType.State.func_228694_a_()
            .func_228724_a_(new TextureState(new ResourceLocation("sableprops", "textures/item/sculpture.png"), false, false))
            .func_228726_a_(field_228515_g_)
            .func_228716_a_(new DiffuseLightingState(false))
            .func_228713_a_(new AlphaState(.003921569f))
            .func_228714_a_(field_228491_A_)
            .func_228722_a_(field_228530_v_)
            .func_228728_a_(false));

    private SculptureAxisLayer() { super("sableprops_sculpture_axes", () -> {}, () -> {}); }
}
