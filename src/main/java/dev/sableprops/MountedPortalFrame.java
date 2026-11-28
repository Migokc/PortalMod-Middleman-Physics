package dev.sableprops;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.portal.OrthonormalBasis;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.math.Vec3;

public final class MountedPortalFrame {
    private static final AxisAlignedBB APERTURE = new AxisAlignedBB(-.5, -1, -.001, .5, 1, .0615);
    public final Vector3d normal, up, right;
    private final Quaternion rotation;

    private MountedPortalFrame(Vector3d normal, Vector3d up) {
        this.normal = normal;
        right = up.func_72431_c(normal).func_72432_b();
        this.up = normal.func_72431_c(right).func_72432_b();
        rotation = Rotations.fromAxes(right, this.up, normal);
    }

    public static MountedPortalFrame of(Vector3d normal, Vector3d up) {
        Vector3d unit = normal.func_72432_b();
        if (!Double.isFinite(unit.func_189985_c()) || !Double.isFinite(up.func_189985_c())
            || unit.func_189985_c() < .99 || up.func_72431_c(unit).func_189985_c() < 1e-6) {
            return null;
        }
        return new MountedPortalFrame(unit, up);
    }

    public static MountedPortalFrame get(PortalEntity portal) {
        return portal instanceof LinkedPortalAccess ? ((LinkedPortalAccess) portal).sableprops$mountedFrame() : null;
    }

    public Quaternion rotation() {
        return new Quaternion(rotation);
    }

    public AxisAlignedBB bounds(Vector3d center) {
        return PropGeometry.worldBounds(APERTURE, center, rotation);
    }

    public Vec3 project(Vector3d center, Vec3 point) {
        Vector3d offset = point.to3d().func_178788_d(center);
        return new Vec3(offset.func_72430_b(right), offset.func_72430_b(up), 0);
    }

    public OrthonormalBasis basis(boolean destination) {
        return new OrthonormalBasis(new Vec3(destination ? right.func_216371_e() : right), new Vec3(up));
    }

    public static MountedPortalFrame read(CompoundNBT tag) {
        return of(readVector(tag, "Normal"), readVector(tag, "Up"));
    }

    public CompoundNBT write() {
        CompoundNBT tag = new CompoundNBT();
        writeVector(tag, "Normal", normal);
        writeVector(tag, "Up", up);
        return tag;
    }

    static void writeVector(CompoundNBT tag, String key, Vector3d value) {
        tag.func_74780_a(key + "X", value.field_72450_a);
        tag.func_74780_a(key + "Y", value.field_72448_b);
        tag.func_74780_a(key + "Z", value.field_72449_c);
    }

    static Vector3d readVector(CompoundNBT tag, String key) {
        return new Vector3d(tag.func_74769_h(key + "X"), tag.func_74769_h(key + "Y"), tag.func_74769_h(key + "Z"));
    }
}
