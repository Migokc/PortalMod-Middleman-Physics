package dev.sableprops.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.AbstractOption;
import net.minecraft.client.GameSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GraphicsFanciness;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

public final class GraphicsPolicy {
    private static final Map<GameSettings, Selection> SELECTIONS = new WeakHashMap<>();
    private GraphicsPolicy() {}

    private static Selection selection(GameSettings settings) {
        Selection selected = SELECTIONS.computeIfAbsent(settings, key -> new Selection());
        if (settings.field_238330_f_ == GraphicsFanciness.FABULOUS) {
            settings.field_238330_f_ = selected.effective;
        } else if (settings.field_238330_f_ != selected.effective) {
            selected.effective = settings.field_238330_f_;
            selected.display = selected.effective;
        }
        return selected;
    }

    public static void sanitize(GameSettings settings) { selection(settings); }

    public static void cycle(GameSettings settings, int amount) {
        Selection selected = selection(settings);
        GraphicsFanciness[] values = GraphicsFanciness.values();
        selected.display = values[Math.floorMod(selected.display.ordinal() + amount, values.length)];
        if (selected.display != GraphicsFanciness.FABULOUS && selected.display != selected.effective) {
            settings.field_238330_f_ = selected.display;
            selected.effective = selected.display;
            Minecraft.func_71410_x().field_71438_f.func_72712_a();
        }
        settings.func_74303_b();
    }

    public static ITextComponent message(GameSettings settings) {
        Selection selected = selection(settings);
        IFormattableTextComponent value = new TranslationTextComponent(selected.display.func_238164_b_());
        if (selected.display == GraphicsFanciness.FABULOUS) value.func_240699_a_(TextFormatting.STRIKETHROUGH);
        AbstractOption.field_216712_s.func_241567_a_(Minecraft.func_71410_x().field_71466_p.func_238425_b_(
            new TranslationTextComponent("tooltip.sableprops.fabulous_disabled"), 220));
        return new TranslationTextComponent("options.generic_value", new TranslationTextComponent("options.graphics"), value);
    }

    private static final class Selection {
        GraphicsFanciness effective = GraphicsFanciness.FANCY;
        GraphicsFanciness display = GraphicsFanciness.FANCY;
    }
}
