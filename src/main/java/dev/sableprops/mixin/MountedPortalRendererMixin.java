package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.MountedPortalFrame;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.client.render.Shader;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PortalRenderer.class, remap = false)
abstract class MountedPortalRendererMixin {
    @Inject(method = "getModelMatrix", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountMatrix(PortalEntity portal, ActiveRenderInfo camera, float offset, CallbackInfoReturnable<Matrix4f> info) {
        MountedPortalFrame frame = MountedPortalFrame.get(portal);
        if (frame != null) {
            Vector3d center = portal.func_213303_ch();
            Vector3d towardCamera = camera.func_216785_c().func_178788_d(center).func_72432_b();
            Vector3d origin = center.func_178787_e(towardCamera.func_186678_a(offset))
                .func_178788_d(frame.normal.func_186678_a(.0009));
            MatrixStack model = new MatrixStack();
            model.func_227861_a_(origin.field_72450_a, origin.field_72448_b, origin.field_72449_c);
            model.func_227863_a_(frame.rotation());
            model.func_227861_a_(-.5, -1, 0);
            info.setReturnValue(model.func_227866_c_().func_227870_a_());
        }
    }

    @Inject(method = "setupShaderClipPlane", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountedClipPlane(Shader shader, PortalEntity portal, CallbackInfo info) {
        MountedPortalFrame frame = MountedPortalFrame.get(portal);
        if (frame != null) {
            Vector3d center = portal.func_213303_ch();
            shader.bind().setInt("clipPlaneEnabled", 1)
                .setFloat("clipVec", (float) frame.normal.field_72450_a, (float) frame.normal.field_72448_b, (float) frame.normal.field_72449_c)
                .setFloat("clipPos", (float) center.field_72450_a, (float) center.field_72448_b, (float) center.field_72449_c);
            info.cancel();
        }
    }
}
