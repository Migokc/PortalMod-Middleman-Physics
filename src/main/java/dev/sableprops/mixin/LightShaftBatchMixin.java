package dev.sableprops.mixin;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.client.LightShaftBatch;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.client.renderer.LightShaftRenderer", remap = false)
abstract class LightShaftBatchMixin {
    @Shadow private static float[] held;
    @Shadow private static int heldCount;
    @Shadow static RenderType typeOf(int pass) { throw new AssertionError(); }
    @Unique private static final LightShaftBatch SABLEPROPS_SHAFT_BATCH = new LightShaftBatch();

    @Inject(method = "drawHeld(I)V", at = @At("HEAD"), cancellable = true)
    private static void sableprops$bulkShaftVertices(int first, CallbackInfo info) {
        if (heldCount <= first) {
            info.cancel();
            return;
        }
        // Fall back to the add-on if a different version changes its vertex layouts.
        for (int pass = 0; pass < LightShaftBatch.PASSES; pass++) {
            VertexFormat format = typeOf(pass).func_228663_p_();
            if (format.func_177338_f() != LightShaftBatch.stride(pass) || !format.hasPosition() || !format.hasColor()
                || format.getOffset(0) != 0 || format.getOffset(1) != 12
                || pass >= 3 && (!format.hasUV(0) || format.getOffset(2) != 16)) {
                return;
            }
        }
        SABLEPROPS_SHAFT_BATCH.pack(held, first, heldCount);
        IRenderTypeBuffer.Impl buffers = Minecraft.func_71410_x().func_228019_au_().func_228487_b_();
        for (int pass = 0; pass < LightShaftBatch.PASSES; pass++) {
            if (SABLEPROPS_SHAFT_BATCH.count(pass) == 0) {
                continue;
            }
            RenderType type = typeOf(pass);
            IVertexBuilder builder = buffers.getBuffer(type);
            ByteBuffer vertices = SABLEPROPS_SHAFT_BATCH.vertices(pass);
            if (builder instanceof BufferBuilder && ((BufferBuilder) builder).getVertexFormat().equals(type.func_228663_p_())) {
                ((BufferBuilder) builder).putBulkData(vertices);
            } else {
                // Shader integrations may wrap the builder and need its vertex callbacks.
                while (vertices.hasRemaining()) {
                    builder.func_225582_a_(vertices.getFloat(), vertices.getFloat(), vertices.getFloat())
                        .func_225586_a_(vertices.get() & 255, vertices.get() & 255, vertices.get() & 255, vertices.get() & 255);
                    if (pass >= 3) {
                        builder.func_225583_a_(vertices.getFloat(), vertices.getFloat());
                    }
                    builder.func_181675_d();
                }
            }
            buffers.func_228462_a_(type);
        }
        info.cancel();
    }
}
