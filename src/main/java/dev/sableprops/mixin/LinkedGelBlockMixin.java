package dev.sableprops.mixin;

import dev.sableprops.PanelMotion;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbstractGelBlock.class, remap = false)
abstract class LinkedGelBlockMixin {
    @Inject(method = "isValidFace", at = @At("HEAD"), cancellable = true)
    private static void sableprops$housingSupportsGel(Direction face, World world, BlockPos backing,
        CallbackInfoReturnable<Boolean> info) {
        if (ModList.get().isLoaded("portalmod_mod")) {
            Boolean supported = PanelMotion.housingGelFace(face, world, backing);
            if (supported != null) info.setReturnValue(supported);
        }
    }

    @Redirect(method = "func_220069_a", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/gel/AbstractGelBlock;isValidFace(Lnet/minecraft/util/Direction;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean sableprops$keepLandedGel(Direction face, World world, BlockPos backing) {
        return AbstractGelBlock.isValidFace(face, world, backing)
            || ModList.get().isLoaded("portalmod_mod") && PanelMotion.isLinkedGelCell(world, backing.func_177972_a(face), backing);
    }
}
