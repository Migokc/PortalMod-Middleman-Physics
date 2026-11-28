package dev.sableprops;

import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

public final class Rotations {
    private Rotations() {}

    public static Quaternion interpolate(Quaternion from, Quaternion to, float progress) {
        float x = from.func_195889_a();
        float y = from.func_195891_b();
        float z = from.func_195893_c();
        float w = from.func_195894_d();
        float dot = x * to.func_195889_a() + y * to.func_195891_b()
            + z * to.func_195893_c() + w * to.func_195894_d();
        float sign = dot < 0 ? -1 : 1;
        float inverse = 1 - progress;
        return normalized(x * inverse + sign * to.func_195889_a() * progress,
            y * inverse + sign * to.func_195891_b() * progress,
            z * inverse + sign * to.func_195893_c() * progress,
            w * inverse + sign * to.func_195894_d() * progress);
    }

    public static Quaternion normalized(float x, float y, float z, float w) {
        double length = Math.sqrt(x * x + y * y + z * z + w * w);
        if (!Double.isFinite(length) || length < 1e-6) {
            return new Quaternion(0, 0, 0, 1);
        }
        return new Quaternion((float) (x / length), (float) (y / length),
            (float) (z / length), (float) (w / length));
    }

    public static Quaternion upright(float yaw) {
        return Vector3f.field_229181_d_.func_229187_a_(180 - yaw);
    }

    static Quaternion fromAxes(Vector3d x, Vector3d y, Vector3d z) {
        double xx = x.field_72450_a, yy = y.field_72448_b, zz = z.field_72449_c;
        double trace = xx + yy + zz;
        if (trace > 0) {
            double s = 2 * Math.sqrt(1 + trace);
            return normalized((float) ((y.field_72449_c - z.field_72448_b) / s),
                (float) ((z.field_72450_a - x.field_72449_c) / s),
                (float) ((x.field_72448_b - y.field_72450_a) / s), (float) (s / 4));
        }
        if (xx >= yy && xx >= zz) {
            double s = 2 * Math.sqrt(1 + xx - yy - zz);
            return normalized((float) (s / 4), (float) ((x.field_72448_b + y.field_72450_a) / s),
                (float) ((x.field_72449_c + z.field_72450_a) / s), (float) ((y.field_72449_c - z.field_72448_b) / s));
        }
        if (yy >= zz) {
            double s = 2 * Math.sqrt(1 + yy - xx - zz);
            return normalized((float) ((y.field_72450_a + x.field_72448_b) / s), (float) (s / 4),
                (float) ((y.field_72449_c + z.field_72448_b) / s), (float) ((z.field_72450_a - x.field_72449_c) / s));
        }
        double s = 2 * Math.sqrt(1 + zz - xx - yy);
        return normalized((float) ((z.field_72450_a + x.field_72449_c) / s),
            (float) ((z.field_72448_b + y.field_72449_c) / s), (float) (s / 4),
            (float) ((x.field_72448_b - y.field_72450_a) / s));
    }

    public static Quaternion turnAround(Quaternion rotation, Vector3d axis, float degrees) {
        Quaternion yaw = new Vector3f(axis).func_229187_a_(degrees);
        yaw.func_195890_a(rotation);
        return yaw;
    }

    public static boolean tipped(Quaternion rotation) {
        return PropGeometry.rotate(rotation, new Vector3d(0, 1, 0)).field_72448_b <= 0.500001;
    }

    public static Vector3d rotateBetween(Quaternion from, Quaternion to, Vector3d vector) {
        Quaternion inverse = new Quaternion(-from.func_195889_a(), -from.func_195891_b(), -from.func_195893_c(), from.func_195894_d());
        return PropGeometry.rotate(to, PropGeometry.rotate(inverse, vector));
    }
}
