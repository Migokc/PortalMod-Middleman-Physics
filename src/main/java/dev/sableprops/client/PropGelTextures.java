package dev.sableprops.client;

import dev.sableprops.GelCoating;
import dev.sableprops.GelType;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

public final class PropGelTextures {
    private static final int CACHE_SIZE = 128;
    private static final ResourceLocation SCULPTURE_SKIN=new ResourceLocation("sableprops","textures/item/sculpture.png");
    private static final ResourceLocation CAMERA_SKIN = new ResourceLocation("portalmod_mod", "textures/block/camera.png");
    private static final Map<String, Entry> TEXTURES = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true);
    private static final ThreadLocal<GelCoating> CURRENT = new ThreadLocal<>();
    private static long frame;

    private PropGelTextures() {}

    public static GelCoating set(GelCoating coating) {
        GelCoating previous = CURRENT.get();
        if (coating == null || coating.gel == GelType.NONE) {
            CURRENT.remove();
        } else {
            CURRENT.set(coating);
        }
        return previous;
    }

    public static void nextFrame() {
        frame++;
    }

    public static ResourceLocation texture(ResourceLocation base) {
        GelCoating current = CURRENT.get();
        if (current == null || !isSkin(base)) {
            return base;
        }
        String key = base + "/" + current.seed + "/" + current.rgb;
        Entry entry = TEXTURES.get(key);
        if (entry == null) {
            ResourceLocation slot;
            if (TEXTURES.size() == CACHE_SIZE) {
                Map.Entry<String, Entry> oldest = TEXTURES.entrySet().iterator().next();
                if (oldest.getValue().usedFrame == frame) {
                    // A buffer can still refer to every slot until this frame is flushed.
                    return base;
                }
                slot = oldest.getValue().texture;
                TEXTURES.remove(oldest.getKey());
            } else {
                slot = new ResourceLocation("sableprops", "gel/slot_" + TEXTURES.size());
            }
            Minecraft.func_71410_x().func_110434_K().func_229263_a_(slot, new CoatedTexture(base, current));
            entry = new Entry(slot);
            TEXTURES.put(key, entry);
        }
        entry.usedFrame = frame;
        return entry.texture;
    }

    private static boolean isSkin(ResourceLocation texture) {
        String path = texture.func_110623_a();
        return SCULPTURE_SKIN.equals(texture) || CAMERA_SKIN.equals(texture) || ((path.startsWith("textures/entity/") || path.startsWith("textures/entities/"))
            && path.endsWith(".png") && !path.contains("emissive") && !path.contains("glow")
            && !path.contains("laser") && !path.contains("overlay"));
    }

    private static final class Entry {
        private final ResourceLocation texture;
        private long usedFrame;

        private Entry(ResourceLocation texture) {
            this.texture = texture;
        }
    }

    private static final class CoatedTexture extends SimpleTexture {
        private final GelCoating coating;

        private CoatedTexture(ResourceLocation texture, GelCoating coating) {
            super(texture);
            this.coating = coating;
        }

        @Override
        protected TextureData func_215246_b(IResourceManager resources) {
            TextureData data = super.func_215246_b(resources);
            try {
                NativeImage image = data.func_217800_b();
                int[] mask = GelNoise.pattern(coating.seed);
                int width = image.func_195702_a();
                int height = image.func_195714_b();
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        int noise = mask[(y * GelNoise.SIZE / height) * GelNoise.SIZE + x * GelNoise.SIZE / width];
                        image.func_195700_a(x, y, GelNoise.composite(image.func_195709_a(x, y), coating.rgb, noise));
                    }
                }
            } catch (IOException ignored) {
                // SimpleTexture reports the original load error through TextureManager.
            }
            return data;
        }
    }
}
