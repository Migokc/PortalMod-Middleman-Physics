package dev.sableprops;

import java.util.Optional;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public final class PanelGelNetwork {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("sableprops", "panel_gel"),
        () -> "2", "2"::equals, "2"::equals);

    private PanelGelNetwork() {}

    static void register() {
        CHANNEL.registerMessage(0, Use.class, (msg, buffer) -> buffer.writeBoolean(msg.hand == Hand.OFF_HAND),
            buffer -> new Use(buffer.readBoolean() ? Hand.OFF_HAND : Hand.MAIN_HAND),
            (msg, supplier) -> {
                NetworkEvent.Context context = supplier.get();
                context.enqueueWork(() -> {
                    ServerPlayerEntity player = context.getSender();
                    if (player != null && !player.func_175149_v() && ModList.get().isLoaded("portalmod_mod")) {
                        PanelGel.use(player, msg.hand);
                    }
                });
                context.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Break.class, (msg, buffer) -> {}, buffer -> new Break(), (msg, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                ServerPlayerEntity player = context.getSender();
                if (player != null && !player.func_175149_v() && ModList.get().isLoaded("portalmod_mod")) {
                    PanelGel.breakCoating(player);
                }
            });
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void use(Hand hand) {
        CHANNEL.sendToServer(new Use(hand));
    }

    public static void breakCoating() {
        CHANNEL.sendToServer(new Break());
    }

    private static final class Break {}

    private static final class Use {
        final Hand hand;

        Use(Hand hand) {
            this.hand = hand;
        }
    }
}
