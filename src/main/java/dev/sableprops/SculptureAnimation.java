package dev.sableprops;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;

public final class SculptureAnimation {
    public static final int MAX_TICKS = 2400;
    public static final int MAX_KEYS = 64;
    public static final int ALL_TRACKS = -1;
    private static final int TRACK_COUNT = 4;
    private final SculptureTransform rest;
    private final NavigableMap<Integer, Key> keys;

    private SculptureAnimation(SculptureTransform rest, NavigableMap<Integer, Key> keys) {
        this.rest = rest;
        this.keys = Collections.unmodifiableNavigableMap(keys);
    }

    public static SculptureAnimation start(SculptureTransform rest) {
        return new SculptureAnimation(rest.quantized(), new TreeMap<>()).withKey(0, rest);
    }

    public int duration() {
        return keys.isEmpty() ? 0 : keys.lastKey();
    }

    public Set<Integer> times() {
        return keys.navigableKeySet();
    }

    public boolean hasKey(int tick, int track) {
        Key key = keys.get(tick);
        return key != null && (track == ALL_TRACKS || key.curves[track] != null);
    }

    public SculptureEasing easing(int tick, int track) {
        Key key = keys.get(tick);
        if (key == null) {
            return SculptureEasing.LINEAR;
        }
        if (track != ALL_TRACKS) {
            return key.curves[track] == null ? SculptureEasing.LINEAR : key.curves[track];
        }
        SculptureEasing common = null;
        for (SculptureEasing curve : key.curves) {
            if (curve != null) {
                if (common != null && (common.curve != curve.curve || common.mode != curve.mode)) {
                    return null;
                }
                common = curve;
            }
        }
        return common;
    }

    public boolean canAddKey(int tick) {
        return tick >= 0 && tick <= MAX_TICKS && (keys.size() < MAX_KEYS || keys.containsKey(tick));
    }

    public SculptureAnimation withKey(int tick, SculptureTransform pose) {
        return addKey(tick, pose, null, false);
    }

    SculptureAnimation withKey(int tick, SculptureTransform pose, SculptureEasing easing) {
        return addKey(tick, pose, easing, false);
    }

    public SculptureAnimation withChangedKeys(int tick, SculptureTransform pose) {
        return addKey(tick, pose, null, true);
    }

    private SculptureAnimation addKey(int tick, SculptureTransform pose, SculptureEasing easing, boolean changedOnly) {
        if (!canAddKey(tick)) {
            return this;
        }
        SculptureTransform captured = pose.quantized();
        SculptureTransform previous = changedOnly ? sample(tick).quantized() : null;
        Key old = keys.get(tick);
        SculptureEasing[] curves = old == null ? new SculptureEasing[TRACK_COUNT] : old.curves.clone();
        boolean changed = false;
        for (int track = 0; track < TRACK_COUNT; track++) {
            if (previous != null && captured.sameTrack(track, previous)) {
                continue;
            }
            changed = true;
            if (tick == 0 || curves[track] == null && easing == null) {
                curves[track] = SculptureEasing.LINEAR;
            } else if (easing != null) {
                curves[track] = easing;
            }
        }
        return changed ? replacing(tick, new Key(captured, curves)) : this;
    }

    public SculptureAnimation withRest(SculptureTransform pose) {
        SculptureTransform edited = pose.quantized();
        SculptureTransform startingPose = sample(0);
        if (edited.sameValues(startingPose)) {
            return this;
        }
        SculptureTransform nextRest = rest;
        Key zero = keys.get(0);
        SculptureTransform nextZero = zero == null ? rest : zero.pose;
        for (int track = 0; track < TRACK_COUNT; track++) {
            if (!edited.sameTrack(track, startingPose)) {
                nextRest = nextRest.withTrack(track, edited);
                if (zero != null && zero.curves[track] != null) {
                    nextZero = nextZero.withTrack(track, edited);
                }
            }
        }
        NavigableMap<Integer, Key> copy = new TreeMap<>(keys);
        if (zero != null) {
            copy.put(0, new Key(nextZero, zero.curves));
        }
        return new SculptureAnimation(nextRest, copy);
    }

    public SculptureAnimation withEasing(int tick, int track, SculptureEasing easing) {
        if (tick == 0 || !hasKey(tick, track)) {
            return this;
        }
        Key key = keys.get(tick);
        SculptureEasing[] curves = key.curves.clone();
        for (int i = 0; i < TRACK_COUNT; i++) {
            if (curves[i] != null && (track == ALL_TRACKS || i == track)) {
                curves[i] = easing;
            }
        }
        return replacing(tick, new Key(key.pose, curves));
    }

    public SculptureAnimation withoutKey(int tick, int track) {
        if (!hasKey(tick, track)) {
            return this;
        }
        return replacing(tick, keys.get(tick).without(track));
    }

    public SculptureAnimation moveKey(int from, int to, int track) {
        if (from == to || to < 0 || to > MAX_TICKS || !hasKey(from, track)) {
            return this;
        }
        Key source = keys.get(from);
        Key remaining = source.without(track);
        Key target = keys.get(to);
        if (target == null && remaining != null && keys.size() >= MAX_KEYS) {
            return this;
        }
        SculptureEasing[] curves = target == null ? new SculptureEasing[TRACK_COUNT] : target.curves.clone();
        SculptureTransform values = target == null ? rest : target.pose;
        for (int i = 0; i < TRACK_COUNT; i++) {
            if (source.curves[i] != null && (track == ALL_TRACKS || i == track)) {
                if (curves[i] != null) {
                    return this;
                }
                curves[i] = source.curves[i];
                values = values.withTrack(i, source.pose);
            }
        }
        NavigableMap<Integer, Key> copy = new TreeMap<>(keys);
        put(copy, from, remaining);
        copy.put(to, new Key(values, curves));
        return new SculptureAnimation(rest, copy);
    }

