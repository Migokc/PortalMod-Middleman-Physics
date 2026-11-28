package dev.sableprops.client;

import dev.sableprops.HydraulicPiston;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureTransform;
import dev.sableprops.PropGeometry;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;

/** A separate frustum for each nested world/portal view; never uses wall occlusion. */
public final class RenderViewCulling {
    private static final Deque<ClippingHelper> VIEWS = new ArrayDeque<>();

    private RenderViewCulling() {}
    public static int depth() { return VIEWS.size(); }

    public static void push(Matrix4f view, Matrix4f projection, Vector3d eye) {
        ClippingHelper clipping = new ClippingHelper(view, projection);
        clipping.func_228952_a_(eye.field_72450_a, eye.field_72448_b, eye.field_72449_c);
        VIEWS.push(clipping);
    }

    public static void pop() {
        if (!VIEWS.isEmpty()) {
            VIEWS.pop();
        }
    }

    public static void reset() {
        VIEWS.clear();
    }

    public static boolean visible(TileEntity tile, float partial) {
        if (VIEWS.isEmpty()) {
            return true;
        }
        AxisAlignedBB bounds = tile.getRenderBoundingBox();
        if (tile instanceof Sculpture.Tile) {
            SculptureTransform pose = ((Sculpture.Tile) tile).transform(partial);
            bounds = PropGeometry.worldBounds(pose.box(), Vector3d.func_237491_b_(tile.func_174877_v())
                .func_178787_e(pose.origin()), pose.rotation()).func_186662_g(.08);
        }
        return visible(bounds);
    }

    public static boolean visible(AxisAlignedBB bounds) {
        return VIEWS.isEmpty() || VIEWS.peek().func_228957_a_(bounds);
    }

    public static boolean managed(TileEntity tile) {
        return tile instanceof Sculpture.Tile || tile instanceof HydraulicPiston.Tile;
    }
}
