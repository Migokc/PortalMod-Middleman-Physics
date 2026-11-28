package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.ModSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid="sableprops",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ModSettingsScreen extends Screen {
    private final Screen parent;
    private boolean portals=ModSettings.optimizedPortals(),physics=ModSettings.physicsPreference(),profiler=ModSettings.portalProfiler();
    private boolean remote;
    public ModSettingsScreen(Screen parent) { super(new TranslationTextComponent("gui.sableprops.settings.title")); this.parent=parent; }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY,()->(game,parent)->new ModSettingsScreen(parent));
    }
    @Override protected void func_231160_c_() {
        Minecraft game=Minecraft.func_71410_x(); remote=game.field_71441_e!=null && game.func_71401_C()==null;
        if(remote) physics=ModSettings.physics(game.field_71441_e);
        int x=field_230708_k_/2-150,y=field_230709_l_/2-58;
        func_230480_a_(new Button(x,y,300,20,label("optimized_portals",portals),button->{portals=!portals;button.func_238482_a_(label("optimized_portals",portals));}));
        Button body=func_230480_a_(new Button(x,y+26,300,20,label("physics_props",physics),button->{physics=!physics;button.func_238482_a_(label("physics_props",physics));}));
        body.field_230693_o_=!remote;
        func_230480_a_(new Button(x,y+52,300,20,label("portal_profiler",profiler),button->{profiler=!profiler;button.func_238482_a_(label("portal_profiler",profiler));}));
        func_230480_a_(new Button(x,y+110,146,20,new TranslationTextComponent("gui.done"),button->{
            ModSettings.OPTIMIZED_PORTALS.set(portals);ModSettings.PORTAL_PROFILER.set(profiler); ModSettings.CLIENT.save();
            if(!remote) { ModSettings.PHYSICS_PROPS.set(physics);ModSettings.COMMON.save(); }
            func_231175_as__();
        }));
        func_230480_a_(new Button(x+154,y+110,146,20,new TranslationTextComponent("gui.cancel"),button->func_231175_as__()));
    }
    private static TranslationTextComponent label(String key,boolean value) { return new TranslationTextComponent("gui.sableprops.settings."+key,new TranslationTextComponent(value?"options.on":"options.off")); }
    @Override public void func_231175_as__() { Minecraft.func_71410_x().func_147108_a(parent); }
    @Override public void func_230430_a_(MatrixStack matrix,int x,int y,float partial) {
        func_230446_a_(matrix); func_238472_a_(matrix,field_230712_o_,func_231171_q_(),field_230708_k_/2,25,0xffffff);
        func_238472_a_(matrix,field_230712_o_,new TranslationTextComponent("gui.sableprops.settings."+(remote?"server_controls":"world_reload")),field_230708_k_/2,field_230709_l_/2+25,0xbac5d3);
        super.func_230430_a_(matrix,x,y,partial);
    }
}
