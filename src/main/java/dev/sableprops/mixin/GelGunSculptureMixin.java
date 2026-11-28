package dev.sableprops.mixin;

import dev.sableprops.GunGel;
import dev.sableprops.Sculpture;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"ua.axolotl.portalmodadditions.entity.GelBallEntity","net.moregels.common.paintgun.PaintBlobEntity"},remap=false)
abstract class GelGunSculptureMixin extends Entity {
    @Shadow(remap=false) private Block gel;
    @Shadow(remap=false) private double spread;
    @Shadow(remap=false) protected abstract void func_70227_a(RayTraceResult hit);
    private GelGunSculptureMixin(EntityType<?> type,World world) {super(type,world);}
    @Inject(method="func_70071_h_",at=@At("HEAD"),cancellable=true)
    private void sableprops$hitVisibleSculpture(CallbackInfo info) {
        Sculpture.Hit hit=GunGel.impact(this);
        if(hit!=null) {func_70227_a(hit);info.cancel();}
    }
    @Inject(method={"paint","splash"},at=@At("HEAD"),cancellable=true,require=0)
    private void sableprops$paintTiles(BlockRayTraceResult hit,CallbackInfo info) {
        if(hit instanceof Sculpture.Hit) {GunGel.paint((Sculpture.Hit)hit,gel,spread,this);info.cancel();}
    }
    @Redirect(method="func_70227_a",at=@At(value="INVOKE",target="Lnet/minecraft/world/World;func_180495_p(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"),require=0)
    private BlockState sableprops$hitMaterial(World world,BlockPos pos,RayTraceResult result) {
        if(result instanceof Sculpture.Hit) {
            Sculpture.Hit hit=(Sculpture.Hit)result;
            return hit.tile.displayMaterial(hit.square);
        }
        return world.func_180495_p(pos);
    }
}
