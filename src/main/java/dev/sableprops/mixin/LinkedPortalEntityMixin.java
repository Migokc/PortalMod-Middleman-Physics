package dev.sableprops.mixin;

import dev.sableprops.LinkedPanelPortals;
import dev.sableprops.LinkedPortalAccess;
import dev.sableprops.AddonSupport;
import dev.sableprops.MountedPortalFrame;
import dev.sableprops.PanelGelPortals;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.world.World;
import net.minecraftforge.fml.ModList;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.OrthonormalBasis;
import net.portalmod.core.math.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PortalEntity.class, remap = false, priority = 1200)
abstract class LinkedPortalEntityMixin implements LinkedPortalAccess {
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_LINKED_PANELS =
        EntityDataManager.func_187226_a(PortalEntity.class, DataSerializers.field_192734_n);
    @Unique private static final DataParameter<CompoundNBT> SABLEPROPS_MOUNTED_FRAME =
        EntityDataManager.func_187226_a(PortalEntity.class, DataSerializers.field_192734_n);
    @Unique private static final String SABLEPROPS_LINKED_SUPPORT = "SablePropsLinkedPanels";
    @Unique private static final String SABLEPROPS_NATIVE_AXES = "SablePropsNativePortalAxes";
    @Unique private CompoundNBT sableprops$lastSupport;
    @Unique private Set<BlockPos> sableprops$owners = Collections.emptySet();
    @Unique private CompoundNBT sableprops$axisTag;
    @Unique private MountedPortalFrame sableprops$axes, sableprops$boundsAxes;

    @Shadow protected abstract void recalculateBoundingBox();

    @Inject(method = "func_70088_a", at = @At("TAIL"))
    private void sableprops$registerLinkedSupport(CallbackInfo info) {
        ((PortalEntity) (Object) this).func_184212_Q().func_187214_a(SABLEPROPS_LINKED_PANELS, new CompoundNBT());
        ((PortalEntity) (Object) this).func_184212_Q().func_187214_a(SABLEPROPS_MOUNTED_FRAME, new CompoundNBT());
    }

    @Override
    public MountedPortalFrame sableprops$mountedFrame() {
        CompoundNBT tag = ((PortalEntity) (Object) this).func_184212_Q().func_187225_a(SABLEPROPS_MOUNTED_FRAME);
        if (tag != sableprops$axisTag) {
            sableprops$axisTag = tag;
            sableprops$axes = MountedPortalFrame.read(tag);
        }
        return sableprops$axes;
    }

    @Override
    public void sableprops$mountedFrame(MountedPortalFrame frame) {
        PortalEntity portal = (PortalEntity) (Object) this;
        CompoundNBT tag = frame.write();
        portal.func_184212_Q().func_187227_b(SABLEPROPS_MOUNTED_FRAME, tag);
        portal.getPersistentData().func_218657_a(SABLEPROPS_NATIVE_AXES, tag);
        recalculateBoundingBox();
    }

    @Inject(method = "onAddedToWorld", at = @At("HEAD"))
    private void sableprops$restoreMount(CallbackInfo info) {
        PortalEntity portal = (PortalEntity) (Object) this;
        if (!portal.field_70170_p.field_72995_K && sableprops$mountedFrame() == null) {
            MountedPortalFrame frame = MountedPortalFrame.read(portal.getPersistentData().func_74775_l(SABLEPROPS_NATIVE_AXES));
            if (frame == null && !AddonSupport.apertureProps() && LinkedPanelPortals.hasMount(portal)) {
                frame = LinkedPanelPortals.savedFrame(portal);
            }
            if (frame != null) {
                sableprops$mountedFrame(frame);
            }
        }
    }

    @Inject(method = "func_70071_h_", at = @At("HEAD"))
    private void sableprops$updateMountedBounds(CallbackInfo info) {
        if (sableprops$boundsAxes != sableprops$mountedFrame()) {
            recalculateBoundingBox();
        }
    }

