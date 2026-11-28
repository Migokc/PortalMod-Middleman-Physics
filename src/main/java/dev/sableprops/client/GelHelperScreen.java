package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.GelHelper;
import dev.sableprops.GelHelperNetwork;
import dev.sableprops.GelSettings;
import dev.sableprops.GelVolume;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

public final class GelHelperScreen extends Screen {
    private static final int WIDTH = 250;
    private static final String DECIMAL = "[0-9]*(\\.[0-9]*)?";
    private final ResourceLocation dimension;
    private final BlockPos pos;
    private final String[] sizes;
    private final String[] offsets;
    private boolean gradual;
    private GelVolume.Source source;
    private int jump;
    private int energy;
    private String speed;
    private String acceleration;
    private int left;
    private int top;
    private final TextFieldWidget[] boundsFields = new TextFieldWidget[6];
    private TextFieldWidget speedField;
    private TextFieldWidget accelerationField;
    private Button saveButton;

    private GelHelperScreen(ResourceLocation dimension, BlockPos pos, GelSettings initial) {
        super(new TranslationTextComponent("block.sableprops.gel_helper"));
        this.dimension = dimension;
        this.pos = pos;
        GelVolume volume = initial.volume;
        sizes = new String[] {Integer.toString(volume.width), Integer.toString(volume.height), Integer.toString(volume.depth)};
        offsets = new String[] {formatOffset(volume.offsetX), formatOffset(volume.offsetY), formatOffset(volume.offsetZ)};
        gradual = volume.gradual;
        source = volume.source;
        jump = initial.firstJump;
        energy = initial.energy;
        speed = initial.propulsionSpeed == 0 ? "" : Double.toString(initial.propulsionSpeed);
        acceleration = initial.propulsionAcceleration < 0 ? "" : Double.toString(initial.propulsionAcceleration);
    }

    public static void snapshot(ResourceLocation dimension, Map<BlockPos, GelSettings> settings) {
        World world = Minecraft.func_71410_x().field_71441_e;
        if (world != null && dimension.equals(GelHelperNetwork.worldId(world))) {
            GelHelper.replace(world, settings);
        }
    }

    public static void update(ResourceLocation dimension, BlockPos pos, GelSettings settings, boolean open) {
        Minecraft game = Minecraft.func_71410_x();
        World world = game.field_71441_e;
        if (world != null && dimension.equals(GelHelperNetwork.worldId(world))) {
            GelHelper.update(world, pos, settings);
            if (open && settings != null) {
                game.func_147108_a(new GelHelperScreen(dimension, pos, settings));
            }
        }
    }

    @Override
    protected void func_231160_c_() {
        left = (field_230708_k_ - WIDTH) / 2;
        top = (field_230709_l_ - 216) / 2;
        for (int axis = 0; axis < 3; axis++) {
            final int index = axis;
            boundsFields[axis] = numberField(left + axis * 85, top + 26, sizes[axis], "[0-9]*",
                label("size_" + axis), value -> sizes[index] = value);
            boundsFields[axis + 3] = numberField(left + axis * 85, top + 56, offsets[axis], "-?[0-9]*(\\.[0-9]*)?",
                label("offset_" + axis), value -> offsets[index] = value);
        }
        Button sourceButton = new Button(left + 128, top + 79, 122, 20, sourceLabel(), button -> {
            source = source.next();
            button.func_238482_a_(sourceLabel());
        });
        sourceButton.field_230693_o_ = gradual;
        func_230480_a_(new Button(left, top + 79, 122, 20, falloffLabel(), button -> {
            gradual = !gradual;
            button.func_238482_a_(falloffLabel());
            sourceButton.field_230693_o_ = gradual;
        }));
        func_230480_a_(sourceButton);
        func_230480_a_(new SettingSlider(left, top + 113, GelSettings.MIN_JUMP, GelSettings.MAX_JUMP, jump, "jump", value -> jump = value));
        func_230480_a_(new SettingSlider(left, top + 136, GelSettings.MIN_ENERGY, GelSettings.MAX_ENERGY, energy, "energy", value -> energy = value));
        speedField = numberField(left, top + 172, speed, DECIMAL, label("speed"), value -> speed = value);
        accelerationField = numberField(left + 128, top + 172, acceleration, DECIMAL, label("acceleration"),
            value -> acceleration = value);
        accelerationField.func_195612_c("20");
        saveButton = func_230480_a_(new Button(left, top + 196, 122, 20, label("save"), button -> {
            GelVolume volume = new GelVolume(Integer.parseInt(sizes[0]), Integer.parseInt(sizes[1]), Integer.parseInt(sizes[2]),
                Float.parseFloat(offsets[0]), Float.parseFloat(offsets[1]), Float.parseFloat(offsets[2]), gradual, source);
            GelHelperNetwork.save(dimension, pos, new GelSettings(volume, jump, energy, parseNumber(speed, 0),
                parseNumber(acceleration, -1)));
            func_231175_as__();
        }));
        func_230480_a_(new Button(left + 128, top + 196, 122, 20, new TranslationTextComponent("gui.cancel"), button -> func_231175_as__()));
        validate();
    }

