package dev.sableprops.mixin;

import dev.sableprops.CarryAimPacket;
import dev.sableprops.CarryRouting;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropGeometry;
import dev.sableprops.PropPortals;
import dev.sableprops.PropPose;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.entities.CTestElementHoldingPacket;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.ModUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TestElementEntity.class, remap = false)
abstract class CarryAimMixin {
    @Unique private List<PortalEntity> sableprops$route = Collections.emptyList();
    @Unique private Vector3d sableprops$target;
    @Unique private Vector3d sableprops$oldAnchor;
    @Unique private boolean sableprops$changedRoute;
    @Unique private boolean sableprops$holderChangedFrame;

    @Redirect(method = "func_70098_U", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/core/util/ModUtil;getPortalsAlongRay(Lnet/minecraft/world/World;Lnet/portalmod/core/math/Vec3;Lnet/portalmod/core/math/Vec3;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<PortalEntity> sableprops$keepPortalRoute(World world, Vec3 from, Vec3 to, Predicate<PortalEntity> filter) {
        TestElementEntity entity = sableprops$prop();
        if (!PhysicsProps.supports(entity)) {
            return ModUtil.getPortalsAlongRay(world, from, to, filter);
        }
        double half = entity.func_213302_cg() * 0.5;
        Vec3 start = from.clone().add(0, half, 0);
        Vec3 end = to.clone().add(0, half, 0);
        Predicate<PortalEntity> linked = portal -> filter.test(portal) && PropPortals.linkedHere(world, portal);
        List<PortalEntity> aimed = CarryRouting.trace(world, start.to3d(), end.to3d(), filter);
        PropPose pose = ((PropAccess) entity).sableprops$renderPose(1);
        if (pose != null) {
            AxisAlignedBB grip = PropGeometry.worldBounds(PropGeometry.localBox(entity), end.to3d(), pose.rotation);
            PortalEntity first = aimed.isEmpty() ? null : aimed.get(0);
            Vector3d contact = CarryRouting.throughHorizontalContact(world, start.to3d(), end.to3d(), grip,
                first == null ? filter : portal -> portal == first && filter.test(portal));
            if (!contact.equals(end.to3d())) {
                List<PortalEntity> route = CarryRouting.trace(world, start.to3d(), contact, filter);
                if (!route.isEmpty()) {
                    end = new Vec3(contact);
                    aimed = route;
                }
            }
        }
        sableprops$oldAnchor = entity.func_213303_ch();
        sableprops$changedRoute = !aimed.equals(sableprops$route);
        if (!sableprops$route.isEmpty() && sableprops$changedRoute
            && (pose == null || !pose.recoveringCarry)
            && sableprops$route.stream().allMatch(linked)) {
            Vec3 farther = end.clone().sub(start).normalize().mul(CarryRouting.MAX_SEARCH_DISTANCE).add(start);
            List<PortalEntity> extended = CarryRouting.trace(world, start.to3d(), farther.to3d(), filter);
            Entity holder = entity.func_184187_bx();
            boolean direct = holder != null && pose != null
                && CarryRouting.directlyReachable(world, holder, pose.feet.func_72441_c(0, half, 0));
            if (!direct && !CarryRouting.pullsBackThrough(sableprops$route, aimed, extended)) {
                // Preserve the side of the portal while the holder looks elsewhere.
                sableprops$target = sableprops$oldAnchor;
                sableprops$changedRoute = false;
                return sableprops$route;
            }
        }
        sableprops$route = aimed;
        sableprops$target = CarryRouting.transformCenter(end.to3d(), aimed).func_72441_c(0, -half, 0);
        return aimed;
    }

    @ModifyArg(method = "func_70098_U", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/fml/network/simple/SimpleChannel;sendToServer(Ljava/lang/Object;)V"))
    private Object sableprops$attachAimRoute(Object message) {
        if (message instanceof CTestElementHoldingPacket && PhysicsProps.supports(sableprops$prop())) {
            ((CarryAimPacket) message).sableprops$setAimRoute(sableprops$route);
        }
        return message;
    }

    @ModifyVariable(method = "func_70098_U", at = @At("STORE"), index = 11)
    private boolean sableprops$keepHoldingWhenRouteChanges(boolean changed) {
        return !PhysicsProps.supports(sableprops$prop()) && changed;
    }

    @ModifyVariable(method = "func_70098_U", at = @At("STORE"), index = 14)
    private Vector3d sableprops$useCenterAnchor(Vector3d target) {
        return sableprops$target == null ? target : sableprops$target;
    }

    @Redirect(method = "func_70098_U", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/entities/TestElementEntity;func_213315_a(Lnet/minecraft/entity/MoverType;Lnet/minecraft/util/math/vector/Vector3d;)V"))
    private void sableprops$moveCarryAnchor(TestElementEntity prop, MoverType mover, Vector3d displacement) {
        if (sableprops$target == null) {
            prop.func_213315_a(mover, displacement);
            return;
        }
        Vector3d target = sableprops$target;
        boolean reset = sableprops$changedRoute || sableprops$holderChangedFrame || sableprops$oldAnchor.func_72436_e(target) > 4;
        Vector3d old = reset ? target : sableprops$oldAnchor;
        sableprops$holderChangedFrame = false;
        prop.func_70107_b(target.field_72450_a, target.field_72448_b, target.field_72449_c);
        prop.field_70142_S = prop.field_70169_q = old.field_72450_a;
        prop.field_70137_T = prop.field_70167_r = old.field_72448_b;
        prop.field_70136_U = prop.field_70166_s = old.field_72449_c;
    }

    @ModifyConstant(method = "func_70098_U", constant = @Constant(doubleValue = 1.0, ordinal = 2))
    private double sableprops$useServerCarryRange(double vanilla) {
        return PhysicsProps.supports(sableprops$prop()) ? Double.POSITIVE_INFINITY : vanilla;
    }

    @Inject(method = "onHolderTeleport", at = @At("HEAD"))
    private void sableprops$resetAfterHolderCrosses(PortalEntity entry, PortalEntity exit, CallbackInfo info) {
        sableprops$route = new java.util.ArrayList<>(sableprops$route);
        CarryRouting.moveHolderThrough(sableprops$route, entry, exit);
        sableprops$holderChangedFrame = true;
    }

    @Inject(method = "func_184220_m", at = @At("HEAD"))
    private void sableprops$resetOnMount(net.minecraft.entity.Entity vehicle, CallbackInfoReturnable<Boolean> info) {
        sableprops$route = Collections.emptyList();
        sableprops$target = null;
        sableprops$holderChangedFrame = false;
    }

    @Unique
    private TestElementEntity sableprops$prop() {
        return (TestElementEntity) (Object) this;
    }
}