    @Inject(method = "recalculateBoundingBox", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountBounds(CallbackInfo info) {
        sableprops$boundsAxes = sableprops$mountedFrame();
        if (sableprops$boundsAxes != null) {
            PortalEntity portal = (PortalEntity) (Object) this;
            portal.func_174826_a(sableprops$boundsAxes.bounds(portal.func_213303_ch()));
            info.cancel();
        }
    }

    @Inject(method = "getNormal", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountNormal(CallbackInfoReturnable<Vector3f> info) {
        MountedPortalFrame frame = sableprops$mountedFrame();
        if (frame != null) {
            info.setReturnValue(new Vector3f(frame.normal));
        }
    }

    @Inject(method = "getSourceBasis", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountSource(CallbackInfoReturnable<OrthonormalBasis> info) {
        MountedPortalFrame frame = sableprops$mountedFrame();
        if (frame != null) {
            info.setReturnValue(frame.basis(false));
        }
    }

    @Inject(method = "getDestinationBasis", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountDestination(CallbackInfoReturnable<OrthonormalBasis> info) {
        MountedPortalFrame frame = sableprops$mountedFrame();
        if (frame != null) {
            info.setReturnValue(frame.basis(true));
        }
    }

    @Inject(method = "projectPointOnPortalSurface", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountProjection(Vec3 point, CallbackInfoReturnable<Vec3> info) {
        MountedPortalFrame frame = sableprops$mountedFrame();
        if (frame != null) {
            info.setReturnValue(frame.project(((PortalEntity) (Object) this).func_213303_ch(), point));
        }
    }

    @Inject(method = "getPlanePos", at = @At("HEAD"), cancellable = true)
    private void sableprops$mountPlane(CallbackInfoReturnable<Vec3> info) {
        MountedPortalFrame frame = sableprops$mountedFrame();
        if (frame != null) {
            info.setReturnValue(new Vec3(((PortalEntity) (Object) this).func_213303_ch().func_178787_e(frame.normal.func_186678_a(.001))));
        }
    }

    @Redirect(method = "getCollisionShape", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalEntity;getOpenPortals(Lnet/minecraft/world/World;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<PortalEntity> sableprops$useSculptureCollision(World world, AxisAlignedBB bounds, Predicate<PortalEntity> filter) {
        return PortalEntity.getOpenPortals(world, bounds, filter.and(portal -> MountedPortalFrame.get(portal) == null));
    }

    @Override
    public Set<BlockPos> sableprops$linkedPanels() {
        CompoundNBT current = ((PortalEntity) (Object) this).func_184212_Q().func_187225_a(SABLEPROPS_LINKED_PANELS);
        if (current != sableprops$lastSupport) {
            Set<BlockPos> owners = new LinkedHashSet<>();
            for (long packed : current.func_197645_o("Pos")) {
                owners.add(BlockPos.func_218283_e(packed));
            }
            sableprops$owners = Collections.unmodifiableSet(owners);
            sableprops$lastSupport = current;
        }
        return sableprops$owners;
    }

    @Override
    public void sableprops$linkedPanels(Set<BlockPos> owners) {
        PortalEntity portal = (PortalEntity) (Object) this;
        CompoundNBT support = new CompoundNBT();
        support.func_197644_a("Pos", owners.stream().mapToLong(BlockPos::func_218275_a).sorted().toArray());
        portal.func_184212_Q().func_187227_b(SABLEPROPS_LINKED_PANELS, support);
        portal.getPersistentData().func_218657_a(SABLEPROPS_LINKED_SUPPORT, support);
    }

    @Redirect(method = "func_70071_h_", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/sorted/portal/PortalEntity;survives()Z"))
    private boolean sableprops$checkLinkedSupport(PortalEntity portal) {
        CompoundNBT data = portal.getPersistentData();
        if (sableprops$linkedPanels().isEmpty()) {
            if (data.func_74764_b(SABLEPROPS_LINKED_SUPPORT)) {
                portal.func_184212_Q().func_187227_b(SABLEPROPS_LINKED_PANELS, data.func_74775_l(SABLEPROPS_LINKED_SUPPORT));
            } else if (data.func_74764_b("SablePropsLinkedPanel")) {
                sableprops$linkedPanels(Collections.singleton(NBTUtil.func_186861_c(data.func_74775_l("SablePropsLinkedPanel"))));
            }
        }
        if (!sableprops$linkedPanels().isEmpty()) {
            return LinkedPanelPortals.survives(portal);
        }
        if (ModList.get().isLoaded("portalmod_mod") && portal.getAge() >= 4
            && (data.func_74767_n("SablePropsGelMount") || data.func_74769_h("SablePropsPanelGelOffset") != 0)
            && portal.field_70170_p.isAreaLoaded(new BlockPos(portal.func_213303_ch()), 2)
            && !PanelGelPortals.onCoating(portal.field_70170_p, portal.func_213303_ch(),
                new Vector3d(portal.getNormal()), portal.getSourceBasis().getY().to3d())) {
            return false;
        }
        return portal.survives();
    }

    @Inject(method = "hasMoved", at = @At("HEAD"), cancellable = true)
    private void sableprops$compareWithMountedPosition(CallbackInfoReturnable<Boolean> info) {
        PortalEntity portal = (PortalEntity) (Object) this;
        if (LinkedPanelPortals.hasMount(portal)) {
            info.setReturnValue(LinkedPanelPortals.moved(portal));
        }
    }
}
