package dev.sableprops.client;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;

/** Fade the skin, equipment and layers together, preserving each layer's texture. */
final class EditorFadeBuffer implements IRenderTypeBuffer {
    private static final Map<RenderType,ResourceLocation> TEXTURES=new WeakHashMap<>();
    private final IRenderTypeBuffer original;
    private final float alpha;
    EditorFadeBuffer(IRenderTypeBuffer original,float alpha) {this.original=original;this.alpha=alpha;}
    @Override public IVertexBuilder getBuffer(RenderType type) {
        ResourceLocation texture=texture(type);
        if(texture!=null&&texture.func_110623_a().contains("glint")) return EMPTY;
        IVertexBuilder target=original.getBuffer(texture==null?type:FadeType.of(type,texture));
        return new FadeVertex(target,alpha);
    }
    private static ResourceLocation texture(RenderType type) {
        if(TEXTURES.containsKey(type)) return TEXTURES.get(type);
        ResourceLocation result=null;
        if(type instanceof dev.sableprops.mixin.EditorRenderTypeAccess) {
            Object state=((dev.sableprops.mixin.EditorRenderTypeAccess)type).sableprops$editorValue();
            Object layer=((dev.sableprops.mixin.EditorRenderStateAccess)state).sableprops$editorValue();
            result=((dev.sableprops.mixin.EditorTextureAccess)layer).sableprops$editorValue().orElse(null);
        }
        TEXTURES.put(type,result);return result;
    }
    static void clear() {TEXTURES.clear();FadeType.TYPES.clear();}
    private static final class FadeType extends net.minecraft.client.renderer.RenderState {
        private static final Map<RenderType,RenderType> TYPES=new java.util.HashMap<>();
        private FadeType(){super("sableprops_editor_avatar",()->{},()->{});}
        static RenderType of(RenderType source,ResourceLocation texture) {
            return TYPES.computeIfAbsent(source,key->RenderType.func_228632_a_("sableprops_editor_avatar",
                source.func_228663_p_(),source.func_228664_q_(),256,
                RenderType.State.func_228694_a_().func_228724_a_(new TextureState(texture,false,false))
                    .func_228726_a_(field_228515_g_).func_228716_a_(source==SculptureAxisLayer.TYPE?field_228533_y_:field_228532_x_)
                    .func_228713_a_(new AlphaState(.003921569f)).func_228714_a_(field_228491_A_)
                    .func_228719_a_(source==SculptureAxisLayer.TYPE?field_228529_u_:field_228528_t_).func_228722_a_(field_228530_v_)
                    .func_228727_a_(new WriteMaskState(true,false)).func_228728_a_(false)));
        }
    }
    private static final IVertexBuilder EMPTY=new IVertexBuilder() {
        public IVertexBuilder func_225582_a_(double x,double y,double z){return this;}
        public IVertexBuilder func_225586_a_(int r,int g,int b,int a){return this;}
        public IVertexBuilder func_225583_a_(float u,float v){return this;}
        public IVertexBuilder func_225585_a_(int u,int v){return this;}
        public IVertexBuilder func_225587_b_(int u,int v){return this;}
        public IVertexBuilder func_225584_a_(float x,float y,float z){return this;}
        public void func_181675_d(){}
    };
    private static final class FadeVertex implements IVertexBuilder {
        private final IVertexBuilder target;private final float alpha;
        FadeVertex(IVertexBuilder target,float alpha){this.target=target;this.alpha=alpha;}
        public IVertexBuilder func_225582_a_(double x,double y,double z){target.func_225582_a_(x,y,z);return this;}
        public IVertexBuilder func_225586_a_(int r,int g,int b,int a){target.func_225586_a_(r,g,b,Math.round(a*alpha));return this;}
        public IVertexBuilder func_225583_a_(float u,float v){target.func_225583_a_(u,v);return this;}
        public IVertexBuilder func_225585_a_(int u,int v){target.func_225585_a_(u,v);return this;}
        public IVertexBuilder func_225587_b_(int u,int v){target.func_225587_b_(u,v);return this;}
        public IVertexBuilder func_225584_a_(float x,float y,float z){target.func_225584_a_(x,y,z);return this;}
        public void func_181675_d(){target.func_181675_d();}
    }
}
