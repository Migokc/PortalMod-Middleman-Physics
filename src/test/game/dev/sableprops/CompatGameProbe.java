package dev.sableprops;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.AbstractOption;
import net.minecraft.client.settings.GraphicsFanciness;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

final class CompatGameProbe {
    private interface Check { void run() throws Exception; }
    private static final List<String> failures = new ArrayList<>();
    private static void check(String name, Check test) {
        try { test.run(); System.out.println("COMPAT_PASS " + name); }
        catch (Throwable error) { failures.add(name + ": " + error); error.printStackTrace(); System.out.println("COMPAT_FAIL " + name + ": " + error); }
    }
    static void check(Minecraft mc) throws Exception {
        BlockPos pos = new BlockPos(mc.field_71439_g.func_226277_ct_() + 4, 100, mc.field_71439_g.func_226281_cx_());
        check("steep-sculpture-launch-momentum", () -> SteepRampGameProbe.check(mc.field_71439_g,pos.func_177982_a(30,30,0)));
        Sculpture.Tile tile = sculpture(mc.field_71441_e, pos);
        Vector3d center = tile.frame().hull().center;
        Vector3d from = center.func_72441_c(0, 0, 4), to = center.func_72441_c(0, 0, -4);
        check("sculpture-ray-nearest-entry", () -> {
            RayTraceContext ray = new RayTraceContext(from, to, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null);
            BlockRayTraceResult hit = Sculpture.mergeRaycastHit(mc.field_71441_e, ray, mc.field_71441_e.func_217299_a(ray));
            require(hit instanceof Sculpture.Hit && Math.abs(from.func_72438_d(hit.func_216347_e()) - 2.5) < 1e-5, "Ray must hit near face: " + hit.func_216347_e());
        });
        check("aperture-laser-sculpture", () -> {
            Class<?> type = Class.forName("org.lex.apertureprops.tile.LaserEmitterTileEntity");
            Object emitter = type.newInstance();
            Method clip = type.getDeclaredMethod("clipBlockingBlock", World.class, Vector3d.class, Vector3d.class); clip.setAccessible(true);
            BlockRayTraceResult hit = (BlockRayTraceResult) clip.invoke(emitter, mc.field_71441_e, from, to);
            require(hit instanceof Sculpture.Hit && Math.abs(from.func_72438_d(hit.func_216347_e()) - 2.5) < 1e-5, "Laser must stop at visible face");
        });
        check("sculpture-tile-material-transmission", () -> {
            Class<?> type = Class.forName("org.lex.apertureprops.tile.LaserEmitterTileEntity");
            Object emitter = type.newInstance();
            Method blocks = type.getDeclaredMethod("blocksLaser", World.class, BlockState.class, BlockPos.class); blocks.setAccessible(true);
            Method clip = type.getDeclaredMethod("clipBlockingBlock", World.class, Vector3d.class, Vector3d.class); clip.setAccessible(true);
            BlockState transparent = null;
            for (Block block : ForgeRegistries.BLOCKS) {
                BlockState state = block.func_176223_P();
                if (!state.func_196952_d(mc.field_71441_e, pos).func_197766_b()
                    && !(Boolean) blocks.invoke(emitter, mc.field_71441_e, state, pos)) { transparent = state; break; }
            }
            require(transparent != null, "No laser-passable solid material fixture");
            Vector3d entry = new Vector3d(pos.func_177958_n() + .5, 101.5, pos.func_177952_p() + 4);
            Vector3d end = entry.func_72441_c(0, 0, -1.2);
            Sculpture.Hit square = Sculpture.trace(mc.field_71441_e, entry, end, 1);
            require(square != null, "Missing tile fixture");
            tile.setMaterial(square.square, transparent, Direction.SOUTH);
            try {
                BlockRayTraceResult hit = (BlockRayTraceResult) clip.invoke(emitter, mc.field_71441_e, entry, end);
                require(!(hit instanceof Sculpture.Hit), "Laser blocked by tile painted with passable material " + transparent);
                Vector3d neighbor = entry.func_72441_c(1, 0, 0);
                require(clip.invoke(emitter, mc.field_71441_e, neighbor, neighbor.func_72441_c(0, 0, -1.2)) instanceof Sculpture.Hit,
                    "Material transmission leaked into neighboring tile");
                BlockRayTraceResult far = (BlockRayTraceResult) clip.invoke(emitter, mc.field_71441_e, entry, entry.func_72441_c(0, 0, -5));
                require(far instanceof Sculpture.Hit && ((Sculpture.Hit) far).side == Direction.NORTH,
                    "Transparent entry also bypassed the opaque opposite tile");
                BlockRayTraceResult inside = (BlockRayTraceResult) clip.invoke(emitter, mc.field_71441_e, end, entry.func_72441_c(0, 0, -5));
                require(inside instanceof Sculpture.Hit && ((Sculpture.Hit) inside).side == Direction.NORTH,
                    "Ray beginning inside bypassed the opaque exit tile");
                Sculpture.Hit exit = (Sculpture.Hit) far;
                tile.setMaterial(exit.square, transparent, Direction.NORTH);
                BlockPos behind = pos.func_177982_a(0, 1, -2);
                BlockState old = mc.field_71441_e.func_180495_p(behind);
                try {
                    require(!(clip.invoke(emitter, mc.field_71441_e, entry, entry.func_72441_c(0, 0, -5)) instanceof Sculpture.Hit),
                        "Matching transparent exit still blocked beam");
                    mc.field_71441_e.func_180501_a(behind, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), 2);
                    BlockRayTraceResult wall = (BlockRayTraceResult) clip.invoke(emitter, mc.field_71441_e, entry, entry.func_72441_c(0, 0, -7));
                    require(wall.func_216346_c() == RayTraceResult.Type.BLOCK && wall.func_216350_a().equals(behind), "Transmission skipped real blocker behind Sculpture");
                } finally {
                    mc.field_71441_e.func_180501_a(behind, old, 2);
                    tile.setMaterial(exit.square, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), Direction.NORTH);
                }
            } finally { tile.setMaterial(square.square, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), Direction.SOUTH); }
        });
        check("glacier-laser-tile-material-transmission", () -> {
            Class<?> type = Class.forName("net.glacier.common.sorted.laser.LaserEmitterTileEntity");
            Object emitter = type.newInstance();
            Method ray = java.util.Arrays.stream(type.getDeclaredMethods()).filter(method -> method.getName().contains("beamHitsSculptures")
                && java.util.Arrays.equals(method.getParameterTypes(), new Class<?>[]{World.class, RayTraceContext.class})).findFirst().get(); ray.setAccessible(true);
            Vector3d entry = new Vector3d(pos.func_177958_n() + .5, 101.5, pos.func_177952_p() + 4), end = entry.func_72441_c(0, 0, -1.2);
            Sculpture.Hit square = Sculpture.trace(mc.field_71441_e, entry, end, 1);
            tile.setMaterial(square.square, net.minecraft.block.Blocks.field_150359_w.func_176223_P(), Direction.SOUTH);
            try {
                RayTraceContext context = new RayTraceContext(entry, end, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null);
                require(!(ray.invoke(emitter, mc.field_71441_e, context) instanceof Sculpture.Hit), "Glacier beam blocked by glass tile");
            } finally { tile.setMaterial(square.square, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), Direction.SOUTH); }
        });
        check("portal-shot-tile-material-transmission", () -> {
            BlockState transparent = null;
            for (Block block : ForgeRegistries.BLOCKS) {
                BlockState state = block.func_176223_P();
                if (state.func_235714_a_(net.portalmod.core.init.BlockTagInit.PORTAL_TRANSPARENT)
                    && !state.func_196952_d(mc.field_71441_e, pos).func_197766_b()) { transparent = state; break; }
            }
            require(transparent != null, "No portal-transparent solid material fixture");
            Vector3d entry = new Vector3d(pos.func_177958_n() + .5, 101.5, pos.func_177952_p() + 4), end = entry.func_72441_c(0, 0, -1.2);
            Sculpture.Hit square = Sculpture.trace(mc.field_71441_e, entry, end, 1);
            tile.setMaterial(square.square, transparent, Direction.SOUTH);
            try {
                RayTraceContext context = new RayTraceContext(entry, end, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null);
                require(!(LinkedPanelPortals.clip(mc.field_71441_e, context, mc.field_71441_e.func_217299_a(context)) instanceof Sculpture.Hit), "Portal shot blocked by transparent tile");
                Vector3d neighbor = entry.func_72441_c(1, 0, 0);
                context = new RayTraceContext(neighbor, neighbor.func_72441_c(0, 0, -1.2), RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null);
                require(LinkedPanelPortals.clip(mc.field_71441_e, context, mc.field_71441_e.func_217299_a(context)) instanceof Sculpture.Hit, "Portal transparency leaked to neighbor");
            } finally { tile.setMaterial(square.square, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), Direction.SOUTH); }
        });
        check("third-person-camera-sculpture", () -> {
            net.minecraft.client.renderer.ActiveRenderInfo camera = new net.minecraft.client.renderer.ActiveRenderInfo();
            Method position = camera.getClass().getDeclaredMethod("func_216774_a", Vector3d.class); position.setAccessible(true); position.invoke(camera, from);
            java.lang.reflect.Field world = camera.getClass().getDeclaredField("field_216790_b"); world.setAccessible(true); world.set(camera, mc.field_71441_e);
            java.lang.reflect.Field entity = camera.getClass().getDeclaredField("field_216791_c"); entity.setAccessible(true); entity.set(camera, mc.field_71439_g);
            Method zoom = camera.getClass().getDeclaredMethod("func_216779_a", double.class); zoom.setAccessible(true);
            double distance = (Double) zoom.invoke(camera, 8.0);
            require(distance < 2.7, "Camera passed through Sculpture: " + distance);
        });
        check("fabulous-retains-last-setting", () -> {
            GraphicsFanciness before = mc.field_71474_y.field_238330_f_;
            try {
                mc.field_71474_y.field_238330_f_ = GraphicsFanciness.FANCY;
                AbstractOption.field_216712_s.func_216722_a(mc.field_71474_y, 1);
                require(mc.field_71474_y.field_238330_f_ == GraphicsFanciness.FANCY, "Unavailable graphics mode changed effective selection");
                net.minecraft.util.text.ITextComponent message = AbstractOption.field_216712_s.func_238157_c_(mc.field_71474_y);
                com.google.gson.JsonObject serialized = new com.google.gson.JsonParser().parse(net.minecraft.util.text.ITextComponent.Serializer.func_150696_a(message)).getAsJsonObject();
                require(serialized.getAsJsonArray("with").get(1).getAsJsonObject().get("strikethrough").getAsBoolean(), "Unavailable selection must be visibly struck through");
                require(AbstractOption.field_216712_s.func_238246_b_().isPresent(), "Blocked option must explain restriction on hover");
                mc.field_71474_y.field_238330_f_ = GraphicsFanciness.FAST;
                AbstractOption.field_216712_s.func_216722_a(mc.field_71474_y, 2);
                require(mc.field_71474_y.field_238330_f_ == GraphicsFanciness.FAST, "Fast-to-Fabulous changed effective selection");
            } finally { mc.field_71474_y.field_238330_f_ = before; }
        });
        check("pehkui-render-models", () -> PehkuiModelGameProbe.check(mc));
        check("size-gel-render-models", () -> PehkuiModelGameProbe.checkMoreGelsSize(mc));
        check("local-held-prediction", () -> PehkuiModelGameProbe.checkHeldPrediction(mc));
        CompletableFuture<Void> serverDone = new CompletableFuture<>();
        check("sculpture-piston-transparent-foreground", () -> LayeringGameProbe.check(mc));
        check("exact-decoration-beam-surfaces", () -> DecorationLightGameProbe.check(mc));
        check("sculpture-lighting-shadows", () -> dev.sableprops.client.SculptureLightingGameProbe.check(mc));
        check("sculpture-wireless-outline", () -> WirelessOutlineGameProbe.check(mc));
        mc.func_71401_C().execute(() -> {
            try { server(mc.func_71401_C().func_241755_D_(), pos.func_177982_a(16, 0, 0)); serverDone.complete(null); }
            catch (Throwable error) { serverDone.completeExceptionally(error); }
        });
        serverDone.get(30, TimeUnit.SECONDS);
        if (!failures.isEmpty()) throw new AssertionError(failures.toString());
        System.out.println("COMPAT_SUITE_PASS");
    }
    private static void server(ServerWorld world, BlockPos pos) throws Exception {
        check("aperture-1.2.1-portals-and-helpers", () -> ApertureUpdateGameProbe.check(world, pos.func_177982_a(280,40,0)));
        check("vertical-sculpture-wall-slide", () -> GelPhysicsUpdateGameProbe.verticalWall(world,pos.func_177982_a(240,20,0)));
        check("aperture-platform-physics-shells", () -> GelPhysicsUpdateGameProbe.platforms(world,pos.func_177982_a(250,20,0)));
        check("new-gels-moving-surfaces", () -> GelPhysicsUpdateGameProbe.sizeGel(world,pos.func_177982_a(200,20,0)));
        check("new-gels-both-panels", () -> GelPhysicsUpdateGameProbe.panels(world,pos.func_177982_a(300,20,0)));
        check("clipbrush-physics-hull", () -> GelPhysicsUpdateGameProbe.zone(world,pos.func_177982_a(210,20,0)));
        check("rotated-hull-buoyancy", () -> GelPhysicsUpdateGameProbe.buoyancy(world,pos.func_177982_a(220,20,0)));
        check("glacier-tri-shot-held-carry", () -> TriShotCarryGameProbe.check(world,pos.func_177982_a(175,65,0)));
        check("glacier-0.1.8-physics", () -> GlacierUpdateGameProbe.check(world,pos.func_177982_a(150,70,0)));
        check("world-object-native-chunk-save", () -> WorldObjectSaveGameProbe.check(world,pos.func_177982_a(120,40,0)));
        check("gel-guns-sculpture-and-cleansing", () -> GelGunGameProbe.check(world, pos.func_177982_a(80, 60, 0)));
        check("adhesion-and-attraction-physics", () -> AdhesionGameProbe.check(world, pos.func_177982_a(64, 40, 0)));
        FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000043"), "CompatTest"));
        player.field_71075_bZ.field_75101_c = true;
        Sculpture.Tile tile = sculpture(world, pos);
        check("world-object-storage", () -> WorldObjectGameProbe.check(world, pos.func_177982_a(48, 30, 0)));
        check("sculpture-reflection-full-laser-paths", () -> SculptureLaserGameProbe.check(world, pos.func_177982_a(32, 40, 0)));
        check("crouched-piston-sculpture-anchor", () -> {
            player.func_70107_b(pos.func_177958_n() + 1.5, 104, pos.func_177952_p() + 1.5);
            player.func_226284_e_(true);
            ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops:hydraulic_piston")));
            player.func_184611_a(Hand.MAIN_HAND, stack);
            Vector3d from = tile.frame().hull().center.func_72441_c(0, 4, 0);
            Sculpture.Hit hit = Sculpture.trace(world, from, from.func_72441_c(0, -8, 0), 1);
            require(hit != null, "Missing Sculpture fixture");
            require(Sculpture.canEdit(player, hit.tile.func_174877_v(), new BlockPos(hit.func_216347_e()), stack), "Fixture cannot edit Sculpture");
            PistonAnchor anchor = PistonAnchor.from(hit, true);
            require(anchor.resolve(world) != null, "Fixture anchor cannot resolve");
            require(HydraulicPiston.handles(stack), "Fixture item is not a hydraulic piston");
            Sculpture.use(player, Hand.MAIN_HAND, hit, SculptureNetwork.Edit.USE, Direction.UP);
            net.minecraft.nbt.CompoundNBT pending = stack.func_179543_a("SablePistonFoot");
            require(pending != null && pending.func_74767_n("Sculpture"), "Crouch routed piston to Minecraft grid instead of Sculpture tile");
        });
        Entity cube = ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
        int index = 0;
        for (String id : new String[]{"physics_repulsion_field_field", "force_deflection_field_field", "closed_solid_field_field", "compressed_smoke_field_field", "light_disruption_field_field", "refractive_smokescreen_field_field"}) {
            BlockPos field = pos.func_177982_a(0, 0, 6 + index++ * 3);
            check("prop-field-" + id, () -> {
                Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier", id));
                require(block != null, "Missing Glacier field " + id);
                BlockState state = block.func_176223_P();
                connect(world, field, state, id);
                VoxelShape expected = block.func_220071_b(state, world, field, ISelectionContext.func_216374_a(cube));
                VoxelShape actual = PanelCollisions.shape(world, field, state, cube);
                require(expected.func_197766_b() == actual.func_197766_b(), "Physics shape differs from Glacier prop policy");
            });
        }
        check("aperture-reflective-and-absorbing-fields", () -> {
            Class<?> emitterType = Class.forName("org.lex.apertureprops.tile.LaserEmitterTileEntity");
            net.minecraft.tileentity.TileEntity emitter = (net.minecraft.tileentity.TileEntity) emitterType.newInstance();
            BlockPos field = pos.func_177982_a(0, 4, 32);
            emitter.func_226984_a_(world, field.func_177982_a(0, 0, 4));
            Method run = emitterType.getDeclaredMethod("runLaserRaycast", Vector3d.class, Vector3d.class, List.class, List.class, List.class, boolean.class); run.setAccessible(true);
            Method clip = emitterType.getDeclaredMethod("clipBlockingBlock", World.class, Vector3d.class, Vector3d.class); clip.setAccessible(true);
            for (String id : new String[]{"refractive_smokescreen_field_field", "light_disruption_field_field"}) {
                Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier", id));
                for (BlockState state : block.func_176194_O().func_177619_a()) {
                    // Both halves are the same plane; exercise each orientation once.
                    boolean upper = state.func_206871_b().entrySet().stream().anyMatch(e -> e.getKey().func_177701_a().equals("half") && e.getValue().toString().equals("upper"));
                    if (upper) continue;
                    for (Direction side : Direction.values()) world.func_180501_a(field.func_177972_a(side), net.minecraft.block.Blocks.field_150350_a.func_176223_P(), 2);
                    connect(world, field, state, id);
                    VoxelShape shape = (VoxelShape) block.getClass().getMethod("getFieldShape", BlockState.class).invoke(block, state);
                    AxisAlignedBB box = shape.func_197752_a().func_186670_a(field);
                    Vector3d normal = box.func_216364_b() < .3 ? new Vector3d(1, 0, 0)
                        : box.func_216360_c() < .3 ? new Vector3d(0, 1, 0) : new Vector3d(0, 0, 1);
                    for (int sign : new int[]{-1, 1}) {
                        Vector3d outward = normal.func_186678_a(sign), start = box.func_189972_c().func_178787_e(outward.func_186678_a(2));
                        Vector3d end = start.func_178788_d(outward.func_186678_a(4));
                        BlockRayTraceResult hit = (BlockRayTraceResult) clip.invoke(emitter, world, start, end);
                        require(hit.func_216346_c() == RayTraceResult.Type.BLOCK && hit.func_216350_a().equals(field), "Aperture beam missed field: " + id + " " + state + " sign=" + sign);
                        if (id.startsWith("refractive")) {
                            List<Vector3d> points = new ArrayList<>();
                            run.invoke(emitter, start, outward.func_216371_e(), points, new ArrayList<Vector3d>(), new ArrayList<Integer>(), false);
                            boolean reflected = false;
                            for (int i = 1; i < points.size(); i++) reflected |= points.get(i).func_178788_d(points.get(i - 1)).func_72430_b(outward) > .5;
                            require(reflected, "Aperture laser did not reflect away from field plane: " + points);
                        }
                    }
                }
            }
        });
        check("pellet-bounces-on-sculpture", () -> {
            Vector3d center = tile.frame().hull().center;
            Class<?> type = Class.forName("ua.axolotl.portalmodadditions.entity.EnergyPelletEntity");
            Entity pellet = (Entity) type.getConstructor(World.class, double.class, double.class, double.class)
                .newInstance(world, center.field_72450_a, center.field_72448_b, center.field_72449_c + 1.6);
            type.getMethod("setPelletMotion", Vector3d.class).invoke(pellet, new Vector3d(0, 0, -.4));
            pellet.func_70071_h_();
            require(pellet.func_213322_ci().field_72449_c > 0, "Pellet entered Sculpture instead of bouncing");
        });
        check("pellet-respects-tile-material", () -> {
            Vector3d center = tile.frame().hull().center;
            Vector3d start = center.func_72441_c(0, 0, 1.6), end = start.func_72441_c(0, 0, -.4);
            Sculpture.Hit hit = Sculpture.trace(world, start, end, 1);
            BlockState material = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft:torch")).func_176223_P();
            require(material.func_196952_d(world, pos).func_197766_b(), "Pellet fixture must have no collision");
            tile.setMaterial(hit.square, material, Direction.SOUTH);
            try {
                Class<?> type = Class.forName("ua.axolotl.portalmodadditions.entity.EnergyPelletEntity");
                Entity pellet = (Entity) type.getConstructor(World.class, double.class, double.class, double.class)
                    .newInstance(world, start.field_72450_a, start.field_72448_b, start.field_72449_c);
                type.getMethod("setPelletMotion", Vector3d.class).invoke(pellet, new Vector3d(0, 0, -.4));
                pellet.func_70071_h_();
                require(pellet.func_213322_ci().field_72449_c < 0, "Pellet bounced on a non-colliding tile material");
            } finally { tile.setMaterial(hit.square, net.minecraft.block.Blocks.field_150348_b.func_176223_P(), Direction.SOUTH); }
        });
        check("franken-hop-physics-facing", () -> {
            BlockPos floor = pos.func_177982_a(10, 0, 0);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
                world.func_180501_a(floor.func_177982_a(x, 0, z), net.minecraft.block.Blocks.field_150348_b.func_176223_P(), 2);
            Entity franken = createAddon(world, "FRANKEN_TURRET_CUBE");
            franken.func_70107_b(floor.func_177958_n() + .5, floor.func_177956_o() + 1.02, floor.func_177952_p() + .5);
            require(world.func_217376_c(franken), "Cannot spawn FrankenTurret fixture");
            Object simulation = simulation(world);
            try {
                simulate(simulation, 20);
                NativeSpace.Body body = body(simulation, franken);
                body.snapRotation(net.minecraft.util.math.vector.Vector3f.field_229181_d_.func_229187_a_(90));
                body.velocity(Vector3d.field_186680_a);
                franken.func_213317_d(Vector3d.field_186680_a);
                franken.field_70177_z = 0;
                require(PropSimulation.bottomSupported((net.portalmod.common.entities.TestElementEntity) franken), "Franken fixture has no bottom support");
                Method step = franken.getClass().getDeclaredMethod("doStep"); step.setAccessible(true); step.invoke(franken);
                Vector3d motion = franken.func_213322_ci();
                require(motion.field_72450_a > .19 && Math.abs(motion.field_72449_c) < .001,
                    "Hop followed entity yaw instead of physics front: " + motion);
            } finally { franken.func_70106_y(); }
        });
        check("glacier-fizzler-exemptions", () -> {
            String[] fields = {"matter_inquisition_field_field", "matter_inquisition_field_field", "fizzle_proof_cube_fizzler_field"};
            String[] cubes = {"portalmod:storage_cube", "glacier:fizzle_proof_cube", "glacier:fizzle_proof_cube"};
            boolean[] fizzles = {true, false, true};
            for (int i = 0; i < fields.length; i++) {
                BlockPos field = pos.func_177982_a(10, 0, 40 + i * 4);
                Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier", fields[i]));
                connect(world, field, block.func_176223_P(), fields[i]);
                net.portalmod.common.entities.TestElementEntity prop = (net.portalmod.common.entities.TestElementEntity)
                    ForgeRegistries.ENTITIES.getValue(new ResourceLocation(cubes[i])).func_200721_a(world);
                prop.func_70107_b(field.func_177958_n() + .5, field.func_177956_o() + .1, field.func_177952_p() + .5);
                require(world.func_217376_c(prop), "Cannot spawn fizzler fixture");
                try {
                    simulate(simulation(world), 2);
                    require(prop.isFizzling() == fizzles[i], "Fizzler exemption differs from tooltip: " + cubes[i] + " / " + fields[i]);
                } finally { prop.func_70106_y(); }
            }
        });
        check("native-hardlight-plate", () -> {
            BlockPos anchor = pos.func_177982_a(20, 10, 0);
            Entity bridge = createAddon(world, "HARD_LIGHT");
            bridge.func_70107_b(anchor.func_177958_n() + .5, anchor.func_177956_o(), anchor.func_177952_p() + .5);
            bridge.getClass().getMethod("setSegment", float.class, float.class).invoke(bridge, 4f, 0f);
            bridge.getClass().getField("lifeTimer").setInt(bridge, 200);
            require(world.func_217376_c(bridge), "Cannot spawn bridge fixture");
            Entity prop = ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
            prop.func_70107_b(anchor.func_177958_n() + .5, anchor.func_177956_o() + 1, anchor.func_177952_p() + .5);
            require(world.func_217376_c(prop), "Cannot spawn bridge prop");
            Object simulation = simulation(world);
            try {
                simulate(simulation, 40);
                require(Math.abs(prop.func_226278_cu_() - anchor.func_177956_o()) < .06,
                    "Prop did not rest on visible bridge plane: " + prop.func_226278_cu_());
                double onPlate = prop.func_226278_cu_();
                bridge.func_70071_h_();
                require(Math.abs(prop.func_226278_cu_() - onPlate) < 1e-6, "Bridge entity correction moved a native prop");
                bridge.getClass().getMethod("setGhost", boolean.class).invoke(bridge, true);
                simulate(simulation, 15);
                require(prop.func_226278_cu_() < anchor.func_177956_o() - .2, "Ghost bridge retained physics collision");
            } finally { prop.func_70106_y(); bridge.func_70106_y(); }
        });
    }
    private static Entity createAddon(ServerWorld world, String field) throws Exception {
        Object registry = Class.forName("ua.axolotl.portalmodadditions.core.init.ModEntityTypes").getField(field).get(null);
        net.minecraft.entity.EntityType<?> type = (net.minecraft.entity.EntityType<?>) registry.getClass().getMethod("get").invoke(registry);
        return type.func_200721_a(world);
    }
    private static Object simulation(ServerWorld world) throws Exception {
        java.lang.reflect.Field levels = PropSimulation.class.getDeclaredField("LEVELS"); levels.setAccessible(true);
        Object simulation = ((java.util.Map<?, ?>) levels.get(null)).get(world);
        require(simulation != null, "Physics simulation did not claim the fixture prop"); return simulation;
    }
    private static void simulate(Object simulation, int ticks) throws Exception {
        Method tick = PropSimulation.class.getDeclaredMethod("tick"); tick.setAccessible(true);
        for (int i = 0; i < ticks; i++) tick.invoke(simulation);
    }
    private static NativeSpace.Body body(Object simulation, Entity entity) throws Exception {
        java.lang.reflect.Field props = PropSimulation.class.getDeclaredField("props"); props.setAccessible(true);
        Object prop = ((java.util.Map<?, ?>) props.get(simulation)).get(entity);
        java.lang.reflect.Field body = prop.getClass().getDeclaredField("body"); body.setAccessible(true);
        return (NativeSpace.Body) body.get(prop);
    }
    private static void connect(ServerWorld world, BlockPos pos, BlockState state, String id) throws Exception {
        Block field = state.func_177230_c();
        Method valid = field.getClass().getMethod("isValidConnection", BlockState.class, BlockState.class, Direction.class);
        net.minecraft.state.Property<?> axis = state.func_206871_b().keySet().stream().filter(p -> p.func_177701_a().equals("axis")).findFirst().get();
        Direction direction = Direction.func_211699_a((Direction.Axis) state.func_206871_b().get(axis), Direction.AxisDirection.POSITIVE);
        Block emitter = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("glacier", id.substring(0, id.length() - 6) + "_emitter"));
        for (Direction side : new Direction[]{direction, direction.func_176734_d()}) {
            boolean found = false;
            for (BlockState candidate : emitter.func_176194_O().func_177619_a()) {
                if ((Boolean) valid.invoke(field, state, candidate, side)) {
                    world.func_180501_a(pos.func_177972_a(side), candidate, 2); found = true; break;
                }
            }
            require(found, "No active emitter state for field fixture");
        }
        world.func_180501_a(pos, state, 2);
    }
    private static Sculpture.Tile sculpture(World world, BlockPos pos) {
        world.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
        Sculpture.Tile tile = (Sculpture.Tile) world.func_175625_s(pos);
        tile.setAnimation(new SculptureTransform(48, 48, 48, 0, 0, 0, 0, 0, 0, 24, 24, 24), null);
        return tile;
    }
    private static void require(boolean yes, String reason) { if (!yes) throw new AssertionError(reason); }
}
