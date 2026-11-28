package dev.sableprops;

import java.util.concurrent.CompletableFuture;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;

final class WorldObjectNetworkProbe {
    private static int phase, ticks;
    private static BlockPos pos;
    private static CompletableFuture<Void> server;
    static boolean tick(Minecraft game) throws Exception {
        if (++ticks > 160) throw new AssertionError("Grid-free network phase timed out: " + phase);
        if (server != null && server.isCompletedExceptionally()) server.get();
        if (phase == 0) {
            pos = game.field_71439_g.func_233580_cy_().func_177982_a(2, 6, 0);
            run(game, () -> {
                ServerWorld world = game.func_71401_C().func_241755_D_();
                world.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 3);
                Sculpture.Tile tile = (Sculpture.Tile) world.func_175625_s(pos);
                if(tile.oldShading()) throw new AssertionError("New Sculptures must default to current shading");
                tile.setMaterial(new SculptureSquare(Direction.UP, 0, 0), Blocks.field_150340_R.func_176223_P(), Direction.UP);
                tile.ghost(true);
                net.minecraft.entity.player.ServerPlayerEntity player = game.func_71401_C().func_184103_al().func_177451_a(game.field_71439_g.func_110124_au());
                player.func_184611_a(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(
                    ForgeRegistries.ITEMS.getValue(new ResourceLocation("portalmod:wrench"))));
                if (!WorldObject.space(tile, false)) throw new AssertionError("Network fixture could not convert");
                world.func_180501_a(pos, Blocks.field_150486_ae.func_176223_P(), 3);
            });
            phase = 1; return false;
        }
        Sculpture.Tile client = Sculpture.at(game.field_71441_e, pos);
        if (phase == 1 && client != null && !client.realSpace() && client.ghost()
            && game.field_71441_e.func_175625_s(pos) instanceof net.minecraft.tileentity.ChestTileEntity) {
            DecorationNetwork.edit(true, pos, DecorationNetwork.GHOST, 0);
            phase = 2; return false;
        }
        if (phase == 2 && client != null && !client.realSpace() && !client.ghost()
            && client.material(new SculptureSquare(Direction.UP, 0, 0)) != null) {
            DecorationNetwork.edit(true,pos,DecorationNetwork.OLD_SHADING,1);
            phase=3; return false;
        }
        if(phase==3 && client!=null && client.oldShading()) {
            DecorationNetwork.edit(true,pos,DecorationNetwork.OLD_SHADING,0);
            phase=4; return false;
        }
        if(phase==4 && client!=null && !client.oldShading()) {
            if (!(game.field_71441_e.func_175625_s(pos) instanceof net.minecraft.tileentity.ChestTileEntity))
                throw new AssertionError("Decoration update replaced the real chest");
            run(game, () -> {
                ServerWorld world = game.func_71401_C().func_241755_D_();
                Sculpture.Tile tile = Sculpture.at(world, pos);
                world.func_180501_a(pos, Blocks.field_150350_a.func_176223_P(), 3);
                if (!WorldObject.space(tile, true)) throw new AssertionError("Network fixture could not restore block space");
            });
            phase = 5; return false;
        }
        if (phase == 5 && client != null && client.realSpace() && !client.oldShading() && game.field_71441_e.func_175625_s(pos) == client) {
            System.out.println("WORLD_OBJECT_NETWORK_PASS spawn, cell coexistence, configuration sync, reverse conversion");
            return true;
        }
        return false;
    }
    private static void run(Minecraft game, Runnable task) {
        server = new CompletableFuture<>();
        game.func_71401_C().execute(() -> {
            try { task.run(); server.complete(null); }
            catch (Throwable error) { server.completeExceptionally(error); }
        });
    }
}
