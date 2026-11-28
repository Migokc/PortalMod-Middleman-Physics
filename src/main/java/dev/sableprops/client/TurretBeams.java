package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.TurretPortalSight;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;

public final class TurretBeams {
    private static final ResourceLocation LASER = new ResourceLocation("portalmod", "textures/entity/turret/laser.png");

    private TurretBeams() {}

    public static void draw(List<TurretPortalSight.Segment> segments, int first, Vector3d origin,
        MatrixStack matrix, IRenderTypeBuffer buffers) {
        Vector3d camera = Minecraft.func_71410_x().field_71460_t.func_215316_n().func_216785_c();
        IVertexBuilder vertices = buffers.getBuffer(RenderType.func_228644_e_(LASER));
        Matrix4f transform = matrix.func_227866_c_().func_227870_a_();
        float alpha = 1 - (float) ((Math.sin(System.currentTimeMillis() / 1000.0) + 1) * .15);
        for (int i = first; i < segments.size(); i++) {
            TurretPortalSight.Segment segment = segments.get(i);
            Vector3d beam = segment.to.func_178788_d(segment.from);
            Vector3d width = beam.func_72431_c(camera.func_178788_d(segment.from)).func_72432_b().func_186678_a(.03125);
            Vector3d start = segment.from.func_178788_d(origin);
            Vector3d end = segment.to.func_178788_d(origin);
            float u = (float) (beam.func_72433_c() / 4);
            vertex(vertices, transform, start.func_178787_e(width), 0, 0, alpha);
            vertex(vertices, transform, start.func_178788_d(width), 0, 1, alpha);
            vertex(vertices, transform, end.func_178788_d(width), u, 1, alpha);
            vertex(vertices, transform, end.func_178787_e(width), u, 0, alpha);
        }
    }

    private static void vertex(IVertexBuilder buffer, Matrix4f transform, Vector3d point, float u, float v, float alpha) {
        buffer.func_227888_a_(transform, (float) point.field_72450_a, (float) point.field_72448_b, (float) point.field_72449_c)
            .func_227885_a_(1f, 1f, 1f, alpha).func_225583_a_(u, v).func_227891_b_(OverlayTexture.field_229196_a_)
            .func_227886_a_(0xF000F0).func_225584_a_(0, 1, 0).func_181675_d();
    }
}
