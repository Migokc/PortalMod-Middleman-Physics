package dev.sableprops.mixin;

import dev.sableprops.SculptureCube;
import net.portalmod.common.sorted.cubedropper.CubeDropperTileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** This cube is represented by a block item, rather than a spawn egg. */
@Mixin(value=CubeDropperTileEntity.class,remap=false)
public abstract class SculptureDropperMixin {
    @Inject(method="dropEgg",at=@At("HEAD"),cancellable=true)
    private void middleman$dropItem(CallbackInfo ci) {
        CubeDropperTileEntity tile=(CubeDropperTileEntity)(Object)this;
        if(tile.getEntityType().orElse(null)!=SculptureCube.type) return;
        if(tile.func_145831_w()!=null) net.minecraft.block.Block.func_180635_a(tile.func_145831_w(),tile.func_174877_v(),SculptureCube.item());
        ci.cancel();
    }
    @Inject(method="onEggClick",at=@At("HEAD"),cancellable=true)
    private void middleman$replaceItem(net.minecraft.item.ItemStack stack,net.minecraft.entity.player.PlayerEntity player,CallbackInfo ci) {
        CubeDropperTileEntity tile=(CubeDropperTileEntity)(Object)this;
        if(tile.getEntityType().orElse(null)!=SculptureCube.type) return;
        if(!(stack.func_77973_b() instanceof net.minecraft.item.SpawnEggItem)) return;
        net.minecraft.entity.EntityType<?> next=((net.minecraft.item.SpawnEggItem)stack.func_77973_b()).func_208076_b(stack.func_77978_p());
        if(!player.field_71075_bZ.field_75098_d) {stack.func_190918_g(1);player.func_191521_c(SculptureCube.item());}
        tile.removeAllEntities();tile.setEntityNBT(next);tile.func_70296_d();ci.cancel();
    }
}