    private SculptureAnimation replacing(int tick, Key key) {
        NavigableMap<Integer, Key> copy = new TreeMap<>(keys);
        put(copy, tick, key);
        return new SculptureAnimation(rest, copy);
    }

    private static void put(NavigableMap<Integer, Key> keys, int tick, Key key) {
        if (key == null) {
            keys.remove(tick);
        } else {
            keys.put(tick, key);
        }
    }

    public SculptureTransform sample(double time) {
        double tick = Math.max(0, Math.min(duration(), time));
        double[] sample = new double[TRACK_COUNT * 3];
        for (int track = 0; track < TRACK_COUNT; track++) {
            Map.Entry<Integer, Key> from = keys.floorEntry((int) Math.floor(tick));
            while (from != null && from.getValue().curves[track] == null) {
                from = keys.lowerEntry(from.getKey());
            }
            SculptureTransform start = from == null ? rest : from.getValue().pose;
            int startTick = from == null ? 0 : from.getKey();
            Map.Entry<Integer, Key> to = keys.ceilingEntry((int) Math.ceil(tick));
            while (to != null && to.getValue().curves[track] == null) {
                to = keys.higherEntry(to.getKey());
            }
            if (to == null || startTick == to.getKey()) {
                start.sampleTrack(track, start, 0, sample);
            } else {
                double progress = (tick - startTick) / (to.getKey() - startTick);
                start.sampleTrack(track, to.getValue().pose, to.getValue().curves[track].sample(progress), sample);
            }
        }
        return new SculptureTransform(sample);
    }

    int playhead(int start, long startedAt, boolean powered, long now) {
        long elapsed = now > startedAt ? Math.min(MAX_TICKS, now - startedAt) : 0;
        return (int) Math.max(0, Math.min(duration(), start + (powered ? elapsed : -elapsed)));
    }

    CompoundNBT write() {
        ListNBT list = new ListNBT();
        keys.forEach((tick, key) -> {
            CompoundNBT frame = new CompoundNBT();
            frame.func_74768_a("Tick", tick);
            frame.func_218657_a("Pose", key.pose.write());
            CompoundNBT tracks = new CompoundNBT();
            for (int track = 0; track < TRACK_COUNT; track++) {
                SculptureEasing curve = key.curves[track];
                if (curve != null) {
                    CompoundNBT easing = new CompoundNBT();
                    easing.func_74778_a("Curve", curve.curve.name());
                    easing.func_74778_a("Direction", curve.mode.name());
                    tracks.func_218657_a(Integer.toString(track), easing);
                }
            }
            frame.func_218657_a("Tracks", tracks);
            list.add(frame);
        });
        CompoundNBT tag = new CompoundNBT();
        tag.func_218657_a("Rest", rest.write());
        tag.func_218657_a("Keys", list);
        return tag;
    }

    static SculptureAnimation read(CompoundNBT tag, SculptureTransform rest) {
        ListNBT list = tag.func_150295_c("Keys", 10);
        if (list.isEmpty() && !tag.func_150297_b("Rest", 10)) {
            return null;
        }
        SculptureTransform base = tag.func_150297_b("Rest", 10)
            ? SculptureTransform.read(tag.func_74775_l("Rest")) : rest.quantized();
        NavigableMap<Integer, Key> keys = new TreeMap<>();
        for (int i = 0; i < Math.min(MAX_KEYS, list.size()); i++) {
            CompoundNBT frame = list.func_150305_b(i);
            int tick = frame.func_74762_e("Tick");
            if (tick < 0 || tick > MAX_TICKS || !frame.func_150297_b("Tick", 99) || !frame.func_150297_b("Pose", 10)) {
                continue;
            }
            SculptureEasing[] curves = new SculptureEasing[TRACK_COUNT];
            if (frame.func_150297_b("Tracks", 10)) {
                CompoundNBT tracks = frame.func_74775_l("Tracks");
                for (int track = 0; track < TRACK_COUNT; track++) {
                    String field = Integer.toString(track);
                    if (tracks.func_150297_b(field, 10)) {
                        curves[track] = readEasing(tracks.func_74775_l(field));
                    }
                }
            } else {
                // Legacy full-pose frames key all four tracks with the same easing.
                Arrays.fill(curves, tick == 0 ? SculptureEasing.LINEAR : readEasing(frame));
            }
            Key key = new Key(SculptureTransform.read(frame.func_74775_l("Pose")), curves);
            if (!key.empty()) {
                keys.put(tick, key);
            }
        }
        return new SculptureAnimation(base, keys);
    }

    private static SculptureEasing readEasing(CompoundNBT tag) {
        return tag.func_150297_b("Curve", 8) ? SculptureEasing.read(tag.func_74779_i("Curve"), tag.func_74779_i("Direction"))
            : tag.func_74767_n("Ease") ? SculptureEasing.SMOOTHSTEP : SculptureEasing.LINEAR;
    }

    private static final class Key {
        final SculptureTransform pose;
        final SculptureEasing[] curves;

        Key(SculptureTransform pose, SculptureEasing[] curves) {
            this.pose = pose;
            this.curves = curves;
        }

        Key without(int track) {
            if (track == ALL_TRACKS) {
                return null;
            }
            SculptureEasing[] copy = curves.clone();
            copy[track] = null;
            Key remaining = new Key(pose, copy);
            return remaining.empty() ? null : remaining;
        }

        boolean empty() {
            for (SculptureEasing curve : curves) {
                if (curve != null) {
                    return false;
                }
            }
            return true;
        }
    }
}
