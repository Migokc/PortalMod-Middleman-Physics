package dev.sableprops;

import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.util.datafix.codec.DatapackCodec;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Can run without Sable Props to distinguish an upstream issue from our hooks. */
@Mod("sculpturegametest")
public final class OrbitOnlyGameMod {
    private boolean started, finished;
    private int ready;
    public OrbitOnlyGameMod() { MinecraftForge.EVENT_BUS.register(this); }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || finished) return;
        Minecraft mc=Minecraft.func_71410_x();
        if(!started) {
            if(mc.field_213279_p!=null || mc.field_71462_r==null) return;
            started=true;
            DynamicRegistries.Impl registry=DynamicRegistries.func_239770_b_();
            Properties properties=new Properties(); properties.setProperty("level-type","flat");
            String name="OrbitScope-"+System.currentTimeMillis();
            mc.func_238192_a_(name,new WorldSettings(name,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),DatapackCodec.field_234880_a_),
                registry,DimensionGeneratorSettings.func_242753_a(registry,properties));
            return;
        }
        if(mc.field_71439_g==null || mc.field_71441_e==null || ++ready<30) return;
        finished=true;
        try { OrbitPoseGameProbe.check(mc); System.out.println("SCULPTURE_GAME_PASS"); System.exit(0); }
        catch(Throwable error) { error.printStackTrace(); System.out.println("SCULPTURE_GAME_FAIL"); System.exit(1); }
    }
}
