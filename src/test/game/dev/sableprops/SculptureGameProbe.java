package dev.sableprops;

import java.lang.reflect.Method;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.MoverType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.codec.DatapackCodec;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.world.*;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Real transformed client, disposable world, no operating-system input. */
@Mod("sculpturegametest")
public final class SculptureGameProbe {
    private boolean started, finished, compatDone;
    private int ready;
    public SculptureGameProbe() { MinecraftForge.EVENT_BUS.register(this); }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.func_71410_x();
        if (!started) {
            if (mc.field_213279_p != null || mc.field_71462_r == null) return;
            started = true;
            DynamicRegistries.Impl registry = DynamicRegistries.func_239770_b_();
            Properties properties = new Properties();
            properties.setProperty("level-type", "flat");
            String name = "SculptureContact-" + System.currentTimeMillis();
            mc.func_238192_a_(name, new WorldSettings(name, GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, new GameRules(), DatapackCodec.field_234880_a_), registry,
                DimensionGeneratorSettings.func_242753_a(registry, properties));
            return;
        }
        if (mc.field_71439_g == null || mc.field_71441_e == null || ++ready < 30) return;
        finished = true;
        try {
            if("contacts".equals(System.getProperty("sableprops.gameSuite"))) {
                java.util.concurrent.CompletableFuture<Void> done=new java.util.concurrent.CompletableFuture<>();
                mc.func_71401_C().execute(()-> {
                    try {SculptureContactGameProbe.check(mc.func_71401_C().func_241755_D_(),mc.field_71439_g.func_233580_cy_().func_177982_a(8,80,0));done.complete(null);}
                    catch(Throwable failure) {done.completeExceptionally(failure);}
                });
                done.get(45,java.util.concurrent.TimeUnit.SECONDS);
            }
            else if("editor".equals(System.getProperty("sableprops.gameSuite"))) {
                if(!Boolean.getBoolean("sableprops.editorUiOnly")&&!SculptureAssetsGameProbe.tick(mc)) {finished=false;return;}
                if(!dev.sableprops.client.SculptureEditorGameProbe.tick(mc)) {finished=false;return;}
            }
            else if("glacier".equals(System.getProperty("sableprops.gameSuite"))) {
                java.util.concurrent.CompletableFuture<Void> done=new java.util.concurrent.CompletableFuture<>();
                mc.func_71401_C().execute(()-> {
                    try {TriShotCarryGameProbe.check(mc.func_71401_C().func_241755_D_(),mc.field_71439_g.func_233580_cy_().func_177982_a(6,50,0));GlacierUpdateGameProbe.check(mc.func_71401_C().func_241755_D_(),mc.field_71439_g.func_233580_cy_().func_177982_a(6,25,0));done.complete(null);}
                    catch(Throwable error){done.completeExceptionally(error);}
                });
                done.get(60,java.util.concurrent.TimeUnit.SECONDS);
            }
            else if("portalwork".equals(System.getProperty("sableprops.gameSuite"))) {
                if(!dev.sableprops.client.PortalWorkGameProbe.tick(mc)) {finished=false;return;}
                if(Boolean.getBoolean("sableprops.withCompat")) CompatGameProbe.check(mc);
            }
            else if("migration".equals(System.getProperty("sableprops.gameSuite"))) {
                if(!compatDone){
                    Portal132GameProbe.check(mc);
                    if(Boolean.getBoolean("sableprops.withCompat")) {
                        dev.sableprops.client.PortalOptimizationGameProbe.check(mc);
                        dev.sableprops.client.PortalWorkGameProbe.check(mc);
                        CompatGameProbe.check(mc);
                    }
                    compatDone=true;
                }
                if(Boolean.getBoolean("sableprops.withCompat")&&!WorldObjectNetworkProbe.tick(mc)){finished=false;return;}
            }
            else if("beams".equals(System.getProperty("sableprops.gameSuite"))) DecorationLightGameProbe.check(mc);
            else if("pehkui".equals(System.getProperty("sableprops.gameSuite"))) PehkuiModelGameProbe.check(mc);
            else if ("settings".equals(System.getProperty("sableprops.gameSuite"))) {
                if(!SettingsGameProbe.tick(mc)) {finished=false;return;}
            }
            else if ("orbit".equals(System.getProperty("sableprops.gameSuite"))) OrbitPoseGameProbe.check(mc);
            else if ("piston".equals(System.getProperty("sableprops.gameSuite"))) PistonGameProbe.check(mc);
            else if ("objects".equals(System.getProperty("sableprops.gameSuite"))) {
                if (!compatDone) {
                    dev.sableprops.client.SculptureLightingGameProbe.check(mc);
                    dev.sableprops.client.PortalOptimizationGameProbe.check(mc);
                    WirelessOutlineGameProbe.check(mc);
                    java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
                    BlockPos test = mc.field_71439_g.func_233580_cy_().func_177982_a(20, 20, 0);
                    mc.func_71401_C().execute(() -> {
                        try { WorldObjectGameProbe.check(mc.func_71401_C().func_241755_D_(), test); done.complete(null); }
                        catch (Throwable error) { done.completeExceptionally(error); }
                    });
                    done.get(30, java.util.concurrent.TimeUnit.SECONDS);
                    if(Boolean.getBoolean("sableprops.withCompat")) CompatGameProbe.check(mc);
                    compatDone = true;
                }
                if (!WorldObjectNetworkProbe.tick(mc)) { finished = false; return; }
            }
            else if ("compat".equals(System.getProperty("sableprops.gameSuite"))) {
                if (!compatDone) { CompatGameProbe.check(mc); compatDone = true; }
                if (!WorldObjectNetworkProbe.tick(mc)) { finished = false; return; }
            }
            else check(mc);
            System.out.println("SCULPTURE_GAME_PASS");
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.out.println("SCULPTURE_GAME_FAIL");
            System.exit(1);
        }
    }

    private void check(Minecraft mc) throws Exception {
        long window = mc.func_228018_at_().func_198092_i();
        if (org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(window, org.lwjgl.glfw.GLFW.GLFW_VISIBLE) != 0
            || org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(window, org.lwjgl.glfw.GLFW.GLFW_FOCUSED) != 0)
            throw new AssertionError("Automated client must remain hidden and unfocused");
        System.out.println("SCULPTURE_BACKGROUND hidden=true focused=false");
        ClientPlayerEntity player = mc.field_71439_g;
        BlockPos pos = new BlockPos(player.func_226277_ct_(), 100, player.func_226281_cx_());
        mc.field_71441_e.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(
            new ResourceLocation("sableprops:sculpture")).func_176223_P(), 3);
        Sculpture.Tile tile = (Sculpture.Tile) mc.field_71441_e.func_175625_s(pos);
        checkCrouchEdge(player, tile);
        Method escape = ClientPlayerEntity.class.getDeclaredMethod("func_244389_i", double.class, double.class);
        escape.setAccessible(true);
        int failures = 0;
        for (double slope : new double[]{0, 2, 5, 15, 30}) {
            tile.setAnimation(new SculptureTransform(128, 1, 128, 0, 0, 0, 0, 31, slope, 64, .5, 64), null);
            PanelFrame frame = tile.frame();
            Vector3d middle = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, frame.localBox.func_189972_c()));
            player.func_70107_b(middle.field_72450_a, 105, middle.field_72449_c);
            AxisAlignedBB body = player.func_174813_aQ();
            double support = frame.hull().support(body, 95, 105, .25);
            if (!Double.isFinite(support)) throw new AssertionError("Missing test support");
            player.func_70107_b(middle.field_72450_a, support + SculptureCollision.SKIN, middle.field_72449_c);
            player.func_213317_d(Vector3d.field_186680_a);
            double half = player.func_213311_cf() * .35;
            for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1})
                escape.invoke(player, middle.field_72450_a + x * half, middle.field_72449_c + z * half);
            Vector3d velocity = player.func_213322_ci();
            boolean nudged = Math.abs(velocity.field_72450_a) > 1e-8 || Math.abs(velocity.field_72449_c) > 1e-8;
            System.out.println("SCULPTURE_ESCAPE slope=" + slope + " nudge=" + velocity);
            if (nudged) failures++;
            player.func_230245_c_(true);
            for (int tick = 0; tick < 40; tick++) {
                Vector3d before = player.func_213303_ch();
                Vector3d motion = new Vector3d(.04, -.08, .025);
                player.func_213317_d(motion);
                player.func_213315_a(MoverType.SELF, motion);
                Vector3d actual = player.func_213303_ch().func_178788_d(before);
                if (Math.abs(actual.field_72450_a - .04) > 1e-8 || Math.abs(actual.field_72449_c - .025) > 1e-8
                    || SculptureCollision.contact(player) == null || !player.func_233570_aj_())
                    throw new AssertionError("Client movement/contact failed on slope " + slope + " tick=" + tick + " actual=" + actual);
                for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1})
                    escape.invoke(player, player.func_226277_ct_() + sx * half, player.func_226281_cx_() + sz * half);
                Vector3d afterEscape = player.func_213322_ci();
                if (Math.abs(afterEscape.field_72450_a - motion.field_72450_a) > 1e-8
                    || Math.abs(afterEscape.field_72449_c - motion.field_72449_c) > 1e-8)
                    throw new AssertionError("Escape check changed walking velocity on slope " + slope);
            }
        }
        if (failures != 0) throw new AssertionError("Standing client was pushed out of " + failures + " angled surfaces");
        BlockPos stone = pos.func_177982_a(-3, 0, -3);
        mc.field_71441_e.func_180501_a(stone, Blocks.field_150348_b.func_176223_P(), 3);
        player.func_70107_b(stone.func_177958_n() + .1, stone.func_177956_o() + .1, stone.func_177952_p() + .5);
        player.func_213317_d(Vector3d.field_186680_a);
        escape.invoke(player, player.func_226277_ct_(), player.func_226281_cx_());
        if (player.func_213322_ci().func_189985_c() < .001)
            throw new AssertionError("Ordinary solid blocks must retain vanilla escape behavior");
        System.out.println("SCULPTURE_GAME_CHECKS walking=200 ordinaryBlockEscape=true");
        checkPropulsion(mc, tile, pos);
    }

    private void checkCrouchEdge(ClientPlayerEntity player, Sculpture.Tile tile) throws Exception {
        tile.setAnimation(new SculptureTransform(80, 16, 80, 0, 0, 0, 0, 45, 0, 40, 8, 40), null);
        SculptureHull hull = tile.frame().hull();
        Vector3d outward = hull.axes[3], tangent = hull.axes[5];
        double halfWidth = player.func_213311_cf() / 2.0;
        double overhang = halfWidth * (Math.abs(outward.field_72450_a) + Math.abs(outward.field_72449_c));
        Method edge = net.minecraft.entity.player.PlayerEntity.class.getDeclaredMethod(
            "func_225514_a_", Vector3d.class, MoverType.class);
        edge.setAccessible(true);
        player.field_71075_bZ.field_75100_b = false;
        player.field_71158_b.field_228350_h_ = true;
        try {
            for (int sample = 0; sample <= 60; sample++) {
                Vector3d point = hull.center.func_178787_e(outward.func_186678_a(2.5 + overhang - 2e-5))
                    .func_178787_e(tangent.func_186678_a(-1.5 + sample * .05));
                player.func_70107_b(point.field_72450_a, hull.bounds.field_72337_e + SculptureCollision.SKIN, point.field_72449_c);
                player.func_230245_c_(true);
                Vector3d input = outward.func_186678_a(.03).func_178787_e(tangent.func_186678_a(.03));
                Vector3d allowed = (Vector3d) edge.invoke(player, input, MoverType.SELF);
                double along = allowed.func_72430_b(tangent);
                if (Math.abs(along - .03) > 1e-6) {
                    System.out.println("SCULPTURE_CROUCH_EDGE sample=" + sample + " input=" + input + " allowed=" + allowed);
                    throw new AssertionError("Crouching on the rotated edge lost tangent movement: " + along);
                }
                AxisAlignedBB probe = player.func_174813_aQ().func_191194_a(allowed)
                    .func_72317_d(0, -SculptureStepHeight.of(player), 0);
                if (!hull.overlaps(probe, 1e-7)) throw new AssertionError("Crouch clip allowed stepping off the Sculpture");
                Vector3d before = player.func_213303_ch();
                player.func_213315_a(MoverType.SELF, input.func_72441_c(0, -.08, 0));
                Vector3d moved = player.func_213303_ch().func_178788_d(before);
                if (Math.abs(moved.func_72430_b(tangent) - .03) > 1e-6 || moved.func_72430_b(outward) > 3e-5
                    || !player.func_233570_aj_())
                    throw new AssertionError("Full crouched movement lost smooth edge support: " + moved);
            }
            player.field_71158_b.field_228350_h_ = false;
            Vector3d free = outward.func_186678_a(.03);
            if (!free.equals(edge.invoke(player, free, MoverType.SELF)))
                throw new AssertionError("Releasing crouch must allow walking off the edge");
            System.out.println("SCULPTURE_CROUCH_EDGE smoothSamples=61 rotationY=45 size=5x1x5");
        } finally {
            player.field_71158_b.field_228350_h_ = false;
        }
    }

    private void checkPropulsion(Minecraft mc, Sculpture.Tile tile, BlockPos pos) {
        ClientPlayerEntity player = mc.field_71439_g;
        player.field_71075_bZ.field_75100_b = false;
        tile.setAnimation(new SculptureTransform(256, 1, 256, 0, 0, 0, 0, 0, 0, 128, .5, 128), null);
        net.minecraft.block.Block gel = net.portalmod.core.init.BlockInit.PROPULSION_GEL.get();
        for (int u = 0; u < 16; u++) for (int v = 0; v < 16; v++)
            tile.setCoat(new SculptureSquare(net.minecraft.util.Direction.UP, u, v), gel);
        for (GelSettings settings : new GelSettings[]{GelSettings.DEFAULT,
            new GelSettings(GelVolume.centered(32), 100, 0, 60, 50),
            new GelSettings(GelVolume.centered(32), 100, 0, 0, 2)}) {
            GelHelper.update(mc.field_71441_e, pos, settings == GelSettings.DEFAULT ? null : settings);
            double[] flat = propulsionRun(player, tile, 0);
            if (settings.propulsionSpeed == 60 && (Math.abs(flat[0] - .125) > 1e-6
                || Math.abs(flat[flat.length - 1] - 3) > 1e-5))
                throw new AssertionError("Configured helper must accelerate at 50 blocks/s² and reach 60 blocks/s");
            if (settings.propulsionAcceleration == 2 && Math.abs(flat[0] - .005) > 1e-6)
                throw new AssertionError("Acceleration-only helper must apply its configured gain");
            for (double angle : new double[]{-60, -45, -5, 5, 30, 45, 60}) {
                double[] slope = propulsionRun(player, tile, angle);
                double error = 0;
                for (int tick = 0; tick < flat.length; tick++) error = Math.max(error, Math.abs(flat[tick] - slope[tick]));
                System.out.println("SCULPTURE_PROPULSION angle=" + angle + " speed=" + settings.propulsionSpeed
                    + " acceleration=" + settings.propulsionAcceleration + " flat=" + flat[flat.length - 1]
                    + " slope=" + slope[slope.length - 1] + " maxError=" + error);
                if (error > 1e-5) throw new AssertionError("Slope changed propulsion speed/acceleration at " + angle + " degrees");
            }
        }
        GelHelper.update(mc.field_71441_e, pos, null);
    }

    private double[] propulsionRun(ClientPlayerEntity player, Sculpture.Tile tile, double angle) {
        tile.setAnimation(new SculptureTransform(256, 1, 256, 0, 0, 0, 0, 0, angle, 128, .5, 128), null);
        PanelFrame frame = tile.frame();
        Vector3d middle = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, frame.localBox.func_189972_c()));
        player.field_70177_z = 0;
        player.func_213317_d(Vector3d.field_186680_a);
        double[] speeds = new double[80];
        for (int tick = 0; tick < speeds.length; tick++) {
            player.func_70107_b(middle.field_72450_a, 110, middle.field_72449_c);
            double support = frame.hull().support(player.func_174813_aQ(), 95, 115, .25);
            player.func_70107_b(middle.field_72450_a, support + SculptureCollision.SKIN, middle.field_72449_c);
            player.func_230245_c_(true);
            player.func_213317_d(player.func_213322_ci().func_216372_d(1, 0, 1).func_72441_c(0, -.0784, 0));
            if (!PanelMotion.onPropulsion(player)) throw new AssertionError("Missing propulsion contact: angle=" + angle + " tick=" + tick);
            player.func_213352_e(new Vector3d(1, 0, 0));
            speeds[tick] = player.func_213322_ci().field_72450_a;
        }
        return speeds;
    }
}
