package dev.sableprops.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderType$State",remap=false)
public interface EditorRenderStateAccess {
    @org.spongepowered.asm.mixin.gen.Accessor("field_228677_a_") net.minecraft.client.renderer.RenderState.TextureState sableprops$editorValue();
}
