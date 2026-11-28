package dev.sableprops;

import dev.sableprops.client.DecorationScreen;
import java.util.Optional;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public final class DecorationNetwork {
    public static final int OPEN = 0, WIDTH = 1, COLLISIONS = 2, SPACE = 3, ENDS = 4, GHOST = 5, BREAK = 6, OLD_SHADING = 7, R1_STRETCH = 8, LIGHTS = 9;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("sableprops", "decoration"),
        () -> "2", "2"::equals, "2"::equals);
    private DecorationNetwork() {}
    static void register() {
        CHANNEL.registerMessage(0, Edit.class, Edit::write, Edit::read, (message, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> apply(context.getSender(), message));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Settings.class, Settings::write, Settings::read, (message, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                DecorationScreen.receive(message.pos, message.data, message.open)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void edit(boolean sculpture, BlockPos pos, int action, int value) {
        CHANNEL.sendToServer(new Edit(sculpture, pos, action, value));
    }
    static void open(ServerPlayerEntity player, HydraulicPiston.Tile tile) { send(player, tile, true); }
    private static void send(ServerPlayerEntity player, HydraulicPiston.Tile tile, boolean open) {
        CompoundNBT data = tile.func_189517_E_();
        data.func_74757_a("RealSpace", tile.realSpace());
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Settings(tile.func_174877_v(), data, open));
    }
    private static void apply(ServerPlayerEntity player, Edit edit) {
        if (player == null || !player.field_70170_p.isAreaLoaded(edit.pos, 0)) return;
        TileEntity tile = edit.sculpture ? Sculpture.at(player.field_70170_p, edit.pos) : HydraulicPiston.at(player.field_70170_p, edit.pos);
        if (tile == null || tile.func_145837_r() || !Sculpture.canEdit(player, edit.pos, edit.pos, player.func_184614_ca())) return;
        double reach = player.func_110148_a(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()).func_111126_e() + 1;
        Vector3d eye = player.func_174824_e(1);
        Vector3d point = tile instanceof Sculpture.Tile ? ((Sculpture.Tile) tile).frame().closestPoint(eye)
            : closest(((HydraulicPiston.Tile) tile).pose(), eye);
        if (point == null || point.func_72436_e(eye) > reach * reach
            || !Sculpture.canEdit(player, edit.pos, new BlockPos(point), player.func_184614_ca())) return;
        if (edit.action == BREAK && tile instanceof HydraulicPiston.Tile) {
            HydraulicPiston.breakMount(player, (HydraulicPiston.Tile) tile, point);
            return;
        }
        if (!Sculpture.hasWrench(player)) return;
        boolean changed = false;
        if (edit.action == SPACE) {
            changed = WorldObject.space(tile, edit.value != 0);
            if (!changed && (WorldObject.owner(tile) == null) != (edit.value != 0))
                player.func_146105_b(new TranslationTextComponent("message.sableprops.decoration.occupied"), true);
        } else if (tile instanceof Sculpture.Tile && edit.action == GHOST) {
            ((Sculpture.Tile) tile).ghost(edit.value != 0); changed = true;
        } else if (tile instanceof Sculpture.Tile && edit.action == OLD_SHADING) {
            ((Sculpture.Tile) tile).oldShading(edit.value != 0); changed = true;
        } else if (edit.action == LIGHTS) {
            if (tile instanceof Sculpture.Tile) {
                ((Sculpture.Tile) tile).lights(edit.value != 0); changed = true;
            } else if (tile instanceof HydraulicPiston.Tile) {
                ((HydraulicPiston.Tile) tile).lights(edit.value != 0); changed = true;
            }
        } else if (tile instanceof HydraulicPiston.Tile) {
            HydraulicPiston.Tile piston = (HydraulicPiston.Tile) tile;
            if(edit.action==R1_STRETCH) { piston.r1Stretch(edit.value/4.0); changed=true; }
            if (edit.action == WIDTH || edit.action == COLLISIONS || edit.action == ENDS) {
                piston.configure(edit.action == WIDTH ? edit.value : piston.width(),
                    edit.action == COLLISIONS ? edit.value != 0 : piston.collisions(), edit.action == ENDS ? edit.value : piston.ends());
                changed = true;
            }
        }
        if (changed || edit.action == OPEN)
            net.portalmod.common.items.WrenchItem.playUseSound(player.field_70170_p, point);
        if (!edit.sculpture) {
            HydraulicPiston.Tile current = HydraulicPiston.at(player.field_70170_p, edit.pos);
            if (current != null) send(player, current, edit.action == OPEN);
        }
    }
    private static Vector3d closest(PistonPose pose, Vector3d eye) {
        if (pose == null) return null;
        Vector3d best = null;
        for (PanelFrame frame : pose.frames()) {
            Vector3d candidate = frame.closestPoint(eye);
            if (best == null || eye.func_72436_e(candidate) < eye.func_72436_e(best)) best = candidate;
        }
        return best;
    }
    private static final class Edit {
        final boolean sculpture; final BlockPos pos; final int action, value;
        Edit(boolean sculpture, BlockPos pos, int action, int value) { this.sculpture = sculpture; this.pos = pos; this.action = action; this.value = value; }
        void write(PacketBuffer out) { out.writeBoolean(sculpture); out.func_179255_a(pos); out.writeByte(action); out.writeInt(value); }
        static Edit read(PacketBuffer in) { return new Edit(in.readBoolean(), in.func_179259_c(), in.readUnsignedByte(), in.readInt()); }
    }
    private static final class Settings {
        final BlockPos pos; final CompoundNBT data; final boolean open;
        Settings(BlockPos pos, CompoundNBT data, boolean open) { this.pos = pos; this.data = data; this.open = open; }
        void write(PacketBuffer out) { out.func_179255_a(pos); out.func_150786_a(data); out.writeBoolean(open); }
        static Settings read(PacketBuffer in) { return new Settings(in.func_179259_c(), in.func_150793_b(), in.readBoolean()); }
    }
}
