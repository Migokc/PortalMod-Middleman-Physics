package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.GelHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT)
public final class GelHelperRendering {
    private static final ResourceLocation MARKER = new ResourceLocation("sableprops", "textures/block/gel_helper_marker.png");
    private static final RenderType MARKERS = RenderType.func_228644_e_(MARKER);
    private static final RenderType LINES = RangeLines.TYPE;

    private GelHelperRendering() {}

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        Minecraft game = Minecraft.func_71410_x();
        if (game.field_71439_g == null || game.field_71441_e == null || !GelHelper.holdingTool(game.field_71439_g)
            || !GelHelper.present(game.field_71441_e)) {
            return;
        }
        ActiveRenderInfo view = game.field_71460_t.func_215316_n();
        Vector3d camera = view.func_216785_c();
        IRenderTypeBuffer.Impl buffers = game.func_228019_au_().func_228487_b_();
        MatrixStack matrices = event.getMatrixStack();
        matrices.func_227860_a_();
        try {
            matrices.func_227861_a_(-camera.field_72450_a, -camera.field_72448_b, -camera.field_72449_c);
            GelHelper.forEach(game.field_71441_e, (pos, settings) -> {
                Vector3d marker = Vector3d.func_237489_a_(pos);
                AxisAlignedBB bounds = settings.volume.bounds(pos);
                if (bounds.func_186662_g(96).func_72318_a(camera)) {
                    WorldRenderer.func_228430_a_(matrices, buffers.getBuffer(LINES), bounds, .32f, .78f, 1f, .8f);
                    if (settings.volume.gradual) {
                        Vector3d source = settings.volume.marker(bounds);
                        AxisAlignedBB box = new AxisAlignedBB(source, source).func_186662_g(.16);
                        WorldRenderer.func_228430_a_(matrices, buffers.getBuffer(LINES), box, 1f, .73f, .22f, 1f);
                    }
                }
                if (marker.func_72436_e(camera) < 96 * 96) {
                    matrices.func_227860_a_();
                    try {
                        matrices.func_227861_a_(marker.field_72450_a, marker.field_72448_b, marker.field_72449_c);
                        matrices.func_227863_a_(view.func_227995_f_());
                        IVertexBuilder vertices = buffers.getBuffer(MARKERS);
                        Matrix4f transform = matrices.func_227866_c_().func_227870_a_();
                        vertex(vertices, transform, -.25f, -.25f, 0, 1);
                        vertex(vertices, transform, .25f, -.25f, 1, 1);
                        vertex(vertices, transform, .25f, .25f, 1, 0);
                        vertex(vertices, transform, -.25f, .25f, 0, 0);
                    } finally {
                        matrices.func_227865_b_();
                    }
                }
            });
            buffers.func_228462_a_(MARKERS);
            buffers.func_228462_a_(LINES);
        } finally {
            matrices.func_227865_b_();
        }
    }

    private static void vertex(IVertexBuilder vertices, Matrix4f matrix, float x, float y, float u, float v) {
        vertices.func_227888_a_(matrix, x, y, 0).func_227885_a_(1, 1, 1, 1).func_225583_a_(u, v)
            .func_227891_b_(OverlayTexture.field_229196_a_).func_227886_a_(15728880)
            .func_225584_a_(0, 0, 1).func_181675_d();
    }

    private static final class RangeLines extends RenderState {
        private static final RenderType TYPE = RenderType.func_228632_a_("sableprops_gel_range",
            DefaultVertexFormats.field_181706_f, GL11.GL_LINES, 256,
            RenderType.State.func_228694_a_().func_228726_a_(field_228515_g_)
                .func_228715_a_(new DepthTestState("always", GL11.GL_ALWAYS))
                .func_228727_a_(field_228496_F_).func_228728_a_(false));

        private RangeLines() {
            super("sableprops_gel_range", () -> {}, () -> {});
        }
    }
}
