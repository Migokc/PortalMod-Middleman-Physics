package dev.sableprops.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderState$TextureState",remap=false)
public interface EditorTextureAccess {
    @org.spongepowered.asm.mixin.gen.Accessor("field_228602_Q_") java.util.Optional<net.minecraft.util.ResourceLocation> sableprops$editorValue();
}
