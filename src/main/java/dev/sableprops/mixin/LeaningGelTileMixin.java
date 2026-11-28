package dev.sableprops.mixin;

import dev.sableprops.LeaningPanels;
import dev.sableprops.PanelGel;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.AbsorbableTileEntity", remap = false)
abstract class LeaningGelTileMixin extends TileEntity implements PanelGel.Carrier {
    @Unique private final PanelGel sableprops$coating = new PanelGel();

    private LeaningGelTileMixin(TileEntityType<?> type) {
        super(type);
    }

    @Override
    public PanelGel sableprops$gel() {
        return sableprops$coating;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        AxisAlignedBB leaning = sableprops$coating.isEmpty() ? null : LeaningPanels.renderBounds(func_195044_w(), func_174877_v());
        return leaning == null ? super.getRenderBoundingBox() : leaning;
    }

    @Inject(method = "func_189515_b", at = @At("RETURN"))
    private void sableprops$write(CompoundNBT nbt, CallbackInfoReturnable<CompoundNBT> info) {
        sableprops$coating.write(info.getReturnValue());
    }

    @Inject(method = "func_230337_a_", at = @At("RETURN"))
    private void sableprops$read(BlockState state, CompoundNBT nbt, CallbackInfo info) {
        sableprops$coating.read(nbt);
        sableprops$track();
    }

    @Inject(method = "onLoad", at = @At("RETURN"))
    private void sableprops$loaded(CallbackInfo info) {
        sableprops$track();
    }

    @Unique
    private void sableprops$track() {
        TileEntity tile = (TileEntity) (Object) this;
        if (tile.func_145831_w() != null) {
            LeaningPanels.track(tile.func_145831_w(), tile.func_174877_v(), sableprops$coating);
        }
    }
}
