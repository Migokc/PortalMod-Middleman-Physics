package dev.sableprops.client;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;

/** Screen-space coverage fade: preserve native depth, lighting and layer ordering. */
final class EditorFadeBuffer implements IRenderTypeBuffer {
    private static final Map<RenderType,ResourceLocation> TEXTURES=new WeakHashMap<>();
    private final IRenderTypeBuffer original;
    private final float alpha;
    EditorFadeBuffer(IRenderTypeBuffer original,float alpha) {this.original=original;this.alpha=alpha;}
    @Override public IVertexBuilder getBuffer(RenderType type) {
        ResourceLocation texture=texture(type);
        if(texture!=null&&texture.func_110623_a().contains("glint")) return EMPTY;
        int coverage=Math.max(0,Math.min(64,Math.round(alpha*64)));
        return coverage==0?EMPTY:original.getBuffer(coverage==64?type:CoverageType.of(type,coverage));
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
    static void clear() {TEXTURES.clear();CoverageType.TYPES.clear();}
    private static final class CoverageType extends RenderType {
        private static final Map<RenderType,RenderType[]> TYPES=new java.util.HashMap<>();
        private CoverageType(RenderType source,int coverage,java.nio.ByteBuffer mask) {
            super("sableprops_editor_avatar_"+coverage,source.func_228663_p_(),source.func_228664_q_(),source.func_228662_o_(),source.func_228665_s_(),source.func_228664_q_()==7,
                ()->{
                    source.func_228547_a_();
                    org.lwjgl.opengl.GL11.glPushClientAttrib(org.lwjgl.opengl.GL11.GL_CLIENT_PIXEL_STORE_BIT);
                    try {
                        org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_UNPACK_ALIGNMENT,1);
                        org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_UNPACK_ROW_LENGTH,0);
                        org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_UNPACK_SKIP_ROWS,0);
                        org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_UNPACK_SKIP_PIXELS,0);
                        org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_UNPACK_LSB_FIRST,0);
                        org.lwjgl.opengl.GL11.glPolygonStipple(mask);
                    } finally {org.lwjgl.opengl.GL11.glPopClientAttrib();}
                    org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_POLYGON_STIPPLE);
                },()->{org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_POLYGON_STIPPLE);source.func_228549_b_();});
        }
        // RenderState's default equality uses only the name. Distinct materials
        // must remain distinct keys in Minecraft's buffer maps and batch switches.
        @Override public boolean equals(Object other) {return this==other;}
        @Override public int hashCode() {return System.identityHashCode(this);}
        static RenderType of(RenderType source,int coverage) {
            RenderType[] levels=TYPES.computeIfAbsent(source,key->new RenderType[65]);
            if(levels[coverage]==null) levels[coverage]=new CoverageType(source,coverage,mask(coverage));
            return levels[coverage];
        }
        private static java.nio.ByteBuffer mask(int coverage) {
            java.nio.ByteBuffer bitmap=org.lwjgl.BufferUtils.createByteBuffer(128);
            for(int y=0;y<32;y++) for(int x=0;x<32;x++) {
                int rank=0;
                for(int bit=0;bit<3;bit++) {int xb=(x>>bit)&1,yb=(y>>bit)&1;rank=(rank<<2)|((xb^yb)<<1)|yb;}
                if(rank<coverage) {int index=y*4+x/8;bitmap.put(index,(byte)(bitmap.get(index)|(1<<(7-(x&7)))));}
            }
            return bitmap;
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
}
