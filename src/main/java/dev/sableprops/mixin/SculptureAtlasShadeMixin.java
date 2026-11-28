package dev.sableprops.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.RenderType;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep native atlas batching/ordering, but interpolate its per-vertex AO. */
@Mixin(value=RenderType.class, remap=false)
abstract class SculptureAtlasShadeMixin {
    @Unique private int sableprops$previousShade;
    @Inject(method="func_228631_a_",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/WorldVertexBufferUploader;func_181679_a(Lnet/minecraft/client/renderer/BufferBuilder;)V"))
    private void sableprops$smoothAtlas(BufferBuilder builder,int x,int y,int z,CallbackInfo info) {
        Object self=this;
        if(self==Atlases.func_228783_h_() || self==Atlases.func_228785_j_()) {
            sableprops$previousShade=GL11.glGetInteger(GL11.GL_SHADE_MODEL);
            RenderSystem.shadeModel(GL11.GL_SMOOTH);
        }
    }
    @Inject(method="func_228631_a_",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/WorldVertexBufferUploader;func_181679_a(Lnet/minecraft/client/renderer/BufferBuilder;)V",shift=At.Shift.AFTER))
    private void sableprops$restoreAtlas(BufferBuilder builder,int x,int y,int z,CallbackInfo info) {
        if(sableprops$previousShade!=0) {
            RenderSystem.shadeModel(sableprops$previousShade);
            sableprops$previousShade=0;
        }
    }
}
