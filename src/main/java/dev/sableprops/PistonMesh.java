package dev.sableprops;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Direction;

/** Piston2 surfaces, split at texture repeat boundaries instead of scaling UVs. */
public final class PistonMesh {
    private static final Map<String, JsonObject> PARTS = load();
    private PistonMesh() {}

    private static Map<String, JsonObject> load() {
        try (InputStreamReader reader = new InputStreamReader(PistonMesh.class.getResourceAsStream(
            "/assets/sableprops/piston_parts.json"), StandardCharsets.UTF_8)) {
            Map<String, JsonObject> parts = new HashMap<>();
            JsonObject source = new JsonParser().parse(reader).getAsJsonObject().getAsJsonObject("parts");
            source.entrySet().forEach(entry -> parts.put(entry.getKey(), entry.getValue().getAsJsonObject()));
            return parts;
        } catch (Exception error) { throw new IllegalStateException("Cannot load piston2 geometry", error); }
    }

    public static List<Span> slices(double length, double start, double end, double first, double last, boolean anchorEnd) {
        if (length <= 1e-8) return Collections.emptyList();
        double sign = Math.signum(end - start), period = Math.abs(end - start) - first - last;
        double leading = Math.min(first, length < first + last ? length / 2 : first);
        double trailing = Math.min(last, length - leading), stop = length - trailing;
        List<Span> result = new ArrayList<>();
        if (leading > 0) result.add(new Span(0, leading, start, start + sign * leading));
        for (double cursor = leading; stop - cursor > 1e-8;) {
            if (period <= 0) throw new IllegalArgumentException("No repeatable pixels between borders");
            double remaining = stop - cursor, offset = anchorEnd ? (period - remaining % period) % period : 0;
            if (offset < 1e-8 || period - offset < 1e-8) offset = 0;
            double count = Math.min(remaining, period - offset), uv = start + sign * (first + offset);
            result.add(new Span(cursor, cursor + count, uv, uv + sign * count));
            cursor += count;
        }
        if (trailing > 0) result.add(new Span(stop, length, end - sign * trailing, end));
        return result;
    }

    public static List<Quad> build(String name, double width, double length) {
        JsonObject part = PARTS.get(name);
        if (part == null) throw new IllegalArgumentException("Unknown piston part " + name);
        double[] low = new double[3], high = new double[3];
        for (int a = 0; a < 3; a++) {
            double scale = a == 1 ? length : width;
            low[a] = part.getAsJsonArray("from").get(a).getAsDouble() * scale;
            high[a] = part.getAsJsonArray("to").get(a).getAsDouble() * scale;
        }
        List<Quad> quads = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : part.getAsJsonObject("faces").entrySet()) {
            Direction side = Direction.func_176739_a(entry.getKey());
            JsonObject face = entry.getValue().getAsJsonObject();
            double[] uv = new double[4], border = new double[4];
            for (int i = 0; i < 4; i++) {
                uv[i] = face.getAsJsonArray("uv").get(i).getAsDouble();
                border[i] = face.getAsJsonArray("borders").get(i).getAsDouble();
            }
            int depth = side.func_176740_k().ordinal();
            int ua = depth == 0 ? 2 : 0, va = depth == 1 ? 2 : 1;
            int us = side == Direction.NORTH || side == Direction.EAST ? -1 : 1;
            int vs = side == Direction.UP ? 1 : -1;
            double plane = side.func_176743_c() == Direction.AxisDirection.POSITIVE ? high[depth] : low[depth];
            List<Span> across = slices(high[ua] - low[ua], uv[0], uv[2], border[0], border[1], false);
            List<Span> along = slices(high[va] - low[va], uv[1], uv[3], border[2], border[3], face.get("anchorVEnd").getAsBoolean());
            for (Span u : across) for (Span v : along) {
                double[][] vertices = new double[4][5];
                for (int i = 0; i < 4; i++) {
                    double a = i == 1 || i == 2 ? u.to : u.from, b = i >= 2 ? v.to : v.from;
                    vertices[i][depth] = plane / 16;
                    vertices[i][ua] = (us > 0 ? low[ua] + a : high[ua] - a) / 16;
                    vertices[i][va] = (vs > 0 ? low[va] + b : high[va] - b) / 16;
                    vertices[i][3] = i == 1 || i == 2 ? u.uvTo : u.uvFrom;
                    vertices[i][4] = i >= 2 ? v.uvTo : v.uvFrom;
                }
                quads.add(new Quad(side, new double[][]{vertices[0], vertices[3], vertices[2], vertices[1]}));
            }
        }
        return quads;
    }

    public static final class Span {
        public final double from, to, uvFrom, uvTo;
        Span(double from, double to, double uvFrom, double uvTo) {
            this.from = from; this.to = to; this.uvFrom = uvFrom; this.uvTo = uvTo;
        }
    }
    public static final class Quad {
        public final Direction side;
        public final double[][] vertices;
        Quad(Direction side, double[][] vertices) { this.side = side; this.vertices = vertices; }
    }
}
