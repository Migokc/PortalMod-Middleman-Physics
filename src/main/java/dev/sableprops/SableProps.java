package dev.sableprops;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("sableprops")
public final class SableProps {
    public SableProps() {
        ModSettings.register();
        MinecraftForge.EVENT_BUS.register(PropSimulation.class);
        MinecraftForge.EVENT_BUS.register(MovingGelSignals.class);
        MinecraftForge.EVENT_BUS.register(AperturePlatforms.class);
        MinecraftForge.EVENT_BUS.register(DecorationLights.class);
        PanelGelNetwork.register();
        WorldObject.register(FMLJavaModLoadingContext.get().getModEventBus(), MinecraftForge.EVENT_BUS);
        DecorationNetwork.register();
        GelHelper.register(FMLJavaModLoadingContext.get().getModEventBus(), MinecraftForge.EVENT_BUS);
        SculptureCube.register(FMLJavaModLoadingContext.get().getModEventBus());
        Sculpture.register(FMLJavaModLoadingContext.get().getModEventBus(), MinecraftForge.EVENT_BUS);
        HydraulicPiston.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
