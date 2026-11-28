package dev.sableprops.client;

import dev.sableprops.PanelGel;
import dev.sableprops.PanelGelNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT)
public final class PanelGelInput {
    private PanelGelInput() {}

    @SubscribeEvent
    public static void useItem(InputEvent.ClickInputEvent event) {
        Minecraft minecraft = Minecraft.func_71410_x();
        ClientPlayerEntity player = minecraft.field_71439_g;
        if ((!event.isUseItem() && !event.isAttack()) || player == null || player.func_175149_v()
            || !ModList.get().isLoaded("portalmod_mod")) {
            return;
        }
        Hand hand = event.getHand();
        PanelGel.Hit hit = event.isAttack() || PanelGel.handles(player.func_184586_b(hand)) ? PanelGel.aimed(player) : null;
        RayTraceResult vanilla = minecraft.field_71476_x;
        if (hit != null && (vanilla == null || vanilla.func_216346_c() != RayTraceResult.Type.ENTITY
            || player.func_174824_e(1).func_72438_d(hit.point) < player.func_174824_e(1).func_72438_d(vanilla.func_216347_e()))) {
            if (event.isUseItem()) {
                PanelGelNetwork.use(hand);
                event.setCanceled(true);
            } else if (PanelGel.isCoated(player.field_70170_p, hit)) {
                PanelGelNetwork.breakCoating();
                event.setCanceled(true);
            }
        }
    }
}
