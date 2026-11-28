package dev.sableprops.mixin;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=LightTexture.class,remap=false)
public interface LightmapImageAccess {
    @Accessor("field_205111_b") NativeImage sableprops$lightmapImage();
}
