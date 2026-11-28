package dev.sableprops.mixin;

import dev.sableprops.GunGel;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.moregels.common.paintgun.PaintBlobEntity",remap=false)
abstract class MoreGelsGunWashMixin {
    @Shadow(remap=false) private boolean cleaner;
    @Inject(method="cover",at=@At("HEAD"))
    private void sableprops$washOwnCoating(Entity entity,CallbackInfo info) {
        if(cleaner) GunGel.clearOwn(entity);
    }
}
