package dev.sableprops.mixin;

import dev.sableprops.client.PortalSnapshots;
import dev.sableprops.client.PortalViewProfiler;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.math.vector.Matrix4f;

@Pseudo
@Mixin(targets="net.mcreator.portalmodmod.client.worldportal.WorldPortalRenderer",remap=false)
abstract class WorldPortalSnapshotsMixin {
    @Redirect(method={"renderFarSide","captureView"},at=@At(value="NEW",target="(Lit/unimi/dsi/fastutil/objects/ObjectList;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"),require=0)
    private static ObjectArrayList<Object> sableprops$reuseSnapshot(ObjectList<?> source) {return PortalSnapshots.copy(source);}
    @Inject(method="renderFarSide",at=@At("HEAD"),require=0)
    private static void sableprops$viewKind(Minecraft game,ClientWorld world,@Coerce Object end,@Coerce Object other,@Coerce Object mirror,
        MatrixStack stack,ActiveRenderInfo camera,Matrix4f projection,float partial,long time,Framebuffer outer,Framebuffer target,int[] scissor,CallbackInfo info) {
        PortalViewProfiler.context(mirror==null?"world portal":"reflection");
    }
    @Inject(method="renderFarSide",at=@At("RETURN"),require=0)
    private static void sableprops$endKind(CallbackInfo info) {PortalViewProfiler.leaveContext();}
    @Inject(method="captureView",at=@At("HEAD"),require=0)
    private static void sableprops$capture(Object key,Runnable frame,CallbackInfo info) {PortalViewProfiler.context("capture");}
    @Inject(method="captureView",at=@At("RETURN"),require=0)
    private static void sableprops$endCapture(CallbackInfo info) {PortalViewProfiler.leaveContext();}
}
