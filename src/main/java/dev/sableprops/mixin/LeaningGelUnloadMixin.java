package dev.sableprops.mixin;

import dev.sableprops.PanelGel;
import dev.sableprops.PanelMotion;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntity.class, remap = false)
abstract class LeaningGelUnloadMixin {
    @Inject(method = {"func_145843_s", "onChunkUnloaded"}, at = @At("HEAD"))
    private void sableprops$removeBoard(CallbackInfo info) {
        TileEntity tile = (TileEntity) (Object) this;
        if (tile instanceof PanelGel.Carrier && ModList.get().isLoaded("portalmod_mod") && tile.func_145831_w() != null) {
            PanelMotion.remove(tile.func_145831_w(), tile.func_174877_v());
        }
    }
}
