package dev.sableprops.client;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;

/** Geometry replacement inside the native marked-target renderer; visibility is still decided there. */
public final class SculptureLinkOutline {
    private SculptureLinkOutline() {}
    public static boolean draw(IVertexBuilder out, Matrix4f matrix, BlockPos pos, Vector3d camera) {
        Minecraft game = Minecraft.func_71410_x();
        Sculpture.Tile tile = game.field_71441_e == null ? null : Sculpture.at(game.field_71441_e, pos);
        if (tile == null) return false;
        SculptureTransform pose = tile.transform(game.func_184121_ak());
        AxisAlignedBB box = pose.box().func_186662_g(.002);
        Vector3d home = Vector3d.func_237491_b_(pos);
        Vector3d[] points = new Vector3d[8];
        for (int i = 0; i < 8; i++) points[i] = pose.worldPoint(home, new Vector3d(
            (i & 1) == 0 ? box.field_72340_a : box.field_72336_d,
            (i & 2) == 0 ? box.field_72338_b : box.field_72337_e,
            (i & 4) == 0 ? box.field_72339_c : box.field_72334_f)).func_178788_d(camera);
        for (int i = 0; i < 8; i++) for (int bit = 1; bit <= 4; bit *= 2) {
            int other = i ^ bit;
            if (i < other) { vertex(out, matrix, points[i]); vertex(out, matrix, points[other]); }
        }
        return true;
    }
    private static void vertex(IVertexBuilder out, Matrix4f matrix, Vector3d point) {
        out.func_227888_a_(matrix, (float) point.field_72450_a, (float) point.field_72448_b, (float) point.field_72449_c)
            .func_227885_a_(.30980393f, .7647059f, .9882353f, .9f).func_181675_d();
    }
}
