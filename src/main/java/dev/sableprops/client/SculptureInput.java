package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PanelGel;
import dev.sableprops.HydraulicPiston;
import dev.sableprops.DecorationNetwork;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureNetwork;
import dev.sableprops.SculptureSpawning;
import dev.sableprops.SculptureTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.DrawHighlightEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT)
public final class SculptureInput {
    private static boolean sentAttack;
    private static int attackCooldown;

    private SculptureInput() {}
    public static void realBlockBroken() { sentAttack=true; attackCooldown=5; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            if(attackCooldown>0) attackCooldown--;
            if(!Minecraft.func_71410_x().field_71474_y.field_74312_F.func_151470_d()) sentAttack = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void click(InputEvent.ClickInputEvent event) {
        Minecraft game = Minecraft.func_71410_x();
        ClientPlayerEntity player = game.field_71439_g;
        boolean decoration=game.field_71476_x instanceof HydraulicPiston.Hit || game.field_71476_x instanceof Sculpture.Hit;
        if(event.isAttack() && !decoration) {
            sentAttack=true; attackCooldown=5;
        }
        if (player != null && !player.func_175149_v() && game.field_71476_x instanceof HydraulicPiston.Hit) {
            HydraulicPiston.Hit piston = (HydraulicPiston.Hit) game.field_71476_x;
            if (event.isPickBlock()) {
                pick(game, HydraulicPiston.copy(piston.tile,net.minecraft.client.gui.screen.Screen.func_231172_r_()));
                event.setCanceled(true);
            } else if (event.isUseItem() && Sculpture.wrench(player.func_184586_b(event.getHand()))) {
                DecorationNetwork.edit(false, piston.func_216350_a(), DecorationNetwork.OPEN, 0);
                event.setCanceled(true);
            } else if (event.isAttack()) {
                if (!sentAttack && attackCooldown==0) DecorationNetwork.edit(false, piston.func_216350_a(), DecorationNetwork.BREAK, 0);
                else event.setSwingHand(false);
                sentAttack = true; event.setCanceled(true);
            }
            return;
        }
        if (player == null || player.func_175149_v() || !(game.field_71476_x instanceof Sculpture.Hit)) {
            return;
        }
        Sculpture.Hit hit = (Sculpture.Hit) game.field_71476_x;
        if (event.isPickBlock()) {
            pick(game, Sculpture.copy(hit, player, net.minecraft.client.gui.screen.Screen.func_231172_r_()));
            event.setCanceled(true);
        } else if (event.isAttack()) {
            if (!sentAttack && attackCooldown==0) {
                SculptureNetwork.click(hit, Hand.MAIN_HAND, SculptureNetwork.Edit.ATTACK, null);
                sentAttack = true;
            } else {
                event.setSwingHand(false);
            }
            sentAttack=true;
            event.setCanceled(true);
        } else if (event.isUseItem()) {
            Hand hand = event.getHand();
            ItemStack stack = player.func_184586_b(hand);
            boolean wrench = Sculpture.wrench(stack);
            if (!wrench && !(stack.func_77973_b() instanceof BlockItem) && !PanelGel.handles(stack) && !SculptureSpawning.handles(stack)) {
                return;
            }
            // Forge calls this event for each hand, even if an earlier hand canceled it.
            boolean textures = wrench && player.func_225608_bj_();
            SculptureNetwork.click(hit, hand, textures ? SculptureNetwork.Edit.TEXTURE_MENU : SculptureNetwork.Edit.USE, null);
            event.setCanceled(true);
            if (textures) {
                game.func_147108_a(new SculptureTextureScreen(hit, hand));
            }
        }
    }

    private static void pick(Minecraft game, ItemStack stack) {
        if (stack.func_190926_b()) return;
        if (game.field_71439_g.field_71075_bZ.field_75098_d) {
            game.field_71439_g.field_71071_by.func_184434_a(stack);
            game.field_71442_b.func_78761_a(game.field_71439_g.func_184614_ca(), 36 + game.field_71439_g.field_71071_by.field_70461_c);
        } else {
            int slot = game.field_71439_g.field_71071_by.func_184429_b(stack);
            if (slot >= 0 && slot < 9) game.field_71439_g.field_71071_by.field_70461_c = slot;
        }
    }

    @SubscribeEvent
    public static void highlight(DrawHighlightEvent.HighlightBlock event) {
        if (!(event.getTarget() instanceof Sculpture.Hit)) {
            return;
        }
        Sculpture.Hit hit = (Sculpture.Hit) event.getTarget();
        SculptureTransform pose = hit.tile.transform();
        Vector3d camera = event.getInfo().func_216785_c();
        Vector3d origin = Vector3d.func_237491_b_(hit.tile.func_174877_v()).func_178787_e(pose.origin()).func_178788_d(camera);
        MatrixStack stack = event.getMatrix();
        stack.func_227860_a_();
        stack.func_227861_a_(origin.field_72450_a, origin.field_72448_b, origin.field_72449_c);
        stack.func_227863_a_(pose.rotation());
        WorldRenderer.func_228430_a_(stack, event.getBuffers().getBuffer(RenderType.func_228659_m_()),
            pose.box().func_186662_g(.002), 0, 0, 0, .8f);
        if (hit.tile.gel(hit.square) != null) {
            WorldRenderer.func_228430_a_(stack, event.getBuffers().getBuffer(RenderType.func_228659_m_()),
                hit.square.bounds(pose.box(), 1.0 / 16).func_186662_g(.002), 0, 0, 0, .8f);
        } else {
            WorldRenderer.func_228430_a_(stack, event.getBuffers().getBuffer(RenderType.func_228659_m_()),
                hit.square.bounds(pose.box(), 0).func_186662_g(.002), 0, 0, 0, .8f);
        }
        stack.func_227865_b_();
        event.setCanceled(true);
    }
}
