package dev.sableprops;

import dev.sableprops.client.GelHelperScreen;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public final class GelHelperNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("sableprops", "gel_helper"),
        () -> VERSION, VERSION::equals, VERSION::equals);

    private GelHelperNetwork() {}

    static void register() {
        CHANNEL.registerMessage(0, Snapshot.class, Snapshot::encode, Snapshot::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GelHelperScreen.snapshot(packet.dimension, packet.settings)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, Update.class, Update::encode, Update::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> GelHelperScreen.update(packet.dimension, packet.pos, packet.settings, packet.open)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Edit.class, Edit::encode, Edit::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                ServerPlayerEntity player = context.getSender();
                if (player != null && worldId(player.field_70170_p).equals(packet.dimension) && GelHelper.canEdit(player, packet.pos)
                    && player.field_70170_p.isAreaLoaded(packet.pos, 0)) {
                    TileEntity tile = player.field_70170_p.func_175625_s(packet.pos);
                    if (tile instanceof GelHelper.HelperTile) {
                        ((GelHelper.HelperTile) tile).change(packet.settings);
                    }
                }
            });
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void snapshot(ServerPlayerEntity player, Map<BlockPos, GelSettings> settings) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(worldId(player.field_70170_p), new HashMap<>(settings)));
    }

    static void update(World world, BlockPos pos, GelSettings settings) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(world::func_234923_W_), new Update(worldId(world), pos, settings, false));
    }

    static void open(ServerPlayerEntity player, BlockPos pos, GelSettings settings) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Update(worldId(player.field_70170_p), pos, settings, true));
    }

    public static void save(ResourceLocation dimension, BlockPos pos, GelSettings settings) {
        CHANNEL.sendToServer(new Edit(dimension, pos, settings));
    }

    public static ResourceLocation worldId(World world) {
        return world.func_234923_W_().func_240901_a_();
    }

    private static final class Snapshot {
        final ResourceLocation dimension;
        final Map<BlockPos, GelSettings> settings;

        Snapshot(ResourceLocation dimension, Map<BlockPos, GelSettings> settings) {
            this.dimension = dimension;
            this.settings = settings;
        }

        void encode(PacketBuffer buffer) {
            buffer.func_192572_a(dimension);
            buffer.func_150787_b(settings.size());
            settings.forEach((pos, value) -> {
                buffer.func_179255_a(pos);
                value.encode(buffer);
            });
        }

        static Snapshot decode(PacketBuffer buffer) {
            ResourceLocation dimension = buffer.func_192575_l();
            int count = buffer.func_150792_a();
            if (count < 0 || count > buffer.readableBytes() / (Long.BYTES + GelSettings.WIRE_BYTES)) {
                throw new IllegalArgumentException("Invalid Gel Helper snapshot length");
            }
            Map<BlockPos, GelSettings> settings = new HashMap<>();
            for (int index = 0; index < count; index++) {
                settings.put(buffer.func_179259_c(), GelSettings.decode(buffer));
            }
            return new Snapshot(dimension, settings);
        }
    }

    private static final class Update {
        final ResourceLocation dimension;
        final BlockPos pos;
        final GelSettings settings;
        final boolean open;

        Update(ResourceLocation dimension, BlockPos pos, GelSettings settings, boolean open) {
            this.dimension = dimension;
            this.pos = pos;
            this.settings = settings;
            this.open = open;
        }

        void encode(PacketBuffer buffer) {
            buffer.func_192572_a(dimension);
            buffer.func_179255_a(pos);
            buffer.writeBoolean(settings != null);
            if (settings != null) {
                settings.encode(buffer);
            }
            buffer.writeBoolean(open);
        }

        static Update decode(PacketBuffer buffer) {
            return new Update(buffer.func_192575_l(), buffer.func_179259_c(),
                buffer.readBoolean() ? GelSettings.decode(buffer) : null, buffer.readBoolean());
        }
    }

    private static final class Edit {
        final ResourceLocation dimension;
        final BlockPos pos;
        final GelSettings settings;

        Edit(ResourceLocation dimension, BlockPos pos, GelSettings settings) {
            this.dimension = dimension;
            this.pos = pos;
            this.settings = settings;
        }

        void encode(PacketBuffer buffer) {
            buffer.func_192572_a(dimension);
            buffer.func_179255_a(pos);
            settings.encode(buffer);
        }

        static Edit decode(PacketBuffer buffer) {
            return new Edit(buffer.func_192575_l(), buffer.func_179259_c(), GelSettings.decode(buffer));
        }
    }
}
