package dev.sableprops.client;

import dev.sableprops.SculptureTransform;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/** A render-local light volume: no retained worlds, positions, or animation history. */
final class SculptureLighting {
    private final World world;
    private final SculptureTransform pose;
    private final Vector3d anchor;
    private final boolean flat;
    private final Map<BlockPos, Cell> cells = new HashMap<>();
    private final Map<Direction, Vector3d> normals = new java.util.EnumMap<>(Direction.class);
    SculptureLighting(World world, SculptureTransform pose, Vector3d anchor, boolean flat) {
        this.world = world; this.pose = pose; this.anchor = anchor; this.flat = flat;
        for (Direction side : Direction.values()) {
            Vector3d origin = pose.worldPoint(anchor, Vector3d.field_186680_a);
            normals.put(side, pose.worldPoint(anchor, Vector3d.func_237491_b_(side.func_176730_m())).func_178788_d(origin));
        }
    }
    Sample sample(Direction side, double x, double y, double z, BlockState material, boolean shaded, int light) {
        if (flat) {
            return new Sample((light & 0xffff0000) | Math.max(light & 65535, material.func_185906_d() * 16), 1);
        }
        Vector3d normal = normals.get(side);
        Vector3d vertex = pose.worldPoint(anchor, new Vector3d(x, y, z));
        Vector3d point = vertex.func_178787_e(normal.func_186678_a(.02));
        double gx = point.field_72450_a - .5, gy = point.field_72448_b - .5, gz = point.field_72449_c - .5;
        int bx = MathHelper.func_76128_c(gx), by = MathHelper.func_76128_c(gy), bz = MathHelper.func_76128_c(gz);
        double block = 0, sky = 0, ao = 0, aoWeight = 0;
        boolean smooth = Minecraft.func_71379_u() && shaded;
        BlockPos faceCell=new BlockPos(point);
        int faceLight=cells.computeIfAbsent(faceCell,p->new Cell(world,p)).light;
        for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = 0; dz <= 1; dz++) {
            double weight = (dx == 0 ? 1 - (gx - bx) : gx - bx) * (dy == 0 ? 1 - (gy - by) : gy - by)
                * (dz == 0 ? 1 - (gz - bz) : gz - bz);
            BlockPos pos = new BlockPos(bx + dx, by + dy, bz + dz);
            Cell cell = cells.computeIfAbsent(pos, p -> new Cell(world, p));
            // Vanilla's AO light mixer replaces zero neighbours with face light;
            // otherwise the inside of an opaque floor darkens an entire bottom row.
            int packed=cell.light==0?faceLight:cell.light;
            block += weight * (packed & 65535); sky += weight * (packed >>> 16);
            // Only the outward hemisphere occludes. A flush backing plane must not create a dark seam.
            double distance=Vector3d.func_237489_a_(pos).func_178788_d(vertex).func_72430_b(normal);
            if (distance > .001) {
                double extent=.5*(Math.abs(normal.field_72450_a)+Math.abs(normal.field_72448_b)+Math.abs(normal.field_72449_c));
                double contact=Math.max(0,1-2*Math.max(0,distance-extent));
                // Normalizing the hemisphere must not turn a distant voxel into full contact AO.
                ao += weight * (1-(1-cell.ao)*contact); aoWeight += weight;
            }
        }
        int emission = material.func_185906_d() * 16;
        int packed = Math.max(emission, (int) Math.round(block)) | ((int) Math.round(sky) << 16);
        float shade = 1; // The existing render type already applies directional lighting.
        if (smooth && emission == 0 && aoWeight > 1e-6) shade *= ao / aoWeight;
        return new Sample(packed, shade);
    }
    static final class Sample {
        final int light; final float shade;
        Sample(int light, float shade) { this.light = light; this.shade = shade; }
    }
    private static final class Cell {
        final int light; final float ao;
        Cell(World world, BlockPos pos) {
            light = WorldRenderer.func_228421_a_(world, pos);
            ao = world.func_180495_p(pos).func_215703_d(world, pos);
        }
    }
}
