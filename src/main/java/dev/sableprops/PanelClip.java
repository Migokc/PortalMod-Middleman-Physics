package dev.sableprops;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.PanelAnimationMode;
import net.mcreator.portalmodmod.block.PanelDeployDirection;
import net.mcreator.portalmodmod.block.PanelFamily;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import software.bernie.geckolib3.core.easing.EasingManager;
import software.bernie.geckolib3.core.easing.EasingType;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.geo.render.built.GeoBone;

final class PanelClip {
    private static final Vector3d ZERO = Vector3d.field_186680_a;
    private static final Vector3d ONE = new Vector3d(1, 1, 1);
    private static final Map<PanelAnimationMode, PanelClip> CLIPS = new HashMap<>();
    private static final Map<String, JsonObject> ASSETS = new HashMap<>();
    private final double length;
    private final List<Bone> chain = new ArrayList<>();
    private final Vector3d center;
    private final AxisAlignedBB plate;

    private PanelClip(PanelAnimationMode mode) {
        boolean tall = mode.getFamily() == PanelFamily.TALL;
        String name = tall ? "tall_panel" : "panel_lunecast";
        JsonObject clip = ASSETS.computeIfAbsent("animations/" + name + ".animation.json", PanelClip::asset)
            .getAsJsonObject("animations").getAsJsonObject(mode.getKey());
        length = clip.has("animation_length") ? clip.get("animation_length").getAsDouble() : mode.getLengthSeconds();
        JsonObject channels = clip.getAsJsonObject("bones");
        JsonArray model = ASSETS.computeIfAbsent("geo/" + name + ".geo.json", PanelClip::asset)
            .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        Map<String, JsonObject> bones = new HashMap<>();
        for (JsonElement entry : model) {
            JsonObject bone = entry.getAsJsonObject();
            bones.put(bone.get("name").getAsString(), bone);
        }
        // frame2 is the full 2-block plate. The lower frame in the tall model has no plate geometry.
        String boneName = tall ? "frame2" : "frame";
        center = tall ? new Vector3d(0, 31, -24) : new Vector3d(0, 15, -16);
        plate = box(0.5, 0.0625, tall ? 1 : 0.5);
        while (boneName != null) {
            JsonObject bone = bones.get(boneName);
            chain.add(new Bone(bone, channels.getAsJsonObject(boneName)));
            boneName = bone.has("parent") ? bone.get("parent").getAsString() : null;
        }
    }

    static synchronized PanelClip of(PanelAnimationMode mode) {
        if (!CLIPS.containsKey(mode)) {
            try {
                CLIPS.put(mode, new PanelClip(mode));
            } catch (RuntimeException failure) {
                org.apache.logging.log4j.LogManager.getLogger("Sable Props").warn("Could not read panel animation " + mode.getKey(), failure);
                CLIPS.put(mode, null);
            }
        }
        return CLIPS.get(mode);
    }

    double length() {
        return length;
    }

    Map<String, IBone> ikHome(PanelAnimationMode mode) {
        Map<String, IBone> bones = new HashMap<>();
        double time = mode.toClipSeconds(1, length);
        for (Bone track : chain) {
            GeoBone bone = new GeoBone();
            bone.setPivotX((float) track.pivot.field_72450_a);
            bone.setPivotY((float) track.pivot.field_72448_b);
            bone.setPivotZ((float) track.pivot.field_72449_c);
            Vector3d angles = sample(track.rotation, time, ZERO).func_216372_d(-1, -1, 1).func_186678_a(Math.PI / 180);
            bone.setRotation(angles);
            bone.setPosition(sample(track.position, time, ZERO));
            bone.setScale(sample(track.scale, time, ONE));
            bones.put(track.name, bone);
        }
        return bones;
    }

