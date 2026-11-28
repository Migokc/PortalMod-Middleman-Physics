package dev.sableprops.gametest.mixin;
import dev.sableprops.Portal132GameProbe;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=SimpleChannel.class,remap=false)
abstract class GelPacketSpyMixin {
 @Inject(method="sendToServer",at=@At("HEAD"),cancellable=true)
 private void capture(Object packet,CallbackInfo c){if(Portal132GameProbe.intercept(packet))c.cancel();}
}
