package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.HydraulicPiston;
import dev.sableprops.PistonMesh;
import dev.sableprops.PistonPose;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HydraulicPistonRenderer extends TileEntityRenderer<HydraulicPiston.Tile> {
    private static final RenderType SOLID = Atlases.func_228783_h_();
    private static final ResourceLocation BEAM = new ResourceLocation("portalmod", "block/platform_beam");
    private static final Map<Integer, List<PistonMesh.Quad>> PLATES = new HashMap<>();
    private static final Map<HydraulicPiston.Tile, Rods> RODS = new WeakHashMap<>();

    private HydraulicPistonRenderer(TileEntityRendererDispatcher dispatcher) { super(dispatcher); }
    @SubscribeEvent
    public static void registerRenderer(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ClientRegistry.bindTileEntityRenderer(HydraulicPiston.type(), HydraulicPistonRenderer::new));
    }
    @Override public boolean func_188185_a(HydraulicPiston.Tile tile) { return true; }
    @Override
    public void func_225616_a_(HydraulicPiston.Tile tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        PistonPose pose = tile.pose(partial);
        if (pose != null) render(tile, pose, stack, buffers, overlay);
    }

    static void render(HydraulicPiston.Tile tile, PistonPose pose, MatrixStack stack, IRenderTypeBuffer buffers, int overlay) {
        TextureAtlasSprite sprite = Minecraft.func_71410_x().func_228015_a_(AtlasTexture.field_110575_b).apply(BEAM);
        IVertexBuilder vertices = buffers.getBuffer(SOLID);
        double width = pose.widthScale();
        List<PistonMesh.Quad> foot = PLATES.computeIfAbsent(pose.footIsHead ? -pose.footWidth : pose.footWidth, key -> PistonMesh.build(pose.footIsHead ? "head" : "foot", width, 1));
        renderPart(foot, pose.footJoint, pose.footRotation, sprite, stack, vertices, tile, overlay);
        if (pose.headJoint == null) return;
        Rods rods = RODS.computeIfAbsent(tile, key -> new Rods());
        renderPart(rods.outer.mesh(pose.lowerRod,width, pose.outerLength), pose.lowerRodStart, pose.lowerRodRotation, sprite, stack, vertices, tile, overlay);
        renderPart(rods.inner.mesh(pose.upperRod,width, pose.innerLength), pose.upperRodStart, pose.upperRodRotation, sprite, stack, vertices, tile, overlay);
        if(pose.bridgeLength>1e-6) renderPart(rods.bridge.mesh("r2",width,pose.bridgeLength),
            pose.rodStart.func_178787_e(pose.axis.func_186678_a(pose.bridgeOffset)),pose.rodRotation,sprite,stack,vertices,tile,overlay);
        List<PistonMesh.Quad> head = PLATES.computeIfAbsent(pose.headIsHead ? -pose.footWidth : pose.footWidth, key -> PistonMesh.build(pose.headIsHead ? "head" : "foot", width, 1));
        renderPart(head, pose.headJoint, pose.headRotation, sprite, stack, vertices, tile, overlay);
    }

    private static void renderPart(List<PistonMesh.Quad> mesh, Vector3d point, Quaternion rotation, TextureAtlasSprite sprite,
        MatrixStack stack, IVertexBuilder vertices, HydraulicPiston.Tile tile, int overlay) {
        Vector3d shift = point.func_178788_d(Vector3d.func_237491_b_(tile.func_174877_v()));
        int light = WorldRenderer.func_228421_a_(tile.func_145831_w(), new BlockPos(point));
        stack.func_227860_a_();
        stack.func_227861_a_(shift.field_72450_a, shift.field_72448_b, shift.field_72449_c);
        stack.func_227863_a_(rotation);
        MatrixStack.Entry matrix = stack.func_227866_c_();
        for (PistonMesh.Quad quad : mesh) {
            Vector3f normal = new Vector3f(quad.side.func_82601_c(), quad.side.func_96559_d(), quad.side.func_82599_e());
            normal.func_229188_a_(matrix.func_227872_b_());
            for (double[] vertex : quad.vertices) {
                vertices.func_227888_a_(matrix.func_227870_a_(), (float) vertex[0], (float) vertex[1], (float) vertex[2])
                    .func_227885_a_(1, 1, 1, 1).func_225583_a_(sprite.func_94214_a(vertex[3]), sprite.func_94207_b(vertex[4]))
                    .func_227891_b_(overlay).func_227886_a_(light)
                    .func_225584_a_(normal.func_195899_a(), normal.func_195900_b(), normal.func_195902_c()).func_181675_d();
            }
        }
        stack.func_227865_b_();
    }

    private static final class Rods {
        final RodCache outer = new RodCache(), inner = new RodCache(), bridge = new RodCache();
    }
    // One current mesh per rod/tile. No retained history of animation lengths.
    private static final class RodCache {
        String name;
        double width = -1, length = -1;
        List<PistonMesh.Quad> quads;
        List<PistonMesh.Quad> mesh(String name,double width, double length) {
            if (!name.equals(this.name) || this.width != width || this.length != length) {
                this.name=name;
                this.width = width; this.length = length;
                quads = PistonMesh.build(name, width, length);
            }
            return quads;
        }
    }
}
