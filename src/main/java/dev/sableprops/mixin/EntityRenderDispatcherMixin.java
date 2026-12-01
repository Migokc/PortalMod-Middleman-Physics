package dev.sableprops.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.GelCoating;
import dev.sableprops.MoreGelsCoat;
import dev.sableprops.PropAccess;
import dev.sableprops.PropPose;
import dev.sableprops.PropGeometry;
import dev.sableprops.Rotations;
import dev.sableprops.client.PropRendering;
import dev.sableprops.client.PropGelTextures;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.LivingRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IWorldReader;
import net.portalmod.common.sorted.cube.Cube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityRendererManager.class, remap = false)
abstract class EntityRenderDispatcherMixin {
    @ModifyVariable(method="func_229084_a_",at=@At("HEAD"),argsOnly=true)
    private IRenderTypeBuffer sableprops$fadeEditorPlayer(IRenderTypeBuffer buffers,Entity entity,double x,double y,double z,float yaw,float partial,MatrixStack stack,IRenderTypeBuffer original,int light) {
        return dev.sableprops.client.SculptureEditor.fade(entity,buffers);
    }

    @Unique private static final ResourceLocation SABLEPROPS_RADIO = new ResourceLocation("portalmodbetterstuff", "radio");
    @Unique private static final ResourceLocation SABLEPROPS_ADDITIONS_RADIO = new ResourceLocation("portalmodadditions", "radio");

    @Inject(method = "func_229084_a_", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lcom/mojang/blaze3d/matrix/MatrixStack;func_227861_a_(DDD)V"))
    private void sableprops$placeModel(Entity entity, double x, double y, double z, float yaw,
        float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light, CallbackInfo info) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        if (pose != null) {
            Vector3d shift = PropRendering.feet(entity, pose, partialTick).func_178788_d(PropPose.vanillaFeet(entity, partialTick));
            matrix.func_227861_a_(shift.field_72450_a, shift.field_72448_b, shift.field_72449_c);
        }
    }

    @Inject(method="func_229084_a_",at=@At(value="INVOKE",ordinal=0,shift=At.Shift.AFTER,
        target="Lcom/mojang/blaze3d/matrix/MatrixStack;func_227861_a_(DDD)V"))
    private void sableprops$captureUnscaledRoot(Entity entity,double x,double y,double z,float yaw,
        float partialTick,MatrixStack matrix,IRenderTypeBuffer buffers,int light,CallbackInfo info) {
        PropRendering.begin(entity,matrix);
    }

    @Redirect(method = "func_229084_a_", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;func_225623_a_(Lnet/minecraft/entity/Entity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V"))
    private <E extends Entity> void sableprops$rotateRadio(EntityRenderer<E> renderer, E entity, float yaw,
        float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        GelCoating previous = PropGelTextures.set(entity instanceof PropAccess
            ? MoreGelsCoat.coating(entity, ((PropAccess) entity).sableprops$coating()) : GelCoating.EMPTY);
        try {
            sableprops$renderProp(renderer, entity, yaw, partialTick, matrix, buffers, light);
        } finally {
            PropGelTextures.set(previous);
            PropRendering.end(entity,matrix);
        }
    }

    @Unique
    private <E extends Entity> void sableprops$renderProp(EntityRenderer<E> renderer, E entity, float yaw,
        float partialTick, MatrixStack matrix, IRenderTypeBuffer buffers, int light) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        ResourceLocation type = entity.func_200600_R().getRegistryName();
        boolean oldRadio = SABLEPROPS_RADIO.equals(type);
        boolean standalone = (entity instanceof Cube || SABLEPROPS_ADDITIONS_RADIO.equals(type))
            && !(renderer instanceof LivingRenderer)&&!(entity instanceof dev.sableprops.SculptureCube);
        if (pose == null || (!oldRadio && !standalone)) {
            renderer.func_225623_a_(entity, yaw, partialTick, matrix, buffers, light);
            return;
        }
        matrix.func_227860_a_();
        try {
            Quaternion rotation = new Quaternion(pose.rotation);
            if (oldRadio) {
                // PortalMod Extra's radio renderer takes its yaw from the render call.
                rotation.func_195890_a(Rotations.upright(0));
            } else {
                // Standalone cube renderers apply entity yaw themselves, outside LivingRenderer.
                Quaternion vanilla = Rotations.upright(MathHelper.func_219805_h(partialTick, entity.field_70126_B, entity.field_70177_z));
                vanilla.func_195892_e();
                rotation.func_195890_a(vanilla);
            }
            PropRendering.rotate(entity, matrix, rotation, partialTick);
            renderer.func_225623_a_(entity, oldRadio ? 0 : yaw, partialTick, matrix, buffers, light);
        } finally {
            matrix.func_227865_b_();
        }
    }

    @Inject(method = "func_229093_a_", at = @At("TAIL"))
    private void sableprops$physicsHitbox(MatrixStack matrix, IVertexBuilder vertices, Entity entity,
        float partialTick, CallbackInfo info) {
        PropPose pose = PropRendering.pose(entity, partialTick);
        if (pose != null) {
            matrix.func_227860_a_();
            matrix.func_227861_a_(0, entity.func_213302_cg() * 0.5, 0);
            matrix.func_227863_a_(pose.rotation);
            WorldRenderer.func_228430_a_(matrix, vertices, PropGeometry.localBox(entity),
                0.2f, 0.9f, 1f, 1f);
            matrix.func_227865_b_();
        }
    }

    @ModifyVariable(method = "func_229096_a_", at = @At("STORE"), ordinal = 1)
    private static double sableprops$shadowHeight(double y, MatrixStack matrix, IRenderTypeBuffer buffers, Entity entity,
        float opacity, float partialTick, IWorldReader world, float radius) {
        return PropRendering.pose(entity, partialTick) == null ? y : y + 0.02;
    }
}
