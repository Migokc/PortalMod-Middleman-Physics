package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.WorldObject;
import dev.sableprops.Sculpture;
import dev.sableprops.HydraulicPiston;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WorldObjectRenderer extends EntityRenderer<WorldObject> {
    private WorldObjectRenderer(EntityRendererManager manager) { super(manager); }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(WorldObject.type, WorldObjectRenderer::new);
    }
    @Override public ResourceLocation func_110775_a(WorldObject object) { return AtlasTexture.field_110575_b; }
    @Override public boolean func_225626_a_(WorldObject object, ClippingHelper frustum, double x, double y, double z) {
        return object.tile() != null && object.func_70112_a(object.func_70092_e(x, y, z))
            && frustum.func_228957_a_(object.tile().getRenderBoundingBox());
    }
    @Override public void func_225623_a_(WorldObject object, float yaw, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light) {
        if (object.tile() instanceof Sculpture.Tile) {
            Sculpture.Tile tile = (Sculpture.Tile) object.tile();
            SculptureRenderer.render(tile, tile.transform(partial), stack, buffers, light, OverlayTexture.field_229196_a_);
            } else if (object.tile() instanceof HydraulicPiston.Tile) {
            HydraulicPiston.Tile tile = (HydraulicPiston.Tile) object.tile();
            if (tile.pose(partial) != null) HydraulicPistonRenderer.render(tile, tile.pose(partial), stack, buffers, OverlayTexture.field_229196_a_);
        }
    }
}
