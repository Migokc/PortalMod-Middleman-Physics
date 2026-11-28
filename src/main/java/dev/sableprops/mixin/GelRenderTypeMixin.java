package dev.sableprops.mixin;

import dev.sableprops.client.PropGelTextures;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = RenderType.class, remap = false)
abstract class GelRenderTypeMixin {
    @ModifyVariable(method = {"func_228634_a_", "func_228638_b_", "func_230167_a_", "func_239266_b_",
        "func_228642_d_", "func_230168_b_", "func_228646_f_"}, at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation sableprops$useCoatedSkin(ResourceLocation texture) {
        return PropGelTextures.texture(texture);
    }
}
