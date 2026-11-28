package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.HydraulicPiston;
import dev.sableprops.PistonPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT)
public final class HydraulicPistonPreview {
    private HydraulicPistonPreview() {}

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        Minecraft game = Minecraft.func_71410_x();
        ClientPlayerEntity player = game.field_71439_g;
        if (player == null || player.func_175149_v()) {
            return;
        }
        ItemStack stack = player.func_184614_ca();
        if (!HydraulicPiston.handles(stack)) {
            stack = player.func_184592_cb();
        }
        if (!HydraulicPiston.handles(stack)) {
            return;
        }
        RayTraceResult target = game.field_71476_x;
        BlockRayTraceResult hit = target instanceof BlockRayTraceResult && target.func_216346_c() == RayTraceResult.Type.BLOCK
            ? (BlockRayTraceResult) target : null;
        PistonPose pose = HydraulicPiston.preview(player, stack, hit);
        if (pose == null) {
            return;
        }
        MatrixStack matrices = event.getMatrixStack();
        Vector3d camera = game.field_71460_t.func_215316_n().func_216785_c();
        IRenderTypeBuffer.Impl buffers = game.func_228019_au_().func_228487_b_();
        RenderType lines = RenderType.func_228659_m_();
        IVertexBuilder vertices = buffers.getBuffer(lines);
        outline(matrices, vertices, pose.footJoint.func_178788_d(camera), pose.footRotation, pose.footBox(), .24f, .83f, 1);
        if (pose.headJoint != null) {
            outline(matrices, vertices, pose.headJoint.func_178788_d(camera), pose.headRotation, pose.headBox(), 1, .68f, .25f);
        }
        buffers.func_228462_a_(lines);
    }

    private static void outline(MatrixStack matrices, IVertexBuilder vertices, Vector3d point, Quaternion rotation,
        AxisAlignedBB plate, float red, float green, float blue) {
        matrices.func_227860_a_();
        matrices.func_227861_a_(point.field_72450_a, point.field_72448_b, point.field_72449_c);
        matrices.func_227863_a_(rotation);
        WorldRenderer.func_228430_a_(matrices, vertices, plate.func_186662_g(.002), red, green, blue, .95f);
        matrices.func_227865_b_();
    }
}
