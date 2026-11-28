package dev.sableprops.mixin;

import dev.sableprops.ModSettings;
import dev.sableprops.client.PortalViewWork;
import dev.sableprops.client.RenderViewCulling;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=PortalRenderer.class,remap=false)
abstract class PortalPreparationMixin {
    @Redirect(method="renderPortal",at=@At(value="NEW",target="()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"),require=0)
    private it.unimi.dsi.fastutil.objects.ObjectArrayList<Object> sableprops$reuseChunkSnapshot() {return dev.sableprops.client.PortalSnapshots.empty();}
    @Redirect(method="renderPortals",at=@At(value="INVOKE",target="Lnet/minecraft/client/world/ClientWorld;func_217416_b()Ljava/lang/Iterable;"),require=0)
    private Iterable<Entity> sableprops$reusePortalList(ClientWorld world) { return PortalViewWork.portals(world); }
    // Optional: some unpatched PortalMod builds have no CPU opening-occlusion helper.
    @Inject(method="portalOpeningFullyOccluded",at=@At("HEAD"),cancellable=true,require=0)
    private void sableprops$reuseOpeningGeometry(PortalEntity portal,ActiveRenderInfo camera,CallbackInfoReturnable<Boolean> info) {
        if(ModSettings.optimizedPortals() && RenderViewCulling.depth()<=1 && !Boolean.getBoolean("portalmod.portalProfiler"))
            info.setReturnValue(PortalViewWork.hidden(portal,camera));
    }
}
