package dev.sableprops.mixin;
import dev.sableprops.GelType;
import dev.sableprops.GunGel;
import dev.sableprops.MoreGelsCoat;
import dev.sableprops.PropAccess;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.moregels.common.coat.GelCoats",remap=false)
abstract class MoreGelsCleanserMixin {
    @Inject(method="set(Lnet/minecraft/entity/Entity;Lnet/minecraft/block/Block;)Z",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$washProp(Entity entity,Block gel,CallbackInfoReturnable<Boolean> info) {
        if(!(entity instanceof PropAccess)||entity.field_70170_p.field_72995_K) return;
        if(GunGel.cleanser(gel)) {GunGel.wash(entity);info.setReturnValue(true);return;}
        sableprops$coverWithOwn(entity,gel);
    }
    // More Gels 1.3.3+ routes every coat, the Block overload included, through
    // the GelMix entry point; a plain covered gel becomes our coating too.
    @Inject(method="set(Lnet/minecraft/entity/Entity;Lnet/moregels/common/mix/GelMix;)Z",at=@At("HEAD"),cancellable=true,require=0)
    private static void sableprops$ownCoatFromMix(Entity entity,@Coerce Object mix,CallbackInfoReturnable<Boolean> info) {
        if(entity instanceof PropAccess&&!entity.field_70170_p.field_72995_K) {
            if(MoreGelsCoat.cleanserMix(mix)) {GunGel.wash(entity);info.setReturnValue(true);return;}
            GelType gel=MoreGelsCoat.coveredMix(mix);
            if(gel!=GelType.NONE) ((PropAccess)entity).sableprops$applyGel(gel,gel.rgb());
        }
    }
    private static void sableprops$coverWithOwn(Entity entity,Block gel) {
        GelType covered=MoreGelsCoat.covered(gel);
        if(covered!=GelType.NONE) ((PropAccess)entity).sableprops$applyGel(covered,covered.rgb());
    }
    // set(null) is also used for native coat synchronization. Only explicit wash
    // requests should remove our independent coating.
    @Inject(method="wash",at=@At("HEAD"))
    private static void sableprops$explicitWash(Entity entity,CallbackInfoReturnable<Boolean> info) {
        GunGel.clearOwn(entity);
    }
}
