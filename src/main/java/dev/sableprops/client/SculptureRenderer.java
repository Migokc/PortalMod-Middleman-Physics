package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureSquare;
import dev.sableprops.SculptureTransform;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

@Mod.EventBusSubscriber(modid = "sableprops", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SculptureRenderer extends TileEntityRenderer<Sculpture.Tile> {
    private static final Direction[] SIDES = Direction.values();
    private static final double LAYER_OFFSET = .00015;
    private static final RenderType SOLID = Atlases.func_228783_h_();
    private static final RenderType TRANSLUCENT = Atlases.func_228785_j_();
    private static final Map<BlockState, Map<Direction, List<TexturePatch>>> MATERIAL_CACHE = new HashMap<>();
    private static final Map<BlockState, Map<Direction, List<TexturePatch>>> GEL_CACHE = new HashMap<>();

    @SubscribeEvent
    public static void reloadModels(net.minecraftforge.client.event.ModelBakeEvent event) {
        MATERIAL_CACHE.clear();
        GEL_CACHE.clear();
    }

    private SculptureRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        if (dev.sableprops.AddonSupport.portalModMod()) {
            LeaningGelRenderer.register();
        }
        event.enqueueWork(() -> ClientRegistry.bindTileEntityRenderer(Sculpture.type(), SculptureRenderer::new));
    }

    @Override
    public void func_225616_a_(Sculpture.Tile tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        render(tile, tile.transform(partial), stack, buffers, light, overlay);
    }

    @Override
    public boolean func_188185_a(Sculpture.Tile tile) {
        // The anchor's chunk can be outside the camera while its moved geometry is visible.
        return true;
    }

    static void render(Sculpture.Tile tile, SculptureTransform pose, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        stack.func_227860_a_();
        Vector3d corner = pose.origin();
        stack.func_227861_a_(corner.field_72450_a, corner.field_72448_b, corner.field_72449_c);
        stack.func_227863_a_(pose.rotation());
        World world = tile.func_145831_w();
        Vector3d anchor = Vector3d.func_237491_b_(tile.func_174877_v());
        MatrixStack.Entry matrix = stack.func_227866_c_();
        SculptureLighting lighting = new SculptureLighting(world, pose, anchor, tile.oldShading());
        Map<BlockState, Map<Direction, List<TexturePatch>>> materialCache = MATERIAL_CACHE, gelCache = GEL_CACHE;
        renderSquares(tile, pose, world, anchor, matrix, buffers, light, overlay, false, materialCache, gelCache, lighting);
        renderSquares(tile, pose, world, anchor, matrix, buffers, light, overlay, true, materialCache, gelCache, lighting);
        stack.func_227865_b_();
    }

    private static void renderSquares(Sculpture.Tile tile, SculptureTransform pose, World world, Vector3d anchor,
        MatrixStack.Entry matrix, IRenderTypeBuffer buffers, int light, int overlay, boolean transparent,
        Map<BlockState, Map<Direction, List<TexturePatch>>> materialCache, Map<BlockState, Map<Direction, List<TexturePatch>>> gelCache, SculptureLighting lighting) {
        IVertexBuilder vertices = buffers.getBuffer(transparent ? TRANSLUCENT : SOLID);
        for (Direction side : SIDES) {
            SculptureSquare axes = new SculptureSquare(side, 0, 0);
            for (int v = 0; v < axes.height(pose.box()); v++) {
                for (int u = 0; u < axes.width(pose.box()); u++) {
                    SculptureSquare square = new SculptureSquare(side, u, v);
                    BlockState pattern = tile.pattern(square);
                    BlockState material = pattern == null ? tile.displayMaterial(square) : pattern;
                    Direction source = pattern == null ? tile.source(square) : tile.patternSource(square);
                    int turns = (positive(side) == (axis(side) == 1) ? -1 : 1) * tile.textureTurns(square);
                    if (pattern != null) {
                        turns += tile.patternTurns(square);
                    }
                    BlockState skin=pattern==null&&tile.material(square)==null?Sculpture.placeholder():material;
                    AxisAlignedBB patch = square.bounds(pose.box(), 0);
                    BlockPos tint = new BlockPos(pose.worldPoint(anchor, patch.func_189972_c()));
                    boolean translucent = net.minecraft.client.renderer.RenderTypeLookup.canRenderInLayer(material, RenderType.func_228645_f_());
                    if (!material.func_203425_a(net.minecraft.block.Blocks.field_180401_cv) && translucent == transparent) {
                        renderSurface(patch, side, textures(materialCache, skin, source, false), matrix,
                            vertices, world, tint, material, light, overlay, turns & 3, lighting);
                    }
                    Block gel = transparent ? tile.gel(square) : null;
                    if (gel == null) {
                        continue;
                    }
                    BlockState state = AbstractGelBlock.addSide(side.func_176734_d(), gel.func_176223_P());
                    AxisAlignedBB layer = square.bounds(pose.box(), 1.0 / 16);
                    for (Direction outer : SIDES) {
                        if (outer != side.func_176734_d()) {
                            SculptureSquare neighbor = square.neighbor(outer);
                            if (outer != side && neighbor.exists(pose.box()) && tile.gel(neighbor) != null) {
                                continue;
                            }
                            renderSurface(layer, outer, textures(gelCache, state, outer, true), matrix,
                                vertices, world, tint, state, light, overlay, 0, lighting);
                        }
                    }
                }
            }
        }
    }

    static Direction nextTexture(Sculpture.Hit hit) {
        BlockState state = hit.tile.material(hit.square);
        Direction current = hit.tile.source(hit.square);
        if (state == null) {
            return current;
        }
        List<Direction> unique = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        String currentKey = textureKey(textures(state, current, false));
        for (Direction side : SIDES) {
            String key = textureKey(textures(state, side, false));
            if (!keys.contains(key)) {
                keys.add(key);
                unique.add(side);
            }
        }
        return unique.size() <= 1 ? current : unique.get((keys.indexOf(currentKey) + 1) % unique.size());
    }

    private static String textureKey(List<TexturePatch> patches) {
        List<String> keys = new ArrayList<>();
        for (TexturePatch patch : patches) {
            keys.add(patch.key());
        }
        Collections.sort(keys);
        return String.join("|", keys);
    }

    static List<BakedQuad> quads(BlockState state, IBakedModel model, Direction side, long seed) {
        return model.func_200117_a(state, side, new Random(seed));
    }

    private static List<TexturePatch> textures(Map<BlockState, Map<Direction, List<TexturePatch>>> cache, BlockState state,
        Direction face, boolean gel) {
        if (cache.size() >= 4096 && !cache.containsKey(state)) {
            cache.clear();
        }
        return cache.computeIfAbsent(state, key -> new java.util.EnumMap<>(Direction.class))
            .computeIfAbsent(face, side -> textures(state, side, gel));
    }

    private static List<TexturePatch> textures(BlockState state, Direction side, boolean gel) {
        IBakedModel model = Minecraft.func_71410_x().func_175602_ab().func_184389_a(state);
        List<BakedQuad> quads = new ArrayList<>(quads(state, model, side, 42));
        for (BakedQuad quad : quads(state, model, null, 42)) {
            if (quad.func_178210_d() == side) {
                quads.add(quad);
            }
        }
        double largest = 0;
        List<TexturePatch> result = new ArrayList<>();
        for (BakedQuad quad : quads) {
            TexturePatch patch = TexturePatch.of(quad, side);
            if (patch == null) {
                continue;
            }
            double area = patch.width * patch.height;
            if (area > largest + .0001) {
                result.clear();
                largest = area;
            }
            if (Math.abs(area - largest) <= .0001) {
                result.add(gel ? patch : patch.unitSized());
            }
        }
        return result.isEmpty() ? Collections.singletonList(TexturePatch.sprite(model.func_177554_e())) : result;
    }

    private static void renderSurface(AxisAlignedBB box, Direction side, List<TexturePatch> textures, MatrixStack.Entry matrix,
        IVertexBuilder vertices, World world, BlockPos pos, BlockState state, int light, int overlay, int turns, SculptureLighting lighting) {
        int depthAxis = axis(side);
        int uAxis = depthAxis == 0 ? 1 : 0;
        int vAxis = depthAxis == 2 ? 1 : 2;
        boolean positive = positive(side);
        double depth = positive ? max(box, depthAxis) : min(box, depthAxis);
        double u0 = min(box, uAxis), v0 = min(box, vAxis);
        double width = max(box, uAxis) - u0, height = max(box, vAxis) - v0;
        Vector3f normal = new Vector3f(side.func_82601_c(), side.func_96559_d(), side.func_82599_e());
        normal.func_229188_a_(matrix.func_227872_b_());
        Matrix4f transform = matrix.func_227870_a_();
        boolean reverseWinding = positive == (depthAxis == 1);
        for (int layer = 0; layer < textures.size(); layer++) {
            TexturePatch texture = textures.get(layer).rotate(turns);
            int color = color(world, pos, state, texture.tint);
            double plane = depth + (positive ? 1 : -1) * LAYER_OFFSET * (layer + 1);
            int repeatsU = repeats(width, texture.width), repeatsV = repeats(height, texture.height);
            for (int x = 0; x < repeatsU; x++) {
                for (int y = 0; y < repeatsV; y++) {
                    double u = x * texture.width, v = y * texture.height;
                    double du = Math.min(texture.width, width - u), dv = Math.min(texture.height, height - v);
                    for (int index = 0; index < 4; index++) {
                        int vertex = reverseWinding ? 3 - index : index;
                        double s = vertex == 1 || vertex == 2 ? du : 0;
                        double t = vertex >= 2 ? dv : 0;
                        float a = (float) (u0 + u + s), b = (float) (v0 + v + t), d = (float) plane;
                        float xPos = depthAxis == 0 ? d : a;
                        float yPos = depthAxis == 1 ? d : depthAxis == 0 ? a : b;
                        float zPos = depthAxis == 2 ? d : b;
                        SculptureLighting.Sample sample = lighting.sample(side, xPos, yPos, zPos, state, texture.shade, light);
                        int red = Math.round((color >> 16 & 255) * sample.shade);
                        int green = Math.round((color >> 8 & 255) * sample.shade);
                        int blue = Math.round((color & 255) * sample.shade);
                        int packed = sample.light;
                        vertices.func_227888_a_(transform, xPos, yPos, zPos)
                            .func_225586_a_(red, green, blue, 255)
                            .func_225583_a_(texture.u(s / texture.width, t / texture.height), texture.v(s / texture.width, t / texture.height))
                            .func_227891_b_(overlay).func_227886_a_(packed)
                            .func_225584_a_(normal.func_195899_a(), normal.func_195900_b(), normal.func_195902_c()).func_181675_d();
                    }
                }
            }
        }
    }

    private static int repeats(double length, double unit) {
        return Math.max(1, (int) Math.ceil(length / unit - 1e-5));
    }

    static int color(World world, BlockPos pos, BlockState state, int tint) {
        return tint < 0 ? 0xffffff : Minecraft.func_71410_x().func_184125_al().func_228054_a_(state, world, pos, tint);
    }

    private static int axis(Direction direction) {
        return direction.func_176740_k().ordinal();
    }

    private static boolean positive(Direction direction) {
        return direction.func_82601_c() + direction.func_96559_d() + direction.func_82599_e() > 0;
    }

    private static double min(AxisAlignedBB box, int axis) {
        return axis == 0 ? box.field_72340_a : axis == 1 ? box.field_72338_b : box.field_72339_c;
    }

    private static double max(AxisAlignedBB box, int axis) {
        return axis == 0 ? box.field_72336_d : axis == 1 ? box.field_72337_e : box.field_72334_f;
    }

    private static final class TexturePatch {
        final double width, height;
        final float u, v, uAlong, vAlong, uDown, vDown;
        final int tint;
        final boolean shade;

        TexturePatch(double width, double height, float u, float v, float uAlong, float vAlong, float uDown, float vDown, int tint) {
            this(width, height, u, v, uAlong, vAlong, uDown, vDown, tint, true);
        }

        TexturePatch(double width, double height, float u, float v, float uAlong, float vAlong, float uDown, float vDown, int tint, boolean shade) {
            this.shade = shade;
            this.width = width;
            this.height = height;
            this.u = u;
            this.v = v;
            this.uAlong = uAlong;
            this.vAlong = vAlong;
            this.uDown = uDown;
            this.vDown = vDown;
            this.tint = tint;
        }

        static TexturePatch of(BakedQuad quad, Direction side) {
            int[] data = quad.func_178209_a();
            int stride = data.length / 4, d = axis(side);
            int u = d == 0 ? 1 : 0, v = d == 2 ? 1 : 2;
            float minU = Float.POSITIVE_INFINITY, maxU = Float.NEGATIVE_INFINITY;
            float minV = Float.POSITIVE_INFINITY, maxV = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < data.length; i += stride) {
                float x = Float.intBitsToFloat(data[i + u]), y = Float.intBitsToFloat(data[i + v]);
                minU = Math.min(minU, x);
                maxU = Math.max(maxU, x);
                minV = Math.min(minV, y);
                maxV = Math.max(maxV, y);
            }
            float width = maxU - minU, height = maxV - minV;
            if (width < 1e-4 || height < 1e-4) {
                return null;
            }
            float[] origin = nearest(data, stride, u, v, minU, minV);
            float[] along = nearest(data, stride, u, v, maxU, minV);
            float[] down = nearest(data, stride, u, v, minU, maxV);
            return new TexturePatch(width, height, origin[0], origin[1], along[0] - origin[0], along[1] - origin[1],
                down[0] - origin[0], down[1] - origin[1], quad.func_178211_c(), quad.func_239287_f_());
        }

        static TexturePatch sprite(TextureAtlasSprite sprite) {
            if (sprite == null) {
                sprite = Minecraft.func_71410_x().func_228015_a_(AtlasTexture.field_110575_b)
                    .apply(new net.minecraft.util.ResourceLocation("missingno"));
            }
            return new TexturePatch(1, 1, sprite.func_94209_e(), sprite.func_94206_g(), sprite.func_94212_f() - sprite.func_94209_e(),
                0, 0, sprite.func_94210_h() - sprite.func_94206_g(), -1);
        }

        private static float[] nearest(int[] data, int stride, int u, int v, float x, float y) {
            float best = Float.POSITIVE_INFINITY;
            int selected = 0;
            for (int i = 0; i < data.length; i += stride) {
                float distance = Math.abs(Float.intBitsToFloat(data[i + u]) - x) + Math.abs(Float.intBitsToFloat(data[i + v]) - y);
                if (distance < best) {
                    selected = i;
                    best = distance;
                }
            }
            return new float[] {Float.intBitsToFloat(data[selected + 4]), Float.intBitsToFloat(data[selected + 5])};
        }

        TexturePatch unitSized() {
            return new TexturePatch(1, 1, u, v, uAlong, vAlong, uDown, vDown, tint, shade);
        }

        TexturePatch rotate(int turns) {
            switch (turns) {
                case 1: return new TexturePatch(height, width, u + uAlong, v + vAlong, uDown, vDown, -uAlong, -vAlong, tint, shade);
                case 2: return new TexturePatch(width, height, u + uAlong + uDown, v + vAlong + vDown,
                    -uAlong, -vAlong, -uDown, -vDown, tint, shade);
                case 3: return new TexturePatch(height, width, u + uDown, v + vDown, -uDown, -vDown, uAlong, vAlong, tint, shade);
                default: return this;
            }
        }

        float u(double x, double y) {
            return (float) (u + x * uAlong + y * uDown);
        }

        float v(double x, double y) {
            return (float) (v + x * vAlong + y * vDown);
        }

        String key() {
            return Math.round((u + Math.min(0, uAlong) + Math.min(0, uDown)) * 100_000) + "/"
                + Math.round((v + Math.min(0, vAlong) + Math.min(0, vDown)) * 100_000) + "/"
                + Math.round((Math.abs(uAlong) + Math.abs(uDown)) * 100_000) + "/"
                + Math.round((Math.abs(vAlong) + Math.abs(vDown)) * 100_000) + "/" + tint;
        }
    }
}
