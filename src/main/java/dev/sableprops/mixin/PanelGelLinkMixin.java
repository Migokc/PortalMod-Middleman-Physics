package dev.sableprops.mixin;

import dev.sableprops.LinkedPanelGel;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelLinkedBlocks", remap = false)
abstract class PanelGelLinkMixin {
    @Shadow @Final private List<Link> links;
    @Shadow private static int[] square(double[] frame) { throw new AssertionError(); }
    @Shadow private static boolean canLandAt(World world, BlockPos pos) { throw new AssertionError(); }
    @Unique private Link sableprops$landing;
    @Unique private int[] sableprops$landingTurn;

    @Inject(method = "refusal", at = @At("HEAD"), cancellable = true)
    private static void sableprops$allowGelLinks(World world, BlockPos pos, CallbackInfoReturnable<String> info) {
        if (world.func_180495_p(pos).func_177230_c() instanceof AbstractGelBlock) {
            info.setReturnValue(null);
        }
    }

    @Inject(method = "lift", at = @At("HEAD"))
    private void sableprops$liftGelAfterBacking(AnimatedPanelTileEntity panel, CallbackInfo info) {
        LinkedPanelGel.adoptAtRest(panel);
        links.sort(Comparator.comparing(LinkedPanelGel::isGel));
    }

    @Inject(method = "land", at = @At("HEAD"))
    private void sableprops$landGelAfterBacking(CallbackInfo info) {
        links.sort(Comparator.comparing(LinkedPanelGel::isGel));
    }

    @Redirect(method = "land", at = @At(value = "INVOKE", ordinal = 0, target = "Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private Object sableprops$landingLink(Iterator<?> iterator) {
        Link link = (Link) iterator.next();
        sableprops$landing = link;
        return link;
    }

    @Redirect(method = "land", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/PanelLinkedBlocks;square([D)[I"))
    private int[] sableprops$landingAxes(double[] frame) {
        sableprops$landingTurn = square(frame);
        return sableprops$landingTurn;
    }

    @Redirect(method = "land", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/PanelLinkedBlocks;canLandAt(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean sableprops$gelNeedsBacking(World world, BlockPos pos) {
        if (!canLandAt(world, pos)) {
            return false;
        }
        if (!LinkedPanelGel.isGel(sableprops$landing)) {
            return true;
        }
        BlockState existing = world.func_180495_p(pos);
        if (!existing.func_196958_f() && existing.func_177230_c() != sableprops$landing.getState().func_177230_c()) {
            return false;
        }
        BlockState gel = LinkedPanelGel.rotate(sableprops$landing.getState(), sableprops$landingTurn);
        for (Direction side : Direction.values()) {
            if (gel.func_177229_b(AbstractGelBlock.STATES.get(side))
                && !AbstractGelBlock.isValidFace(side.func_176734_d(), world, pos.func_177972_a(side))) {
                return false;
            }
        }
        return true;
    }

    @Redirect(method = "land", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_175655_b(Lnet/minecraft/util/math/BlockPos;Z)Z"))
    private boolean sableprops$keepExistingGelFaces(World world, BlockPos pos, boolean drop) {
        return !LinkedPanelGel.isGel(sableprops$landing) && world.func_175655_b(pos, drop);
    }

    @Redirect(method = "land", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_180501_a(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"))
    private boolean sableprops$mergeLandingGel(World world, BlockPos pos, BlockState state, int flags) {
        BlockState placed = LinkedPanelGel.isGel(sableprops$landing) ? LinkedPanelGel.mergeFaces(state, world.func_180495_p(pos)) : state;
        return world.func_180501_a(pos, placed, flags);
    }

    @Inject(method = "land", at = @At("RETURN"))
    private void sableprops$clearLandingLink(CallbackInfo info) {
        sableprops$landing = null;
        sableprops$landingTurn = null;
    }

    @Inject(method = "rotate", at = @At("HEAD"), cancellable = true)
    private static void sableprops$rotateGelFaces(BlockState state, int[] turn, CallbackInfoReturnable<BlockState> info) {
        if (state.func_177230_c() instanceof AbstractGelBlock) {
            info.setReturnValue(LinkedPanelGel.rotate(state, turn));
        }
    }
}
