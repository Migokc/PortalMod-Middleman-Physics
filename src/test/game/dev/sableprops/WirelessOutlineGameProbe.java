package dev.sableprops;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.registries.ForgeRegistries;

final class WirelessOutlineGameProbe {
    static void check(Minecraft game) throws Exception {
        if (!AddonSupport.portalModMod()) return;
        BlockPos pos = game.field_71439_g.func_233580_cy_().func_177982_a(4, 10, 0);
        game.field_71441_e.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
        Sculpture.Tile tile = (Sculpture.Tile) game.field_71441_e.func_175625_s(pos);
        tile.setAnimation(SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,48)
            .with(SculptureTransform.POSITION,0,80).with(SculptureTransform.ROTATION,1,45), null);
        capture(game, tile);
        // Model the actual client entity-backed representation alongside an unrelated real tile.
        net.minecraft.nbt.CompoundNBT saved = tile.func_189517_E_();
        game.field_71441_e.func_180501_a(pos, Blocks.field_150486_ae.func_176223_P(), 2);
        WorldObject object = WorldObject.create(game.field_71441_e, tile, saved);
        capture(game, (Sculpture.Tile) object.tile());
        object.func_70106_y();
        System.out.println("WIRELESS_OUTLINE_PASS native renderer uses transformed geometry for block and grid-free targets");
    }
    private static void capture(Minecraft game, Sculpture.Tile tile) throws Exception {
        List<Vector3d> vertices = new ArrayList<>();
        IVertexBuilder out = (IVertexBuilder) Proxy.newProxyInstance(IVertexBuilder.class.getClassLoader(), new Class<?>[]{IVertexBuilder.class},
            (proxy, method, args) -> {
                if (method.getName().equals("func_227888_a_")) vertices.add(new Vector3d((Float)args[1], (Float)args[2], (Float)args[3]));
                return method.getReturnType() == void.class ? null : proxy;
            });
        Class<?> nativeRenderer = Class.forName("net.mcreator.portalmodmod.client.renderer.PanelLinkageMarkRenderer");
        Method draw = nativeRenderer.getDeclaredMethod("drawCube", IVertexBuilder.class, Matrix4f.class, BlockPos.class, Vector3d.class);
        draw.setAccessible(true);
        Vector3d camera = Vector3d.func_237491_b_(tile.func_174877_v());
        draw.invoke(null, out, new MatrixStack().func_227866_c_().func_227870_a_(), tile.func_174877_v(), camera);
        if (vertices.size() != 24) throw new AssertionError("Marked structure has incorrect outline edges: " + vertices.size());
        for (Vector3d point : vertices) {
            Vector3d local = tile.frame(game.func_184121_ak()).localPoint(point.func_178787_e(camera));
            net.minecraft.util.math.AxisAlignedBB box = tile.transform().box().func_186662_g(.002);
            if (!corner(local.field_72450_a, box.field_72340_a, box.field_72336_d)
                || !corner(local.field_72448_b, box.field_72338_b, box.field_72337_e)
                || !corner(local.field_72449_c, box.field_72339_c, box.field_72334_f))
                throw new AssertionError("Wireless outline followed anchor cell instead of transformed model: " + local);
        }
    }
    private static boolean corner(double value, double low, double high) { return Math.min(Math.abs(value-low), Math.abs(value-high)) < 1e-4; }
}
