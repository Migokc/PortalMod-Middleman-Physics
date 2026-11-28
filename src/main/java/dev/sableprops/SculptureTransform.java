package dev.sableprops;

import java.util.Arrays;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

public final class SculptureTransform {
    public static final int PIXELS_PER_BLOCK = 16;
    public static final int MAX_PIXELS = 512;
    public static final int SIZE = 0, POSITION = 1, ROTATION = 2, PIVOT = 3;
    public static final SculptureTransform DEFAULT = new SculptureTransform(16, 16, 16, 0, 0, 0, 0, 0, 0, 8, 8, 8);

    private final double[] values;
    private final Quaternion rotation;
    private final Vector3d origin;
    private final AxisAlignedBB box;

    SculptureTransform(double... values) {
        this.values = values.clone();
        rotation = axisRotation(2);
        rotation.func_195890_a(axisRotation(1));
        rotation.func_195890_a(axisRotation(0));
        Vector3d pivot = vector(PIVOT);
        origin = vector(POSITION).func_178787_e(pivot).func_178788_d(PropGeometry.rotate(rotation, pivot));
        Vector3d size = vector(SIZE);
        box = new AxisAlignedBB(Vector3d.field_186680_a, size);
    }

    public double component(int mode, int axis) {
        return values[mode * 3 + axis];
    }

    boolean sameValues(SculptureTransform other) {
        return Arrays.equals(values, other.values);
    }

    public SculptureTransform quantized() {
        double[] next = values.clone();
        for (int i = 0; i < next.length; i++) {
            next[i] = sanitize(i / 3, next[i], DEFAULT.values[i]);
        }
        return new SculptureTransform(next);
    }

    void sampleTrack(int mode, SculptureTransform next, double progress, double[] sample) {
        for (int i = mode * 3; i < mode * 3 + 3; i++) {
            double travel = next.values[i] - values[i];
            if (mode == ROTATION) {
                travel = sanitize(ROTATION, travel, 0);
            }
            double value = values[i] + travel * progress;
            sample[i] = mode == ROTATION ? value : Math.max(mode == SIZE ? 1 : -MAX_PIXELS, Math.min(MAX_PIXELS, value));
        }
    }

    boolean sameTrack(int mode, SculptureTransform other) {
        int offset = mode * 3;
        return values[offset] == other.values[offset] && values[offset + 1] == other.values[offset + 1]
            && values[offset + 2] == other.values[offset + 2];
    }

    public SculptureTransform withTrack(int mode, SculptureTransform source) {
        double[] next = values.clone();
        System.arraycopy(source.values, mode * 3, next, mode * 3, 3);
        return new SculptureTransform(next);
    }

    public SculptureTransform with(int mode, int axis, double value) {
        double[] next = values.clone();
        next[mode * 3 + axis] = sanitize(mode, value, component(mode, axis));
        return new SculptureTransform(next);
    }

    public static double sanitize(int mode, double value, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        if (mode == ROTATION) {
            double wrapped = value % 360;
            if (wrapped == 0) {
                return 0;
            }
            return wrapped >= 180 ? wrapped - 360 : wrapped < -180 ? wrapped + 360 : wrapped;
        }
        return Math.max(mode == SIZE ? 1 : -MAX_PIXELS, Math.min(MAX_PIXELS, Math.round(value)));
    }

    public static double snap(int mode, double value) {
        int increment = mode == ROTATION ? 15 : PIXELS_PER_BLOCK;
        double snapped = Math.round(value / increment) * (double) increment;
        return mode == SIZE ? Math.max(PIXELS_PER_BLOCK, snapped) : snapped;
    }

    public Vector3d vector(int mode) {
        return new Vector3d(component(mode, 0), component(mode, 1), component(mode, 2))
            .func_186678_a(1.0 / PIXELS_PER_BLOCK);
    }

    public Vector3d origin() {
        return origin;
    }

    public Quaternion rotation() {
        return new Quaternion(rotation);
    }

    public AxisAlignedBB box() {
        return box;
    }

    public double surroundingsRadius() {
        return Math.max(20, vector(SIZE).func_72433_c() * .5 + 3);
    }

    public Vector3d worldPoint(Vector3d corner, Vector3d local) {
        return corner.func_178787_e(origin).func_178787_e(PropGeometry.rotate(rotation, local));
    }

    public Vector3d worldAxis(int mode, int axis) {
        Vector3d direction = axis == 0 ? new Vector3d(1, 0, 0) : axis == 1 ? new Vector3d(0, 1, 0) : new Vector3d(0, 0, 1);
        if (mode == SIZE) {
            return PropGeometry.rotate(rotation, direction);
        }
        if (mode == ROTATION) {
            for (int higher = axis + 1; higher < 3; higher++) {
                direction = PropGeometry.rotate(axisRotation(higher), direction);
            }
        }
        return direction;
    }

    private Quaternion axisRotation(int axis) {
        Vector3f vector = axis == 0 ? Vector3f.field_229179_b_ : axis == 1 ? Vector3f.field_229181_d_ : Vector3f.field_229183_f_;
        return vector.func_229187_a_((float) component(ROTATION, axis));
    }

    public CompoundNBT write() {
        CompoundNBT tag = new CompoundNBT();
        for (int i = 0; i < values.length; i++) {
            tag.func_74780_a(Integer.toString(i), values[i]);
        }
        return tag;
    }

    public static SculptureTransform read(CompoundNBT tag) {
        double[] values = DEFAULT.values.clone();
        for (int i = 0; i < values.length; i++) {
            String key = Integer.toString(i);
            if (tag.func_150297_b(key, 99)) {
                values[i] = sanitize(i / 3, tag.func_74769_h(key), values[i]);
            }
        }
        return new SculptureTransform(values);
    }
}
