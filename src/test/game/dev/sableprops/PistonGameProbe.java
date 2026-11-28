package dev.sableprops;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.file.Paths;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.registries.ForgeRegistries;

final class PistonGameProbe {
    static void check(Minecraft mc) throws Exception {
        ResourceLocation beam = new ResourceLocation("portalmod:block/platform_beam");
        TextureAtlasSprite sprite = mc.func_228015_a_(AtlasTexture.field_110575_b).apply(beam);
        if (!beam.equals(sprite.func_195668_m())) throw new AssertionError("Beam sprite is missing");
        if (Boolean.getBoolean("sableprops.pistonPack") && (sprite.func_94211_a() != 32 || sprite.func_110970_k() != 2))
            throw new AssertionError("Piston did not load high-resolution beam resource pack");
        ItemStack item = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops:hydraulic_piston")));
        IBakedModel model = mc.func_175599_af().func_184393_a(item, mc.field_71441_e, null);
        if (model.func_200117_a(null, null, new Random(0)).size() < 24 || !beam.equals(model.func_177554_e().func_195668_m()))
            throw new AssertionError("Tiled piston item did not bake with beam sprite");

        BlockPos site = new BlockPos(mc.field_71439_g.func_226277_ct_(), 100, mc.field_71439_g.func_226281_cx_());
        mc.field_71441_e.func_180501_a(site, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:hydraulic_piston")).func_176223_P(), 2);
        HydraulicPiston.Tile tile = (HydraulicPiston.Tile) mc.field_71441_e.func_175625_s(site);
        java.lang.reflect.Method render = dev.sableprops.client.HydraulicPistonRenderer.class.getDeclaredMethod("render",
            HydraulicPiston.Tile.class, PistonPose.class, MatrixStack.class, IRenderTypeBuffer.class, int.class);
        render.setAccessible(true);
        Framebuffer image = new Framebuffer(768, 640, true, false);
        image.func_147604_a(.08f, .08f, .1f, 1);
        image.func_216493_b(false);
        image.func_147610_a(true);
        RenderSystem.matrixMode(5889); RenderSystem.pushMatrix(); RenderSystem.loadIdentity();
        RenderSystem.ortho(-6, 6, -1, 9, -100, 100);
        RenderSystem.matrixMode(5888); RenderSystem.pushMatrix(); RenderSystem.loadIdentity();
        RenderSystem.enableDepthTest();
        try {
            IRenderTypeBuffer.Impl buffers = mc.func_228019_au_().func_228487_b_();
            for (int i = 0; i < 3; i++) {
                MatrixStack matrix = new MatrixStack();
                matrix.func_227861_a_(-2.4 + i * 2.4, .5, 0);
                matrix.func_227863_a_(Vector3f.field_229179_b_.func_229187_a_(20));
                matrix.func_227863_a_(Vector3f.field_229181_d_.func_229187_a_(-35));
                Vector3d foot = new Vector3d(site.func_177958_n(), 100, site.func_177952_p());
                PistonPose pose = new PistonPose(new PistonPose.Surface(foot, new Vector3d(0, 1, 0)),
                    new PistonPose.Surface(foot.func_72441_c(0, 3 + i * 2, 0), new Vector3d(0, -1, 0)), new int[]{4, 10, 20}[i]);
                render.invoke(null, tile, pose, matrix, buffers, net.minecraft.client.renderer.texture.OverlayTexture.field_229196_a_);
            }
            buffers.func_228461_a_();
            try (NativeImage capture = ScreenShotHelper.func_198052_a(768, 640, image)) {
                String name = Boolean.getBoolean("sableprops.pistonPack") ? "piston2-pack.png" : "piston2-preview.png";
                capture.func_209270_a(Paths.get(name));
                int background = capture.func_195709_a(0, 0), changed = 0;
                for (int y = 0; y < 640; y++) for (int x = 0; x < 768; x++) if (capture.func_195709_a(x, y) != background) changed++;
                if (changed < 1000) throw new AssertionError("Offscreen piston render was empty: " + changed);
                System.out.println("PISTON_GAME_PASS beam=" + sprite.func_94211_a() + "px renderedPixels=" + changed + " image=" + name);
            }
        } finally {
            RenderSystem.popMatrix(); RenderSystem.matrixMode(5889); RenderSystem.popMatrix(); RenderSystem.matrixMode(5888);
            mc.func_147110_a().func_147610_a(true);
            image.func_147608_a();
        }
    }
}
