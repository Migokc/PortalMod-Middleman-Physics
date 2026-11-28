package dev.sableprops.mixin;

import dev.sableprops.PanelGel;
import net.minecraft.item.ItemUseContext;
import net.minecraft.item.BlockItem;
import net.minecraft.util.ActionResultType;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.gel.container.EmptyGelContainer;
import net.portalmod.common.sorted.gel.container.GelContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {BlockItem.class, GelContainer.class, EmptyGelContainer.class}, remap = false)
abstract class PanelGelItemMixin {
    @Inject(method = "func_195939_a", at = @At("HEAD"), cancellable = true)
    private void sableprops$useVisiblePlate(ItemUseContext context, CallbackInfoReturnable<ActionResultType> info) {
        if (context.func_195999_j() != null && ModList.get().isLoaded("portalmod_mod") && PanelGel.handles(context.func_195996_i())) {
            ActionResultType result = PanelGel.use(context.func_195999_j(), context.func_221531_n());
            if (result != ActionResultType.PASS) {
                info.setReturnValue(result);
                return;
            }
            if (PanelGel.ownsSplashFace(context.func_195991_k(), context.func_195995_a(), context.func_196000_l())) {
                info.setReturnValue(ActionResultType.FAIL);
            }
        }
    }
}
