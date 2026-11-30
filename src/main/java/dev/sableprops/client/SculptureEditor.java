package dev.sableprops.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="sableprops",value=Dist.CLIENT)
public final class SculptureEditor {
    private SculptureEditor() {}
    public static SculptureScreen current() {
        return Minecraft.func_71410_x().field_71462_r instanceof SculptureScreen?(SculptureScreen)Minecraft.func_71410_x().field_71462_r:null;
    }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent event) {
        SculptureScreen screen=current();if(screen!=null&&event.phase==TickEvent.Phase.START) screen.advance();
    }
    @SubscribeEvent public static void world(RenderWorldLastEvent event) {
        SculptureScreen screen=current();
        if(screen!=null) screen.captureView(event.getMatrixStack().func_227866_c_().func_227870_a_(),event.getProjectionMatrix(),Minecraft.func_71410_x().field_71460_t.func_215316_n().func_216785_c());
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) {if(current()!=null) event.setCanceled(true);}
    @SubscribeEvent public static void hud(RenderGameOverlayEvent.Pre event) {
        if(current()!=null&&event.getType()==RenderGameOverlayEvent.ElementType.ALL) event.setCanceled(true);
    }
    public static float alpha(Entity entity) {
        SculptureScreen screen=current();
        if(screen==null||entity!=Minecraft.func_71410_x().field_71439_g) return 1;
        return dev.sableprops.SculptureCamera.bodyAlpha(Minecraft.func_71410_x().field_71460_t.func_215316_n().func_216785_c(),entity.func_174813_aQ());
    }
    @SubscribeEvent public static void player(RenderPlayerEvent.Pre event) {if(alpha(event.getPlayer())<.01f) event.setCanceled(true);}
    @SubscribeEvent public static void name(net.minecraftforge.client.event.RenderNameplateEvent event) {
        if(current()!=null&&event.getEntity()==Minecraft.func_71410_x().field_71439_g) event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }
    public static IRenderTypeBuffer fade(Entity entity,IRenderTypeBuffer original) {
        float alpha=alpha(entity);return alpha>=.999f?original:new EditorFadeBuffer(original,alpha);
    }
}