    PanelFrame ikPlate(BlockPos pos, BlockState state, PanelAnimationMode home, double[][] frame, double flip) {
        Vector3d up = new Vector3d(frame[1][0], frame[1][1], frame[1][2]);
        Vector3d back = new Vector3d(-frame[2][0], -frame[2][1], -frame[2][2]);
        Quaternion rotation = Rotations.fromAxes(up.func_72431_c(back).func_72432_b(), up, back);
        Vector3d center = new Vector3d(frame[0][0], frame[0][1], frame[0][2]).func_178788_d(up);
        Vector3d origin = center.func_178788_d(PropGeometry.rotate(rotation, this.center));
        Quaternion turn = Vector3f.field_229183_f_.func_229187_a_((float) flip);
        center = PropGeometry.rotate(turn, center.func_72441_c(0, -8, 0)).func_72441_c(0, 8, 0);
        origin = PropGeometry.rotate(turn, origin.func_72441_c(0, -8, 0)).func_72441_c(0, 8, 0);
        turn.func_195890_a(rotation);
        return place(pos, state, home, PanelDeployDirection.getDefault(), center, turn, plate, origin);
    }

    PanelFrame sample(BlockPos pos, BlockState state, PanelAnimationMode mode, PanelDeployDirection direction, double progress) {
        double time = mode.toClipSeconds(progress, length);
        Vector3d point = center;
        Vector3d origin = ZERO;
        Quaternion rotation = new Quaternion(0, 0, 0, 1);
        for (Bone bone : chain) {
            Vector3d angles = sample(bone.rotation, time, ZERO);
            Quaternion turn = euler(angles.func_216372_d(-1, -1, 1));
            Vector3d scale = sample(bone.scale, time, ONE);
            Vector3d shift = bone.pivot.func_178787_e(sample(bone.position, time, ZERO).func_216372_d(-1, 1, 1));
            point = transform(point, bone.pivot, scale, turn, shift);
            origin = transform(origin, bone.pivot, scale, turn, shift);
            turn.func_195890_a(rotation);
            rotation = turn;
        }
        return place(pos, state, mode, direction, point, rotation, plate, origin);
    }

    private static Vector3d transform(Vector3d point, Vector3d pivot, Vector3d scale, Quaternion turn, Vector3d shift) {
        return PropGeometry.rotate(turn, point.func_178788_d(pivot)
            .func_216372_d(scale.field_72450_a, scale.field_72448_b, scale.field_72449_c)).func_178787_e(shift);
    }

    static PanelFrame straight(BlockPos pos, BlockState state, PanelAnimationMode mode, PanelDeployDirection direction,
        double travel, boolean links) {
        double[] plate = mode.getPose(true).getPlate()[0];
        Vector3d center = new Vector3d((plate[0] + plate[3]) * 0.5 - 8, (plate[1] + plate[4]) * 0.5,
            (plate[2] + plate[5]) * 0.5 - 8 + (1 - travel) * mode.getTravelBlocks() * 16);
        PanelFrame frame = place(pos, state, mode, direction, center, new Quaternion(0, 0, 0, 1),
            box((plate[3] - plate[0]) / 32, (plate[4] - plate[1]) / 32, (plate[5] - plate[2]) / 32), center);
        PanelClip clip = links ? of(mode) : null;
        PanelFrame deployed = clip == null ? frame : clip.sample(pos, state, mode, direction, 0);
        Vector3d motion = Vector3d.func_237491_b_(state.func_177229_b(AnimatedPanelBlock.FACING).func_176730_m())
            .func_186678_a((travel - 1) * mode.getTravelBlocks());
        Quaternion plateRotation = new Quaternion(frame.rotation);
        plateRotation.func_195890_a(Vector3f.field_229179_b_.func_229187_a_(-90));
        return new PanelFrame(frame.center, plateRotation, box(frame.localBox.func_216364_b() / 2,
            frame.localBox.func_216362_d() / 2, frame.localBox.func_216360_c() / 2),
            clip == null ? frame.attachmentOrigin : deployed.attachmentOrigin.func_178787_e(motion), deployed.attachmentRotation);
    }

