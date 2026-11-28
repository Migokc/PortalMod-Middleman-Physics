package dev.sableprops.mixin;

import dev.sableprops.client.PropGelTextures;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.client.render.RedirectionCubeRenderTypes", remap = false)
abstract class RedirectionGelRenderMixin {
    @ModifyVariable(method = {"opaqueCutout", "translucentOverlay"}, at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation sableprops$coatCubeSkin(ResourceLocation texture) {
        return PropGelTextures.texture(texture);
    }
}
