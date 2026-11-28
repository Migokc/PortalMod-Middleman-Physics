package dev.sableprops.client;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.core.util.ModUtil;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT)
public final class ItemTooltips {
    private ItemTooltips() {}

    @SubscribeEvent
    public static void addHelp(ItemTooltipEvent event) {
        ResourceLocation id = event.getItemStack().func_77973_b().getRegistryName();
        if (id == null || !id.func_110624_b().equals("sableprops")) {
            return;
        }
        String name = id.func_110623_a();
        if (name.equals("gel_helper") || name.equals("sculpture") || name.equals("hydraulic_piston")) {
            ModUtil.addTooltip("sableprops." + name, event.getToolTip());
        }
    }
}
