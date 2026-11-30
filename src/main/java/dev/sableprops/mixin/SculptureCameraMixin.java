package dev.sableprops.mixin;

import dev.sableprops.Sculpture;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ActiveRenderInfo.class, remap = false)
abstract class SculptureCameraMixin {
    @org.spongepowered.asm.mixin.Shadow protected abstract void func_216775_b(double x,double y,double z);
    @org.spongepowered.asm.mixin.Shadow protected abstract void func_216776_a(float yaw,float pitch);
    @org.spongepowered.asm.mixin.injection.Inject(method="func_216772_a",at=@At("RETURN"))
    private void sableprops$editorCamera(IBlockReader world,net.minecraft.entity.Entity entity,boolean thirdPerson,boolean inverse,float partial,
        org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
        dev.sableprops.client.SculptureScreen editor=dev.sableprops.client.SculptureEditor.current();
        if(editor!=null&&editor.ownsCamera(entity)) {
            dev.sableprops.SculptureCamera camera=editor.cameraState();
            func_216776_a(camera.yaw,camera.pitch);
            func_216775_b(camera.position.field_72450_a,camera.position.field_72448_b,camera.position.field_72449_c);
        }
    }

    @Redirect(method = "func_216779_a", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/IBlockReader;func_217299_a(Lnet/minecraft/util/math/RayTraceContext;)Lnet/minecraft/util/math/BlockRayTraceResult;"))
    private BlockRayTraceResult sableprops$cameraHitsSculptures(IBlockReader reader, RayTraceContext ray) {
        BlockRayTraceResult hit = reader.func_217299_a(ray);
        return reader instanceof World ? Sculpture.mergeRaycastHit((World) reader, ray, hit) : hit;
    }
}
