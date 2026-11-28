package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

final class SculptureLaserGameProbe {
    static void check(ServerWorld world, BlockPos pos) throws Exception {
        List<String> failures = new ArrayList<>();
        Block gel = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier:reflection_gel"));
        Block glass = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier:reflective_glass"));
        if (gel == null || glass == null) throw new AssertionError("Missing reflection fixtures");
        ServerPlayerEntity player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000044"), "LaserTest"));
        player.field_71075_bZ.field_75101_c = player.field_71075_bZ.field_75098_d = true;
        for (String kind : new String[]{"gel", "gel-on-glass", "reflective-glass", "deflection"}) for (double angle : new double[]{0, 22.5, -35}) {
            String name = kind + "/" + angle;
            world.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
            Sculpture.Tile tile = (Sculpture.Tile) world.func_175625_s(pos);
            tile.setAnimation(new SculptureTransform(48, 48, 48, 0, 0, 0, angle * .5, angle, 0, 24, 24, 24), null);
            BlockPos emitterPos = pos.func_177982_a(1, 1, 7);
            BlockState emitterState = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier:laser_emitter")).func_176223_P()
                .func_206870_a(net.glacier.common.sorted.laser.LaserEmitterBlock.FACING, Direction.NORTH)
                .func_206870_a(net.glacier.common.sorted.laser.LaserEmitterBlock.POWERED, true);
            world.func_180501_a(emitterPos, emitterState, 2);
            net.glacier.common.sorted.laser.LaserEmitterTileEntity glacier = (net.glacier.common.sorted.laser.LaserEmitterTileEntity) world.func_175625_s(emitterPos);
            Method origin = glacier.getClass().getDeclaredMethod("getEmitterBeamStart", BlockPos.class, BlockState.class, Direction.class, Vector3d.class); origin.setAccessible(true);
            Vector3d direction = new Vector3d(0, 0, -1);
            Vector3d from = (Vector3d) origin.invoke(null, emitterPos, emitterState, Direction.NORTH, direction);
            Sculpture.Hit hit = Sculpture.trace(world, from, from.func_72441_c(0, 0, -16), 1);
            if (hit == null) throw new AssertionError("Missing tilted Sculpture fixture");
            tile.setMaterial(hit.square, (kind.equals("reflective-glass") ? glass : kind.equals("gel-on-glass") ? net.minecraft.block.Blocks.field_150359_w : net.minecraft.block.Blocks.field_150348_b).func_176223_P(), Direction.SOUTH);
            if (!kind.equals("reflective-glass")) {
                String coatingId = kind.equals("deflection") ? "moregels:deflection_gel" : "glacier:reflection_gel";
                Block coating = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(coatingId));
                player.func_70107_b(from.field_72450_a, from.field_72448_b, from.field_72449_c);
                player.func_184611_a(Hand.MAIN_HAND, new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(coatingId))));
                Sculpture.use(player, Hand.MAIN_HAND, hit, SculptureNetwork.Edit.USE, null);
                if (tile.gel(hit.square) != coating) throw new AssertionError("Actual gel container did not coat Sculpture");
            }
            hit = Sculpture.trace(world, from, from.func_72441_c(0, 0, -16), 1);
            Vector3d normal = hit.worldNormal(), expected = direction.func_178788_d(normal.func_186678_a(2 * direction.func_72430_b(normal)));
            for (boolean aperture : new boolean[]{false, true}) {
                String label = (aperture ? "aperture/" : "glacier/") + name;
                try {
                    List<Vector3d[]> segments = new ArrayList<>();
                    if (aperture) {
                        org.lex.apertureprops.tile.LaserEmitterTileEntity emitter = new org.lex.apertureprops.tile.LaserEmitterTileEntity();
                        emitter.func_226984_a_(world, emitterPos);
                        Method run = emitter.getClass().getDeclaredMethod("runLaserRaycast", Vector3d.class, Vector3d.class, List.class, List.class, List.class, boolean.class); run.setAccessible(true);
                        List<Vector3d> points = new ArrayList<>();
                        run.invoke(emitter, from, direction, points, new ArrayList<Vector3d>(), new ArrayList<Integer>(), false);
                        for (int i = 1; i < points.size(); i++) segments.add(new Vector3d[]{points.get(i - 1), points.get(i)});
                    } else {
                        Method rebuild = glacier.getClass().getDeclaredMethod("rebuildBeamPath", boolean.class); rebuild.setAccessible(true); rebuild.invoke(glacier, false);
                        for (net.glacier.common.sorted.laser.LaserSegment segment : glacier.getBeamSegments()) segments.add(new Vector3d[]{segment.getStart(), segment.getEnd()});
                    }
                    boolean reflected = false;
                    for (Vector3d[] segment : segments) {
                        Vector3d travel = segment[1].func_178788_d(segment[0]);
                        reflected |= segment[0].func_72438_d(hit.func_216347_e()) < .35 && travel.func_72433_c() > .3
                            && travel.func_72432_b().func_72430_b(expected) > .999;
                    }
                    if (reflected == kind.equals("deflection")) throw new AssertionError("Incorrect reflection policy; segments=" + java.util.Arrays.deepToString(segments.toArray()));
                    System.out.println("SCULPTURE_LASER_PASS " + label);
                } catch (Throwable failure) {
                    System.out.println("SCULPTURE_LASER_FAIL " + label + " " + failure);
                    failures.add(label + " " + failure);
                }
            }
            world.func_180501_a(emitterPos, net.minecraft.block.Blocks.field_150350_a.func_176223_P(), 2);
            world.func_180501_a(pos, net.minecraft.block.Blocks.field_150350_a.func_176223_P(), 2);
        }
        if (!failures.isEmpty()) throw new AssertionError(failures.toString());
    }
}