    private static PanelFrame place(BlockPos pos, BlockState state, PanelAnimationMode mode, PanelDeployDirection direction,
        Vector3d center, Quaternion rotation, AxisAlignedBB plate, Vector3d origin) {
        int rolls = mode.getEffectiveDirection(direction).getQuarterTurns() + state.func_177229_b(AnimatedPanelBlock.ROTATION);
        Quaternion roll = Vector3f.field_229183_f_.func_229187_a_(90 * rolls);
        Direction facing = state.func_177229_b(AnimatedPanelBlock.FACING);
        Quaternion face;
        switch (facing) {
            case UP: face = Vector3f.field_229179_b_.func_229187_a_(90); break;
            case DOWN: face = Vector3f.field_229179_b_.func_229187_a_(-90); break;
            case WEST: face = Vector3f.field_229181_d_.func_229187_a_(90); break;
            case EAST: face = Vector3f.field_229181_d_.func_229187_a_(-90); break;
            case SOUTH: face = Vector3f.field_229181_d_.func_229187_a_(180); break;
            default: face = new Quaternion(0, 0, 0, 1);
        }
        face.func_195890_a(roll);
        Vector3d world = placePoint(pos, center, face);
        Vector3d attachment = placePoint(pos, origin, face);
        face.func_195890_a(rotation);
        return new PanelFrame(world, face, plate, attachment, face);
    }

    private static Vector3d placePoint(BlockPos pos, Vector3d point, Quaternion turn) {
        return PropGeometry.rotate(turn, point.func_72441_c(0, -8, 0)).func_186678_a(1.0 / 16)
            .func_72441_c(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5);
    }

    private static AxisAlignedBB box(double x, double y, double z) {
        return new AxisAlignedBB(-x, -y, -z, x, y, z);
    }

    private static Quaternion euler(Vector3d degrees) {
        Quaternion rotation = Vector3f.field_229183_f_.func_229187_a_((float) degrees.field_72449_c);
        rotation.func_195890_a(Vector3f.field_229181_d_.func_229187_a_((float) degrees.field_72448_b));
        rotation.func_195890_a(Vector3f.field_229179_b_.func_229187_a_((float) degrees.field_72450_a));
        return rotation;
    }

    private static JsonObject asset(String path) {
        try (InputStream stream = AnimatedPanelBlock.class.getResourceAsStream("/assets/portalmod_mod/" + path)) {
            if (stream == null) {
                throw new IllegalArgumentException("Missing panel asset " + path);
            }
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);
        } catch (java.io.IOException failure) {
            throw new IllegalArgumentException(path, failure);
        }
    }

    private static Vector3d vector(JsonArray values) {
        return new Vector3d(values.get(0).getAsDouble(), values.get(1).getAsDouble(), values.get(2).getAsDouble());
    }

    private static List<Key> channel(JsonObject tracks, String name) {
        List<Key> keys = new ArrayList<>();
        if (tracks != null && tracks.has(name)) {
            for (Map.Entry<String, JsonElement> entry : tracks.getAsJsonObject(name).entrySet()) {
                JsonObject value = entry.getValue().getAsJsonObject();
                keys.add(new Key(Double.parseDouble(entry.getKey()), vector(value.getAsJsonArray("vector")),
                    value.has("easing") ? EasingType.getEasingTypeFromString(value.get("easing").getAsString()) : EasingType.Linear));
            }
            keys.sort(Comparator.comparingDouble(key -> key.time));
        }
        return keys;
    }

    private static Vector3d sample(List<Key> keys, double time, Vector3d fallback) {
        if (keys.isEmpty()) {
            return fallback;
        }
        Key before = keys.get(0);
        if (time <= before.time) {
            return before.value;
        }
        for (int i = 1; i < keys.size(); i++) {
            Key after = keys.get(i);
            if (time < after.time) {
                double fraction = (time - before.time) / (after.time - before.time);
                double eased = after.easing == null ? fraction : EasingManager.ease(fraction, after.easing, null);
                return before.value.func_178787_e(after.value.func_178788_d(before.value).func_186678_a(eased));
            }
            before = after;
        }
        return before.value;
    }

    private static final class Bone {
        final String name;
        final Vector3d pivot;
        final List<Key> rotation;
        final List<Key> position;
        final List<Key> scale;

        Bone(JsonObject model, JsonObject tracks) {
            name = model.get("name").getAsString();
            pivot = vector(model.getAsJsonArray("pivot")).func_216372_d(-1, 1, 1);
            rotation = channel(tracks, "rotation");
            position = channel(tracks, "position");
            scale = channel(tracks, "scale");
        }
    }

    private static final class Key {
        final double time;
        final Vector3d value;
        final EasingType easing;

        Key(double time, Vector3d value, EasingType easing) {
            this.time = time;
            this.value = value;
            this.easing = easing;
        }
    }
}
