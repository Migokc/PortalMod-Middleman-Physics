package dev.sableprops.mixin;
import dev.sableprops.GunGel;
import dev.sableprops.PropAccess;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="ua.axolotl.portalmodadditions.entity.GelBallEntity",remap=false)
abstract class AdditionsGunCleanserMixin {
    @Inject(method="applyGelToEntity",at=@At("HEAD"),cancellable=true)
    private void sableprops$washProp(Entity entity,Block gel,CallbackInfo info) {
        if(entity instanceof PropAccess&&GunGel.cleanser(gel)) {GunGel.wash(entity);info.cancel();}
        else if(entity instanceof PropAccess) {
            dev.sableprops.GelType type=dev.sableprops.GelType.surface(gel);
            if(type!=dev.sableprops.GelType.NONE) ((PropAccess)entity).sableprops$applyGel(type,type.rgb());
        }
    }
}
