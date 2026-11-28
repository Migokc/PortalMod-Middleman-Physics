package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import dev.sableprops.PanelGel;
import dev.sableprops.LinkedPanelGel;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.AnimatedPanelTileEntity", remap = false)
abstract class AnimatedPanelTileMixin implements PanelGel.Carrier, LinkedPanelGel.Owner {
    @Shadow abstract void linksChanged();
    @Unique private final PanelMotion.Clock sableprops$collisionClock = new PanelMotion.Clock();
    @Unique private final PanelGel sableprops$panelGel = new PanelGel();

    @Override
    public PanelGel sableprops$gel() {
        return sableprops$panelGel;
    }

    @Override
    public void sableprops$syncLinks() {
        linksChanged();
    }

    @Inject(method = "func_189515_b", at = @At("RETURN"))
    private void sableprops$writeGel(CompoundNBT data, CallbackInfoReturnable<CompoundNBT> info) {
        sableprops$panelGel.write(info.getReturnValue());
    }

    @Inject(method = "func_230337_a_", at = @At("RETURN"))
    private void sableprops$readGel(BlockState state, CompoundNBT data, CallbackInfo info) {
        sableprops$panelGel.read(data);
    }

    @Inject(method = "func_73660_a", at = @At("RETURN"))
    private void sableprops$animateCollision(CallbackInfo info) {
        sableprops$collisionClock.tick((AnimatedPanelTileEntity) (Object) this);
    }

    @Inject(method = {"func_145843_s", "onChunkUnloaded"}, at = @At("HEAD"))
    private void sableprops$removeCollision(CallbackInfo info) {
        AnimatedPanelTileEntity panel = (AnimatedPanelTileEntity) (Object) this;
        PanelMotion.remove(panel.func_145831_w(), panel.func_174877_v());
    }
}
