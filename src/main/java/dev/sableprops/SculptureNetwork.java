package dev.sableprops;

import dev.sableprops.client.SculptureScreen;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public final class SculptureNetwork {
    private static final String VERSION = "9";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("sableprops", "sculpture"),
        () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Map<ServerPlayerEntity, Session> EDITS = new WeakHashMap<>();

    private SculptureNetwork() {}

    static void register() {
        CHANNEL.registerMessage(0, Click.class, Click::encode, Click::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                ServerPlayerEntity player = context.getSender();
                if (player == null || !Sculpture.present(player.field_70170_p)) {
                    return;
                }
                Sculpture.Hit hit = Sculpture.aimed(player);
                if (hit != null && hit.func_216350_a().equals(packet.pos) && hit.square.key() == packet.square) {
                    if (packet.edit == Edit.ATTACK) {
                        Sculpture.attack(player, hit);
                    } else {
                        Sculpture.use(player, packet.hand, hit, packet.edit, packet.source);
                    }
                }
            });
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Open.class, Open::encode, Open::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SculptureScreen.open(
                packet.dimension, packet.pos, packet.token, packet.transform, packet.animation)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Save.class, Save::encode, Save::decode, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                ServerPlayerEntity player = context.getSender();
                Session session = EDITS.get(player);
                if (session == null || !session.token.equals(packet.token)) {
                    return;
                }
                EDITS.remove(player);
                Sculpture.Tile tile = session.tile;
                BlockPos pos = tile.func_174877_v();
                if (Sculpture.hasWrench(player) && tile.func_145831_w() == player.field_70170_p
                    && player.field_70170_p.isAreaLoaded(pos, 0) && Sculpture.at(player.field_70170_p, pos) == tile
                    && tile.frame().closestPoint(player.func_174824_e(1)).func_72436_e(player.func_174824_e(1)) <= session.reach * session.reach
                    && Sculpture.canEdit(player, pos, new BlockPos(tile.frame().closestPoint(player.func_174824_e(1))), player.func_184614_ca())) {
                    tile.setAnimation(packet.transform, packet.animation);
                    for (Fill fill : packet.fills) {
                        if(fill.slot<0 || fill.slot>=36 || fill.square<0 || fill.square>=SculptureSquare.KEY_LIMIT) continue;
                        net.minecraft.item.ItemStack stack=player.field_71071_by.func_70301_a(fill.slot);
                        if(!(stack.func_77973_b() instanceof net.minecraft.item.BlockItem)) continue;
                        net.minecraft.block.BlockState material=Sculpture.materialState(((net.minecraft.item.BlockItem)stack.func_77973_b()).func_179223_d(),stack);
                        tile.fill(SculptureSquare.fromKey(fill.square),material,fill.mode,square ->
                            Sculpture.canEdit(player,pos,new BlockPos(tile.transform().worldPoint(Vector3d.func_237491_b_(pos),square.bounds(tile.transform().box(),0).func_189972_c())),stack));
                    }
                }
            });
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void open(ServerPlayerEntity player, Sculpture.Tile tile) {
        UUID token = UUID.randomUUID();
        double reach = player.func_110148_a(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()).func_111126_e();
        EDITS.put(player, new Session(tile, token, reach + 1));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new Open(GelHelperNetwork.worldId(player.field_70170_p), tile.func_174877_v(), token, tile.restPose(), tile.animation()));
    }

    public static void click(Sculpture.Hit hit, Hand hand, Edit edit, Direction source) {
        CHANNEL.sendToServer(new Click(hit.func_216350_a(), hit.square.key(), hand, edit, source));
    }

    public enum Edit { USE, ATTACK, TEXTURE_MENU, CHANGE_FACE, ROTATE, CONNECT }

    public static void save(UUID token, SculptureTransform transform, SculptureAnimation animation) {
        save(token,transform,animation,java.util.Collections.emptyList());
    }
    public static void save(UUID token, SculptureTransform transform, SculptureAnimation animation, java.util.List<Fill> fills) {
        CHANNEL.sendToServer(new Save(token, transform, animation, fills));
    }
    public static final class Fill {
        public final int square,mode,slot;
        public Fill(int square,int mode,int slot) {this.square=square;this.mode=mode;this.slot=slot;}
    }

    private static final class Session {
        final Sculpture.Tile tile;
        final UUID token;
        final double reach;

        Session(Sculpture.Tile tile, UUID token, double reach) {
            this.tile = tile;
            this.token = token;
            this.reach = reach;
        }
    }

    private static final class Click {
        final BlockPos pos;
        final int square;
        final Hand hand;
        final Edit edit;
        final Direction source;

        Click(BlockPos pos, int square, Hand hand, Edit edit, Direction source) {
            this.pos = pos;
            this.square = square;
            this.hand = hand;
            this.edit = edit;
            this.source = source;
        }

        void encode(PacketBuffer buffer) {
            buffer.func_179255_a(pos);
            buffer.func_150787_b(square);
            buffer.writeBoolean(hand == Hand.OFF_HAND);
            buffer.func_179249_a(edit);
            buffer.writeByte(source == null ? -1 : source.func_176745_a());
        }

        static Click decode(PacketBuffer buffer) {
            BlockPos pos = buffer.func_179259_c();
            int square = buffer.func_150792_a();
            Hand hand = buffer.readBoolean() ? Hand.OFF_HAND : Hand.MAIN_HAND;
            Edit edit = buffer.func_179257_a(Edit.class);
            int source = buffer.readByte();
            return new Click(pos, square, hand, edit, source < 0 ? null : Direction.func_82600_a(source));
        }
    }

    private static final class Open {
        final ResourceLocation dimension;
        final BlockPos pos;
        final UUID token;
        final SculptureTransform transform;
        final SculptureAnimation animation;

        Open(ResourceLocation dimension, BlockPos pos, UUID token, SculptureTransform transform, SculptureAnimation animation) {
            this.dimension = dimension;
            this.pos = pos;
            this.token = token;
            this.transform = transform;
            this.animation = animation;
        }

        void encode(PacketBuffer buffer) {
            buffer.func_192572_a(dimension);
            buffer.func_179255_a(pos);
            new Save(token, transform, animation).encode(buffer);
        }

        static Open decode(PacketBuffer buffer) {
            ResourceLocation dimension = buffer.func_192575_l();
            BlockPos pos = buffer.func_179259_c();
            Save payload = Save.decode(buffer);
            return new Open(dimension, pos, payload.token, payload.transform, payload.animation);
        }
    }

    private static final class Save {
        final UUID token;
        final SculptureTransform transform;
        final SculptureAnimation animation;
        final java.util.List<Fill> fills;

        Save(UUID token, SculptureTransform transform, SculptureAnimation animation) {
            this(token,transform,animation,java.util.Collections.emptyList());
        }
        Save(UUID token, SculptureTransform transform, SculptureAnimation animation, java.util.List<Fill> fills) {
            this.fills = new java.util.ArrayList<>(fills);
            this.token = token;
            this.transform = transform;
            this.animation = animation;
        }

        void encode(PacketBuffer buffer) {
            buffer.writeLong(token.getMostSignificantBits());
            buffer.writeLong(token.getLeastSignificantBits());
            for (int mode = 0; mode < 4; mode++) {
                for (int axis = 0; axis < 3; axis++) {
                    buffer.writeDouble(transform.component(mode, axis));
                }
            }
            buffer.func_150786_a(animation == null ? null : animation.write());
            buffer.func_150787_b(fills.size());
            for(Fill fill:fills) {buffer.func_150787_b(fill.square);buffer.writeByte(fill.mode);buffer.writeByte(fill.slot);}
        }

        static Save decode(PacketBuffer buffer) {
            UUID token = new UUID(buffer.readLong(), buffer.readLong());
            SculptureTransform transform = SculptureTransform.DEFAULT;
            for (int mode = 0; mode < 4; mode++) {
                for (int axis = 0; axis < 3; axis++) {
                    transform = transform.with(mode, axis, buffer.readDouble());
                }
            }
            CompoundNBT clip = buffer.func_150793_b();
            int count=buffer.func_150792_a();
            if(count<0 || count>64) throw new IllegalArgumentException("Too many Sculpture fills");
            java.util.List<Fill> fills=new java.util.ArrayList<>();
            for(int i=0;i<count;i++) fills.add(new Fill(buffer.func_150792_a(),buffer.readByte(),buffer.readByte()));
            return new Save(token, transform, clip == null ? null : SculptureAnimation.read(clip, transform),fills);
        }
    }
}
