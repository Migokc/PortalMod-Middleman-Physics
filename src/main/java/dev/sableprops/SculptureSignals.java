package dev.sableprops;

import net.mcreator.portalmodmod.item.PanelLinkageIndicatorItem;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.fml.ModList;

final class SculptureSignals {
    private static final ResourceLocation WIRELESS = new ResourceLocation("portalmod_mod", "panel_linkage_indicator");

    private SculptureSignals() {}

    static net.portalmod.common.sorted.antline.indicator.IndicatorInfo withLinks(
        net.portalmod.common.sorted.antline.indicator.IndicatorInfo normal, net.minecraft.world.World world,
        net.minecraft.util.math.BlockPos pos) {
        return AddonSupport.portalModMod() ? Wireless.withLinks(normal, world, pos) : normal;
    }

    static boolean mark(ServerPlayerEntity player, Hand hand, ItemStack stack, Sculpture.Tile sculpture) {
        if (!ModList.get().isLoaded("portalmod_mod") || !WIRELESS.equals(stack.func_77973_b().getRegistryName())) {
            return false;
        }
        if (!player.func_225608_bj_()) {
            Wireless.mark(player, hand, stack, sculpture);
        }
        return true;
    }

    private static final class Wireless {
        static net.portalmod.common.sorted.antline.indicator.IndicatorInfo withLinks(
            net.portalmod.common.sorted.antline.indicator.IndicatorInfo normal, net.minecraft.world.World world,
            net.minecraft.util.math.BlockPos pos) {
            return net.mcreator.portalmodmod.block.IndicatorLinks.withLinks(normal, world, pos);
        }
        static void mark(ServerPlayerEntity player, Hand hand, ItemStack stack, Sculpture.Tile sculpture) {
            boolean marked = PanelLinkageIndicatorItem.toggleMark(stack, sculpture.func_174877_v());
            player.func_226292_a_(hand, true);
            player.func_146105_b(new TranslationTextComponent(marked ? "actionbar.portalmod_mod.panel_linkage.marked"
                : "actionbar.portalmod_mod.panel_linkage.unmarked", PanelLinkageIndicatorItem.countMarked(stack)), true);
        }
    }
}