    private TextFieldWidget numberField(int x, int y, String text, String pattern, ITextComponent name,
        java.util.function.Consumer<String> changed) {
        TextFieldWidget field = new TextFieldWidget(field_230712_o_, x + 1, y, 78, 17, name);
        field.func_146203_f(8);
        field.func_200675_a(value -> value.matches(pattern));
        field.func_146180_a(text);
        field.func_212954_a(value -> {
            changed.accept(value);
            validate();
        });
        return func_230481_d_(field);
    }

    private ITextComponent falloffLabel() {
        return label(gradual ? "gradual_on" : "gradual_off");
    }

    private ITextComponent sourceLabel() {
        return label("source", label(source.name().toLowerCase(java.util.Locale.ROOT)));
    }

    private static String formatOffset(float value) {
        return value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    }

    private void validate() {
        saveButton.field_230693_o_ = validBounds() && validSpeed() && validAcceleration();
    }

    private boolean validBounds() {
        try {
            for (int axis = 0; axis < 3; axis++) {
                int size = Integer.parseInt(sizes[axis]);
                float offset = Float.parseFloat(offsets[axis]);
                if (size < 1 || size > GelVolume.MAX_SIZE || !Float.isFinite(offset) || Math.abs(offset) > GelVolume.MAX_OFFSET) {
                    return false;
                }
            }
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean validSpeed() {
        double value = parseNumber(speed, 0);
        return value == 0 || value >= GelSettings.MIN_SPEED && value <= GelSettings.MAX_SPEED;
    }

    private boolean validAcceleration() {
        double value = parseNumber(acceleration, GelSettings.DEFAULT_ACCELERATION);
        return value >= 0 && value <= GelSettings.MAX_ACCELERATION;
    }

    private static double parseNumber(String text, double blank) {
        if (text.isEmpty()) {
            return blank;
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException ignored) {
            return Double.NaN;
        }
    }

    @Override
    public void func_231023_e_() {
        for (TextFieldWidget field : boundsFields) {
            field.func_146178_a();
        }
        speedField.func_146178_a();
        accelerationField.func_146178_a();
    }

    @Override
    public boolean func_231177_au__() {
        return false;
    }

    @Override
    public void func_230430_a_(MatrixStack pose, int mouseX, int mouseY, float partial) {
        func_230446_a_(pose);
        func_238472_a_(pose, field_230712_o_, field_230704_d_, field_230708_k_ / 2, top, 0xffffff);
        int boundsColor = validBounds() ? 0xbdbdbd : 0xff7777;
        for (int axis = 0; axis < 3; axis++) {
            int x = left + axis * 85;
            func_238475_b_(pose, field_230712_o_, label("size_" + axis), x, top + 16, boundsColor);
            func_238475_b_(pose, field_230712_o_, label("offset_" + axis), x, top + 46, boundsColor);
        }
        for (TextFieldWidget field : boundsFields) {
            field.func_230430_a_(pose, mouseX, mouseY, partial);
        }
        func_238475_b_(pose, field_230712_o_, label("repulsion"), left, top + 103, 0x93caff);
        func_238475_b_(pose, field_230712_o_, label("speed"), left, top + 161, validSpeed() ? 0xffb46d : 0xff7777);
        func_238475_b_(pose, field_230712_o_, label("acceleration"), left + 128, top + 161,
            validAcceleration() ? 0xffb46d : 0xff7777);
        speedField.func_230430_a_(pose, mouseX, mouseY, partial);
        accelerationField.func_230430_a_(pose, mouseX, mouseY, partial);
        super.func_230430_a_(pose, mouseX, mouseY, partial);
    }

    private static ITextComponent label(String key, Object... args) {
        return new TranslationTextComponent("gui.sableprops.gel_helper." + key, args);
    }

    private static final class SettingSlider extends AbstractSlider {
        private final int min;
        private final int max;
        private final String key;
        private final java.util.function.IntConsumer changed;

        SettingSlider(int x, int y, int min, int max, int current, String key, java.util.function.IntConsumer changed) {
            super(x, y, WIDTH, 20, label(key, current), (current - min) / (double) (max - min));
            this.min = min;
            this.max = max;
            this.key = key;
            this.changed = changed;
        }

        private int value() {
            return min + (int) Math.round(field_230683_b_ * (max - min));
        }

        @Override
        protected void func_230979_b_() {
            int value = value();
            func_238482_a_(label(key, key.equals("energy") && value > 0 ? "+" + value : Integer.toString(value)));
        }

        @Override
        protected void func_230972_a_() {
            changed.accept(value());
        }
    }
}
