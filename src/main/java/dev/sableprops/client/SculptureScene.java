package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

final class SculptureScene implements AutoCloseable {
    private static final int CELLS_PER_FRAME = 4500;
    private static final Direction[] SIDES = Direction.values();
    private final World world;
    private final BlockPos anchor;
    private final BlockPos.Mutable cell = new BlockPos.Mutable();
    private VertexBuffer mesh;
    private BlockPos meshCenter;
    private BlockPos center;
    private int radius;
    private int scanX, scanY, scanZ;
    private BufferBuilder builder;

    SculptureScene(World world, BlockPos anchor) {
        this.world = world;
        this.anchor = anchor;
    }

    void update(Vector3d around, double needed) {
        int range = Math.max(20, (int) Math.ceil(needed));
        if (center == null || center.func_177951_i(new BlockPos(around)) > 4 || radius != range) {
            center = new BlockPos(around);
            radius = range;
            scanX = scanY = scanZ = -radius;
            builder = new BufferBuilder(131072);
            builder.func_181668_a(GL11.GL_QUADS, DefaultVertexFormats.field_181709_i);
        }
        if (builder == null) {
            return;
        }
        for (int i = 0; i < CELLS_PER_FRAME && scanZ <= radius; i++) {
            if (inside(scanX, scanY, scanZ)) {
                cell.func_181079_c(center.func_177958_n() + scanX, center.func_177956_o() + scanY,
                    center.func_177952_p() + scanZ);
                addCell();
            }
            if (++scanX > radius) {
                scanX = -radius;
                if (++scanY > radius) {
                    scanY = -radius;
                    scanZ++;
                }
            }
        }
        if (scanZ > radius) {
            builder.func_178977_d();
            if (mesh != null) {
                mesh.close();
            }
            mesh = new VertexBuffer(DefaultVertexFormats.field_181709_i);
            mesh.func_227875_a_(builder);
            meshCenter = center;
            builder = null;
        }
    }

    private boolean inside(int x, int y, int z) {
        return x * x + y * y + z * z <= radius * radius;
    }

    private void addCell() {
        if (cell.equals(anchor) || cell.func_177956_o() < 0 || cell.func_177956_o() >= world.func_201572_C()
            || !world.func_175667_e(cell)) {
            return;
        }
        BlockState state = world.func_180495_p(cell);
        if (state.func_185901_i() != BlockRenderType.MODEL) {
            return;
        }
        int visible = 0;
        boolean opaque = state.func_235785_r_(world, cell);
        for (Direction side : SIDES) {
            int x = side.func_82601_c(), y = side.func_96559_d(), z = side.func_82599_e();
            BlockPos neighbor = cell.func_177972_a(side);
            if (!inside(scanX + x, scanY + y, scanZ + z) || !world.func_175667_e(neighbor)
                || !world.func_180495_p(neighbor).func_235785_r_(world, neighbor)) {
                visible |= 1 << side.func_176745_a();
            }
        }
        if (opaque && visible == 0) {
            return;
        }
        IBakedModel model = Minecraft.func_71410_x().func_175602_ab().func_184389_a(state);
        long seed = cell.func_218275_a();
        for (Direction side : SIDES) {
            if ((visible & (1 << side.func_176745_a())) != 0) {
                for (BakedQuad quad : SculptureRenderer.quads(state, model, side, seed)) {
                    addQuad(state, quad);
                }
            }
        }
        for (BakedQuad quad : SculptureRenderer.quads(state, model, null, seed)) {
            addQuad(state, quad);
        }
    }

    private void addQuad(BlockState state, BakedQuad quad) {
        int color = SculptureRenderer.color(world, cell, state, quad.func_178211_c());
        Direction side = quad.func_178210_d();
        float shade = side == Direction.UP ? .76f : side == Direction.DOWN ? .4f : side.func_176740_k() == Direction.Axis.X ? .53f : .65f;
        int red = Math.round((color >> 16 & 255) * shade);
        int green = Math.round((color >> 8 & 255) * shade);
        int blue = Math.round((color & 255) * shade);
        int[] vertices = quad.func_178209_a();
        int stride = vertices.length / 4;
        for (int i = 0; i < vertices.length; i += stride) {
            builder.func_225582_a_(scanX + Float.intBitsToFloat(vertices[i]), scanY + Float.intBitsToFloat(vertices[i + 1]),
                scanZ + Float.intBitsToFloat(vertices[i + 2]))
                .func_225583_a_(Float.intBitsToFloat(vertices[i + 4]), Float.intBitsToFloat(vertices[i + 5]))
                .func_225586_a_(red, green, blue, 255).func_181675_d();
        }
    }

    boolean ready() {
        return mesh != null;
    }

    void render(MatrixStack stack, Vector3d focus) {
        if (mesh == null) {
            return;
        }
        Vector3d offset = Vector3d.func_237491_b_(meshCenter).func_178788_d(focus);
        stack.func_227860_a_();
        stack.func_227861_a_(offset.field_72450_a, offset.field_72448_b, offset.field_72449_c);
        Minecraft.func_71410_x().func_110434_K().func_110577_a(AtlasTexture.field_110575_b);
        RenderSystem.enableTexture();
        RenderSystem.enableAlphaTest();
        RenderSystem.disableCull();
        mesh.func_177359_a();
        DefaultVertexFormats.field_181709_i.func_227892_a_(0);
        mesh.func_227874_a_(stack.func_227866_c_().func_227870_a_(), GL11.GL_QUADS);
        VertexBuffer.func_177361_b();
        DefaultVertexFormats.field_181709_i.func_227895_d_();
        RenderSystem.clearCurrentColor();
        RenderSystem.enableCull();
        stack.func_227865_b_();
    }

    @Override
    public void close() {
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
        builder = null;
        center = null;
    }
}
