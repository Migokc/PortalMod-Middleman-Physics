package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.AddonSupport;
import dev.sableprops.DecorationNetwork;
import dev.sableprops.PistonPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;

public final class DecorationScreen extends Screen {
    private final BlockPos pos;
    private int width, ends, top;
    private boolean collisions, real, lights;
    private Button solid, space, layout, light;
    private Width slider;
    private Stretch stretchSlider;
    private int stretch;
    private DecorationScreen(BlockPos pos, CompoundNBT data) {
        super(new TranslationTextComponent("gui.sableprops.piston.options"));
        this.pos = pos;
        update(data);
    }
    public static void receive(BlockPos pos, CompoundNBT data, boolean open) {
        Minecraft game = Minecraft.func_71410_x();
        if (open) game.func_147108_a(new DecorationScreen(pos, data));
        else if (game.field_71462_r instanceof DecorationScreen && ((DecorationScreen) game.field_71462_r).pos.equals(pos))
            ((DecorationScreen) game.field_71462_r).update(data);
    }
    private void update(CompoundNBT data) {
        width = data.func_74762_e("FootWidth"); ends = data.func_74762_e("Ends");
        collisions = data.func_74767_n("Collisions"); real = data.func_74767_n("RealSpace");
        lights = data.func_74767_n("Lights");
        stretch=(int)Math.round(4*PistonPose.clampStretch(data.func_74764_b("R1Stretch")?data.func_74769_h("R1Stretch"):PistonPose.DEFAULT_STRETCH));
        if (slider != null) { slider.set(width); labels(); }
        if(stretchSlider!=null) stretchSlider.set(stretch);
    }
    @Override protected void func_231160_c_() {
        top = Math.max(10, field_230709_l_ / 2 - 94);
        slider = func_230480_a_(new Width(12, top + 18));
        stretchSlider=func_230480_a_(new Stretch(12,top+42));
        solid = func_230480_a_(new Button(12, top + 66, 164, 20, func_231171_q_(), b -> send(DecorationNetwork.COLLISIONS, collisions ? 0 : 1)));
        space = func_230480_a_(new Button(12, top + 90, 164, 20, func_231171_q_(), b -> send(DecorationNetwork.SPACE, real ? 0 : 1)));
        layout = func_230480_a_(new Button(12, top + 114, 164, 20, func_231171_q_(), b -> send(DecorationNetwork.ENDS, (ends + 1) % 4)));
        light = func_230480_a_(new Button(12, top + 138, 164, 20, func_231171_q_(), b -> send(DecorationNetwork.LIGHTS, lights ? 0 : 1)));
        func_230480_a_(new Button(12, top + 162, 164, 20, new TranslationTextComponent("gui.done"), b -> func_231175_as__()));
        labels();
    }
    private void send(int action, int value) { DecorationNetwork.edit(false, pos, action, value); }
    private void labels() {
        solid.func_238482_a_(label("collisions", collisions));
        space.func_238482_a_(label("real_space", real));
        layout.func_238482_a_(new TranslationTextComponent("gui.sableprops.piston.ends_" + ends));
        if (light != null) {
            light.func_238482_a_(label("lights", lights));
            light.field_230693_o_ = AddonSupport.portalModMod();
        }
    }
    static TranslationTextComponent label(String key, boolean value) {
        return new TranslationTextComponent("gui.sableprops.decoration." + key, new TranslationTextComponent(value ? "options.on" : "options.off"));
    }
    @Override public void func_230430_a_(MatrixStack stack, int x, int y, float partial) {
        func_238467_a_(stack, 7, top - 5, 181, top + 187, 0xee161b23);
        func_238476_c_(stack, field_230712_o_, func_231171_q_().getString(), 12, top, 0xfff0f4f8);
        super.func_230430_a_(stack, x, y, partial);
    }
    @Override public boolean func_231177_au__() { return false; }
    private final class Width extends AbstractSlider {
        private int sent;
        Width(int x, int y) { super(x, y, 164, 20, new TranslationTextComponent(""), (width - 1) / 19.0); sent = width; func_230979_b_(); }
        void set(int value) { sent = value; field_230683_b_ = (value - 1) / 19.0; func_230979_b_(); }
        @Override protected void func_230979_b_() { func_238482_a_(new TranslationTextComponent("gui.sableprops.piston.width", value())); }
        private int value() { return 1 + (int) Math.round(field_230683_b_ * (PistonPose.MAX_WIDTH - 1)); }
        @Override protected void func_230972_a_() { int value = value(); if (value != sent) { sent = value; send(DecorationNetwork.WIDTH, value); } }
    }
    private final class Stretch extends AbstractSlider {
        private int sent;
        Stretch(int x,int y) { super(x,y,164,20,new TranslationTextComponent(""),stretch/(4*PistonPose.MAX_STRETCH)); sent=stretch; func_230979_b_(); }
        void set(int value) { sent=value; field_230683_b_=value/(4*PistonPose.MAX_STRETCH); func_230979_b_(); }
        private int value() { return (int)Math.round(field_230683_b_*4*PistonPose.MAX_STRETCH); }
        @Override protected void func_230979_b_() { func_238482_a_(new TranslationTextComponent("gui.sableprops.piston.stretch",String.format(java.util.Locale.ROOT,"%.2f",value()/4.0))); }
        @Override protected void func_230972_a_() { int value=value(); if(value!=sent) { sent=value; send(DecorationNetwork.R1_STRETCH,value); } }
    }
}
