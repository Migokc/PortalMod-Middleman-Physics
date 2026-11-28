package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.AddonSupport;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureNetwork;
import dev.sableprops.DecorationNetwork;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.text.TranslationTextComponent;

final class SculptureTextureScreen extends Screen {
    private static final int LEFT = 12;
    private static final int WIDTH = 144;
    private Sculpture.Hit hit;
    private final Hand hand;
    private Button face, rotate, connect, ghost, space, shading, lights;
    private int top;

    SculptureTextureScreen(Sculpture.Hit hit, Hand hand) {
        super(new TranslationTextComponent("gui.sableprops.sculpture.texture_menu"));
        this.hit = hit;
        this.hand = hand;
    }

    @Override
    protected void func_231160_c_() {
        top = Math.max(10, field_230709_l_ / 2 - 111);
        face = func_230480_a_(new Button(LEFT, top + 17, WIDTH, 20, func_231171_q_(), button -> {
            Direction next = SculptureRenderer.nextTexture(hit);
            if (next != current().source(hit.square)) {
                SculptureNetwork.click(hit, hand, SculptureNetwork.Edit.CHANGE_FACE, next);
            }
        }));
        rotate = func_230480_a_(new Button(LEFT, top + 40, WIDTH, 20, func_231171_q_(), button ->
            SculptureNetwork.click(hit, hand, SculptureNetwork.Edit.ROTATE, null)));
        connect = func_230480_a_(new Button(LEFT, top + 63, WIDTH, 20, func_231171_q_(), button ->
            SculptureNetwork.click(hit, hand, SculptureNetwork.Edit.CONNECT, null)));
        ghost = func_230480_a_(new Button(LEFT, top + 104, WIDTH, 20, func_231171_q_(), button ->
            DecorationNetwork.edit(true, hit.func_216350_a(), DecorationNetwork.GHOST, current().ghost() ? 0 : 1)));
        space = func_230480_a_(new Button(LEFT, top + 127, WIDTH, 20, func_231171_q_(), button ->
            DecorationNetwork.edit(true, hit.func_216350_a(), DecorationNetwork.SPACE, current().realSpace() ? 0 : 1)));
        shading = func_230480_a_(new Button(LEFT, top + 150, WIDTH, 20, func_231171_q_(), button ->
            DecorationNetwork.edit(true, hit.func_216350_a(), DecorationNetwork.OLD_SHADING, current().oldShading() ? 0 : 1)));
        lights = func_230480_a_(new Button(LEFT, top + 173, WIDTH, 20, func_231171_q_(), button ->
            DecorationNetwork.edit(true, hit.func_216350_a(), DecorationNetwork.LIGHTS, current().lights() ? 0 : 1)));
        func_230480_a_(new Button(LEFT, top + 196, WIDTH, 20, new TranslationTextComponent("gui.done"),
            button -> func_231175_as__()));
        refresh();
    }

    @Override
    public void func_231023_e_() {
        refresh();
    }

    private Sculpture.Tile current() {
        Sculpture.Tile tile = Sculpture.at(hit.tile.func_145831_w(), hit.func_216350_a());
        return tile == null ? hit.tile : tile;
    }

    private void refresh() {
        hit = hit.current();
        ghost.func_238482_a_(DecorationScreen.label("ghost", current().ghost()));
        space.func_238482_a_(DecorationScreen.label("real_space", current().realSpace()));
        shading.func_238482_a_(DecorationScreen.label("old_shading", current().oldShading()));
        lights.func_238482_a_(DecorationScreen.label("lights", current().lights()));
        lights.field_230693_o_ = AddonSupport.portalModMod();
        Direction source = current().source(hit.square);
        boolean assigned = current().material(hit.square) != null;
        face.field_230693_o_ = assigned && SculptureRenderer.nextTexture(hit) != source;
        rotate.field_230693_o_ = assigned;
        connect.field_230693_o_ = current().supportsPattern(hit.square);
        face.func_238482_a_(new TranslationTextComponent("message.sableprops.sculpture.texture_face",
            new TranslationTextComponent("message.sableprops.sculpture.face_" + source.func_176610_l())));
        rotate.func_238482_a_(new TranslationTextComponent("gui.sableprops.sculpture.rotate_texture",
            current().textureTurns(hit.square) * 90));
        connect.func_238482_a_(new TranslationTextComponent("gui.sableprops.sculpture.cycle_layout",
            new TranslationTextComponent("gui.sableprops.sculpture.layout_" + current().patternId(hit.square))));
    }

    @Override
    public void func_230430_a_(MatrixStack stack, int mouseX, int mouseY, float partial) {
        func_238467_a_(stack, LEFT - 5, top - 5, LEFT + WIDTH + 5, top + 221, 0xee161b23);
        func_238476_c_(stack, field_230712_o_, func_231171_q_().getString(), LEFT, top, 0xfff0f4f8);
        func_238476_c_(stack, field_230712_o_, new TranslationTextComponent(
            "gui.sableprops.sculpture.section_settings").getString(), LEFT, top + 90, 0xfff0f4f8);
        super.func_230430_a_(stack, mouseX, mouseY, partial);
    }

    @Override
    public boolean func_231177_au__() {
        return false;
    }
}
