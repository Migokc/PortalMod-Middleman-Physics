package dev.sableprops;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.lang.reflect.Method;
import java.net.URLClassLoader;
import java.nio.file.Paths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.registries.ForgeRegistries;

final class LayeringGameProbe {
    static void check(Minecraft mc) throws Exception {
        // Load only the installed effect's render type in this private test.
        // Loading the whole add-on would require a different Forge launcher.
        java.io.File jar = Paths.get("../compile-libs/portalmod_lostconcept-2.1.0.jar").toFile();
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{jar.toURI().toURL()}, LayeringGameProbe.class.getClassLoader())) {
            Class<?> effects = Class.forName("com.svora_x.portalmod_lostconcept.ModRenderTypes", true, loader);
            RenderType foreground = (RenderType) effects.getMethod("flareGlowColor").invoke(null);
            for (int kind = 0; kind < 4; kind++) {
                String label = new String[]{"opaque-sculpture", "glass-sculpture", "coated-sculpture", "piston"}[kind];
                try (NativeImage expected = render(mc, kind, foreground, true); NativeImage actual = render(mc, kind, foreground, false)) {
                    int differences = 0;
                    for (int y = 0; y < 192; y++) for (int x = 0; x < 192; x++)
                        if (expected.func_195709_a(x, y) != actual.func_195709_a(x, y)) differences++;
                    actual.func_209270_a(Paths.get(label + "-layering.png"));
                    if (differences > 10) throw new AssertionError(label + " overwrote foreground transparency: " + differences + " pixels");
                    System.out.println("LAYERING_PASS " + label);
                }
            }
        }
    }

    private static NativeImage render(Minecraft mc, int kind, RenderType foreground, boolean reference) throws Exception {
        IRenderTypeBuffer.Impl buffers = mc.func_228019_au_().func_228487_b_();
        buffers.func_228461_a_();
        Framebuffer frame = new Framebuffer(192, 192, true, false);
        frame.func_147604_a(.1f, .1f, .1f, 1); frame.func_216493_b(false); frame.func_147610_a(true);
        RenderSystem.matrixMode(5889); RenderSystem.pushMatrix(); RenderSystem.loadIdentity(); RenderSystem.ortho(-1, 1, -.25, 2.25, -100, 100);
        RenderSystem.matrixMode(5888); RenderSystem.pushMatrix(); RenderSystem.loadIdentity(); RenderSystem.enableDepthTest();
        try {
            BlockPos pos = new BlockPos(mc.field_71439_g.func_226277_ct_(), 140, mc.field_71439_g.func_226281_cx_());
            mc.field_71441_e.func_180501_a(pos, net.minecraft.block.Blocks.field_150350_a.func_176223_P(), 2);
            MatrixStack matrix = new MatrixStack();
            if (kind == 3) {
                mc.field_71441_e.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:hydraulic_piston")).func_176223_P(), 2);
                HydraulicPiston.Tile tile = (HydraulicPiston.Tile) mc.field_71441_e.func_175625_s(pos);
                Vector3d base = new Vector3d(pos.func_177958_n(), 140, pos.func_177952_p());
                PistonPose pose = new PistonPose(new PistonPose.Surface(base, new Vector3d(0,1,0)), new PistonPose.Surface(base.func_72441_c(0,2,0), new Vector3d(0,-1,0)));
                Method method = dev.sableprops.client.HydraulicPistonRenderer.class.getDeclaredMethod("render", HydraulicPiston.Tile.class, PistonPose.class, MatrixStack.class, IRenderTypeBuffer.class, int.class); method.setAccessible(true);
                method.invoke(null, tile, pose, matrix, buffers, 655360);
            } else {
                mc.field_71441_e.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
                Sculpture.Tile tile = (Sculpture.Tile) mc.field_71441_e.func_175625_s(pos);
                for (net.minecraft.util.Direction side : net.minecraft.util.Direction.values()) {
                    SculptureSquare square = new SculptureSquare(side, 0, 0);
                    if (kind == 1) tile.setMaterial(square, net.minecraft.block.Blocks.field_150359_w.func_176223_P(), side);
                    if (kind == 2) {
                        net.minecraft.block.Block gel = ForgeRegistries.BLOCKS.getValues().stream()
                            .filter(block -> block instanceof net.portalmod.common.sorted.gel.RepulsionGelBlock).findFirst().get();
                        tile.coat(square, gel);
                    }
                }
                matrix.func_227861_a_(-.5, 0, 0);
                Method method = dev.sableprops.client.SculptureRenderer.class.getDeclaredMethod("render", Sculpture.Tile.class, SculptureTransform.class, MatrixStack.class, IRenderTypeBuffer.class, int.class, int.class); method.setAccessible(true);
                method.invoke(null, tile, SculptureTransform.DEFAULT, matrix, buffers, 15728880, 655360);
            }
            if (reference) buffers.func_228461_a_();
            else {
                // Vanilla's opaque block-entity phase, before translucent effects.
                buffers.func_228462_a_(Atlases.func_228782_g_());
                buffers.func_228462_a_(Atlases.func_228783_h_());
                buffers.func_228462_a_(Atlases.func_228785_j_());
            }
            if (reference) try (NativeImage opaque = ScreenShotHelper.func_198052_a(192,192,frame)) {
                int background = opaque.func_195709_a(0,0), pixels = 0;
                for (int y=0; y<192; y++) for (int x=0; x<192; x++) if (opaque.func_195709_a(x,y) != background) pixels++;
                if (pixels < 50) throw new AssertionError("Layering fixture rendered no geometry");
            }
            IRenderTypeBuffer.Impl front = IRenderTypeBuffer.func_228455_a_(new BufferBuilder(256));
            IVertexBuilder vertices = front.getBuffer(foreground);
            for (float[] p : new float[][]{{-1,-.25f},{1,-.25f},{1,2.25f},{-1,2.25f}})
                vertices.func_225582_a_(p[0], p[1], 3).func_227885_a_(0, .8f, 1, .5f).func_181675_d();
            front.func_228461_a_();
            buffers.func_228461_a_();
            return ScreenShotHelper.func_198052_a(192,192,frame);
        } finally {
            RenderSystem.popMatrix(); RenderSystem.matrixMode(5889); RenderSystem.popMatrix(); RenderSystem.matrixMode(5888);
            mc.func_147110_a().func_147610_a(true); frame.func_147608_a();
        }
    }
}
