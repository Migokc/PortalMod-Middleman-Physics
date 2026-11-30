package dev.sableprops.mixin;
@org.spongepowered.asm.mixin.Mixin(targets="net.minecraft.client.renderer.RenderType$Type",remap=false)
public interface EditorRenderTypeAccess {
    @org.spongepowered.asm.mixin.gen.Accessor("field_228668_S_") net.minecraft.client.renderer.RenderType.State sableprops$editorValue();
}
