package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.*;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid="sableprops",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class SculptureCubeRenderer extends EntityRenderer<SculptureCube> {
    private static final ResourceLocation SKIN=new ResourceLocation("sableprops","textures/item/sculpture.png");
    private static final String[] MODELS={"x","y","z"};
    private static final java.util.Map<String,java.util.List<BakedQuad>> BAKED=new java.util.HashMap<>();
    @SubscribeEvent public static void baked(net.minecraftforge.client.event.ModelBakeEvent event) {
        BAKED.clear();
        for(String name:new String[]{"body","x","y","z","item_x","item_y","item_z"}) {
            IBakedModel baked=event.getModelRegistry().get(model(name));java.util.List<BakedQuad> quads=new java.util.ArrayList<>();
            for(int side=0;side<7;side++) quads.addAll(baked.func_200117_a(null,side==6?null:Direction.values()[side],new Random(42)));
            BAKED.put(name,quads);
        }
        net.minecraft.client.renderer.model.ModelResourceLocation item = new net.minecraft.client.renderer.model.ModelResourceLocation("sableprops:sculpture", "inventory");
        IBakedModel original = event.getModelRegistry().get(item);
        event.getModelRegistry().put(item, new net.minecraftforge.client.model.BakedModelWrapper<IBakedModel>(original) {
            @Override public boolean func_188618_c() { return true; }
            @Override public IBakedModel handlePerspective(net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType type, MatrixStack stack) {
                originalModel.handlePerspective(type, stack);
                return this;
            }
        });
    }
    private SculptureCubeRenderer(EntityRendererManager manager){super(manager);field_76989_e=.4f;}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {RenderingRegistry.registerEntityRenderingHandler(SculptureCube.type,SculptureCubeRenderer::new);}
    @SubscribeEvent public static void models(ModelRegistryEvent event) {
        for(String name:new String[]{"body","x","y","z","item_x","item_y","item_z"}) ModelLoader.addSpecialModel(model(name));
    }
    private static ResourceLocation model(String name){return new ResourceLocation("sableprops","block/sculpture_"+(name.startsWith("item_")?name:"cube_"+name));}
    public static void renderItem(MatrixStack stack,IRenderTypeBuffer buffers,int light,int overlay) {
        draw("body",stack,buffers,light,1,overlay);
        for(String axis:MODELS) draw("item_"+axis,stack,buffers,15728880,1,overlay);
    }
    @Override public ResourceLocation func_110775_a(SculptureCube cube){return SKIN;}
    @Override public boolean func_225626_a_(SculptureCube cube,ClippingHelper camera,double x,double y,double z) {
        return cube.func_70112_a(cube.func_70092_e(x,y,z))&&camera.func_228957_a_(PropRendering.bounds(cube,1,cube.func_174813_aQ()).func_186662_g(cube.func_213311_cf()));
    }
    @Override public void func_225623_a_(SculptureCube cube,float yaw,float partial,MatrixStack stack,IRenderTypeBuffer buffers,int light) {
        PropPose pose=PropRendering.pose(cube,partial);
        Quaternion rotation=pose==null?Rotations.upright(yaw):pose.rotation;
        float alpha=cube.isFizzling()?Math.max(0,1-cube.getFizzleTicks()/(float)Math.max(1,cube.maxFizzleTime)):1;
        stack.func_227860_a_();
        try {
            PropRendering.worldFrame(cube,stack);
            stack.func_227861_a_(0,cube.func_213302_cg()*.5,0);
            stack.func_227860_a_();
            stack.func_227863_a_(rotation);
            stack.func_227862_a_(cube.func_213311_cf()/.75f,cube.func_213302_cg()/.75f,cube.func_213311_cf()/.75f);
            stack.func_227861_a_(-.5,-.375,-.5);
            draw("body",stack,buffers,light,alpha);
            stack.func_227865_b_();
            Vector3d feet=pose==null?PropPose.vanillaFeet(cube,partial):PropRendering.feet(cube,pose,partial);
            Vector3d pivot=feet.func_72441_c(0,cube.func_213302_cg()*.5,0);
            Vector3d camera=field_76990_c.field_217783_c.func_216785_c().func_178788_d(pivot);
            float scale=Math.max(cube.func_213311_cf(),cube.func_213302_cg())/.75f;
            GelCoating previous=PropGelTextures.set(GelCoating.EMPTY);
            try {
                for(int axis=0;axis<3;axis++) for(int cross=0;cross<2;cross++) {
                    Vector3d along=CubeAxes.axis(axis);
                    stack.func_227860_a_();
                    stack.func_227863_a_(new Vector3f(along).func_229187_a_((float)CubeAxes.roll(axis,camera)+cross*90));
                    stack.func_227862_a_(scale,scale,scale);stack.func_227861_a_(-.5,-.375,-.5);
                    draw(MODELS[axis],stack,buffers,15728880,alpha);
                    stack.func_227865_b_();
                }
            } finally {PropGelTextures.set(previous);}
        } finally {stack.func_227865_b_();}
    }
    private static void draw(String name,MatrixStack stack,IRenderTypeBuffer buffers,int light,float alpha) {
        draw(name,stack,buffers,light,alpha,OverlayTexture.field_229196_a_);
    }
    private static void draw(String name,MatrixStack stack,IRenderTypeBuffer buffers,int light,float alpha,int overlay) {
        java.util.List<BakedQuad> quads=BAKED.get(name);
        RenderType layer=!name.equals("body")?SculptureAxisLayer.TYPE:alpha<1?RenderType.func_228642_d_(SKIN):RenderType.func_228638_b_(SKIN);
        IVertexBuilder vertices=buffers.getBuffer(layer);
        for(BakedQuad quad:quads) {
            int[] data=quad.func_178209_a();int stride=data.length/4;TextureAtlasSprite sprite=quad.func_187508_a();
            Vector3f normal=new Vector3f(Vector3d.func_237491_b_(quad.func_178210_d().func_176730_m()));normal.func_229188_a_(stack.func_227866_c_().func_227872_b_());
            for(int i=0;i<4;i++) {
                int offset=i*stride;
                float u=(Float.intBitsToFloat(data[offset+4])-sprite.func_94209_e())/(sprite.func_94212_f()-sprite.func_94209_e());
                float v=(Float.intBitsToFloat(data[offset+5])-sprite.func_94206_g())/(sprite.func_94210_h()-sprite.func_94206_g());
                vertices.func_227888_a_(stack.func_227866_c_().func_227870_a_(),Float.intBitsToFloat(data[offset]),Float.intBitsToFloat(data[offset+1]),Float.intBitsToFloat(data[offset+2]))
                    .func_225586_a_(255,255,255,Math.round(alpha*255)).func_225583_a_(u,v)
                    .func_227891_b_(overlay).func_227886_a_(light)
                    .func_225584_a_(normal.func_195899_a(),normal.func_195900_b(),normal.func_195902_c()).func_181675_d();
            }
        }
    }
}
