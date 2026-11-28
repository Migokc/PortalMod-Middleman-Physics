package dev.sableprops;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import net.minecraft.util.ResourceLocation;

/** Physics is latched per server session; clients follow the server, never their local preference. */
public final class ModSettings {
    public static final ForgeConfigSpec CLIENT, COMMON;
    public static final ForgeConfigSpec.BooleanValue OPTIMIZED_PORTALS, PHYSICS_PROPS, PORTAL_PROFILER;
    private static final Map<MinecraftServer,Boolean> SESSIONS=new WeakHashMap<>();
    private static volatile boolean clientPhysics;
    private static SimpleChannel CHANNEL;
    static {
        ForgeConfigSpec.Builder client=new ForgeConfigSpec.Builder();
        OPTIMIZED_PORTALS=client.comment("Reuse portal-view preparation and accelerate visibility checks without reducing visual quality.").define("optimizedPortals",true);
        PORTAL_PROFILER=client.comment("Show per-view CPU/GPU timings on F3 and periodically in the log. Diagnostics only; normally leave off.").define("portalProfiler",false);
        CLIENT=client.build();
        ForgeConfigSpec.Builder common=new ForgeConfigSpec.Builder();
        PHYSICS_PROPS=common.comment("Enable rigid-body props and their physics/coating compatibility. Applies on the next world/server start; surface collisions and gels stay enabled.").worldRestart().define("physicsProps",true);
        COMMON=common.build();
    }
    private ModSettings() {}
    static void register() {
        CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("sableprops","settings"),()->"1","1"::equals,"1"::equals);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT,CLIENT);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON,COMMON);
        CHANNEL.registerMessage(0,Policy.class,(p,b)->b.writeBoolean(p.enabled),b->new Policy(b.readBoolean()),(p,s)-> {
            net.minecraftforge.fml.network.NetworkEvent.Context context=s.get();
            context.enqueueWork(()->clientPhysics=p.enabled); context.setPacketHandled(true);
        },java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        MinecraftForge.EVENT_BUS.addListener(ModSettings::load);
        MinecraftForge.EVENT_BUS.addListener(ModSettings::login);
        MinecraftForge.EVENT_BUS.addListener(ModSettings::stop);
    }
    public static boolean optimizedPortals() { return !CLIENT.isLoaded() || OPTIMIZED_PORTALS.get(); }
    public static boolean portalProfiler() {return Boolean.getBoolean("sableprops.portalProfile") || CLIENT.isLoaded()&&PORTAL_PROFILER.get();}
    public static boolean physicsPreference() { return !COMMON.isLoaded() || PHYSICS_PROPS.get(); }
    public static boolean physics(World world) {
        if(world==null) return physicsPreference();
        if(world.field_72995_K) return clientPhysics;
        if(world instanceof ServerWorld) return SESSIONS.computeIfAbsent(((ServerWorld)world).func_73046_m(),s->physicsPreference());
        return physicsPreference();
    }
    public static void disconnected() { clientPhysics=false; }
    private static void load(WorldEvent.Load event) { if(event.getWorld() instanceof ServerWorld) physics((ServerWorld)event.getWorld()); }
    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getPlayer() instanceof net.minecraft.entity.player.ServerPlayerEntity)
            CHANNEL.send(PacketDistributor.PLAYER.with(()->(net.minecraft.entity.player.ServerPlayerEntity)event.getPlayer()),new Policy(physics(event.getPlayer().field_70170_p)));
    }
    private static void stop(FMLServerStoppedEvent event) { SESSIONS.remove(event.getServer()); }
    private static final class Policy { final boolean enabled; Policy(boolean enabled) { this.enabled=enabled; } }
}
