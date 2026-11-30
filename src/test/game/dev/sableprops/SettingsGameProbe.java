package dev.sableprops;

import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.EntityInit;

final class SettingsGameProbe {
    private static CompletableFuture<TestElementEntity> entity;
    private static int wait;
    static boolean tick(Minecraft game) throws Exception {
        boolean expected=Boolean.getBoolean("sableprops.expectedPhysics");
        if(entity==null) {
            require(ModSettings.physics(game.field_71441_e)==expected,"Client did not receive server physics policy");
            require(ModSettings.physicsPreference()==expected,"Physics fixture configuration was not loaded");
            require(ModList.get().getModContainerById("sableprops").get().getCustomExtension(ExtensionPoint.CONFIGGUIFACTORY).isPresent(),"Forge Mods menu has no configuration screen");
            dev.sableprops.client.PortalOptimizationGameProbe.check(game);
            entity=new CompletableFuture<>();
            game.func_71401_C().execute(()-> {
                try {
                    ServerWorld world=game.func_71401_C().func_241755_D_();
                    require(ModSettings.physics(world)==expected,"Server physics policy differs from preference");
                    ModSettings.PHYSICS_PROPS.set(!expected);
                    require(ModSettings.physics(world)==expected,"Physics preference changed an already running world");
                    ModSettings.PHYSICS_PROPS.set(expected);
                    BlockPos pos=game.field_71439_g.func_233580_cy_().func_177982_a(3,12,0);
                    world.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),3);
                    Sculpture.Tile tile=Sculpture.at(world,pos);
                    tile.setCoat(new SculptureSquare(Direction.UP,0,0),net.portalmod.core.init.BlockInit.REPULSION_GEL.get());
                    tile.changed();
                    require(PanelMotion.sweeps(world).containsKey(pos),"Physics preference disabled Sculpture collision");
                    require(tile.gel(new SculptureSquare(Direction.UP,0,0))!=null,"Physics preference disabled surface gels");
                    TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
                    cube.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+3,pos.func_177952_p()+.5);
                    require(PhysicsProps.supports(cube)==expected,"Prop registration ignored server setting");
                    if(expected) ButtonPhysicsGameProbe.check(world,pos.func_177982_a(35,0,0));
                    if(expected&&Boolean.getBoolean("sableprops.strictCore")) CorePropsGameProbe.check(world,pos.func_177982_a(60,15,0));
                    if (!expected) {
                        PropAccess coat = (PropAccess) cube;
                        coat.sableprops$applyGel(GelType.REPULSION, GelType.REPULSION.rgb());
                        require(coat.sableprops$coating().gel == GelType.REPULSION,
                            "Disabling rigid-body physics disabled prop coating application/readback");
                        net.minecraft.nbt.CompoundNBT saved = new net.minecraft.nbt.CompoundNBT();
                        cube.func_213281_b(saved);
                        TestElementEntity restored = EntityInit.STORAGE_CUBE.get().func_200721_a(world);
                        restored.func_70037_a(saved);
                        require(((PropAccess) restored).sableprops$coating().gel == GelType.REPULSION,
                            "Physics-off coating did not survive NBT reload");
                        coat.sableprops$washGelFromTube();
                        require(coat.sableprops$coating().gel == GelType.NONE, "Tube water did not wash physics-off coating");
                        VanillaCoatingGameProbe.check(world,pos.func_177982_a(30,0,0));
                        if(AddonSupport.loaded("moregels")) {
                            GelPhysicsUpdateGameProbe.sizeGel(world,pos.func_177982_a(80,20,0));
                            GelPhysicsUpdateGameProbe.panels(world,pos.func_177982_a(100,20,0));
                        }
                        coat.sableprops$applyGel(GelType.PROPULSION,GelType.PROPULSION.rgb());
                    }
                    world.func_217376_c(cube);
                    entity.complete(cube);
                } catch(Throwable error) {entity.completeExceptionally(error);}
            });
            return false;
        }
        if(!entity.isDone()||++wait<12) return false;
        TestElementEntity cube=entity.get();
        if(!expected) {
            net.minecraft.entity.Entity replica=game.field_71441_e.func_73045_a(cube.func_145782_y());
            if(replica==null && wait<120) return false;
            require(replica instanceof PropAccess && ((PropAccess)replica).sableprops$coating().gel==GelType.PROPULSION,
                "Physics-off coating did not synchronize to the client renderer");
        }
        require(((PropAccess)cube).sableprops$active()==expected,"Rigid-body simulation ignored physics setting");
        require(ModSettings.physics(game.field_71441_e)==expected,"Client policy changed unexpectedly");
        if(expected&&Boolean.getBoolean("sableprops.strictCore")) PehkuiModelGameProbe.checkCore(game);
        System.out.println("SETTINGS_GAME_PASS Forge menu, physics="+expected+", server/client policy, reload boundary, surfaces and gels");
        return true;
    }
    private static void require(boolean value,String why) {if(!value)throw new AssertionError(why);}
}
