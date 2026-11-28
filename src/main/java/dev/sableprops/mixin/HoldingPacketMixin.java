package dev.sableprops.mixin;

import dev.sableprops.CarryAimPacket;
import dev.sableprops.CarryRouting;
import dev.sableprops.PropSimulation;
import java.util.List;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.entities.CTestElementHoldingPacket;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CTestElementHoldingPacket.class, remap = false)
abstract class HoldingPacketMixin implements CarryAimPacket {
    @Unique private int[] sableprops$aimRoute = new int[0];

    @Override
    public void sableprops$setAimRoute(List<PortalEntity> route) {
        sableprops$aimRoute = route.stream().mapToInt(PortalEntity::func_145782_y).toArray();
    }

    @Inject(method = "encode", at = @At("RETURN"))
    private void sableprops$encodeAimRoute(PacketBuffer buffer, CallbackInfo info) {
        if (sableprops$aimRoute.length != 0) {
            buffer.writeByte(sableprops$aimRoute.length);
            for (int id : sableprops$aimRoute) {
                buffer.writeInt(id);
            }
        }
    }

    @Inject(method = "decode(Lnet/minecraft/network/PacketBuffer;)Lnet/portalmod/common/entities/CTestElementHoldingPacket;",
        at = @At("RETURN"))
    private void sableprops$decodeAimRoute(PacketBuffer buffer, CallbackInfoReturnable<CTestElementHoldingPacket> info) {
        if (!buffer.isReadable()) {
            return;
        }
        int size = buffer.readUnsignedByte();
        if (size > CarryRouting.MAX_PORTALS || buffer.readableBytes() != size * Integer.BYTES) {
            return;
        }
        int[] route = new int[size];
        for (int i = 0; i < size; i++) {
            route[i] = buffer.readInt();
        }
        ((HoldingPacketMixin) (Object) info.getReturnValue()).sableprops$aimRoute = route;
    }

    @Redirect(method = "lambda$handle$0", at = @At(value = "INVOKE",
        target = "Lnet/portalmod/common/entities/TestElementEntity;func_70107_b(DDD)V"))
    private void sableprops$observeCarryMotion(TestElementEntity prop, double x, double y, double z) {
        // PortalMod has already verified that the sender is the current holder.
        PropSimulation.observeCarryAim(prop, new Vector3d(x, y, z), sableprops$aimRoute);
        prop.func_70107_b(x, y, z);
    }
}
