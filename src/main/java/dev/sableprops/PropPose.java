package dev.sableprops;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;

public final class PropPose {
    public final Vector3d feet;
    public final Quaternion rotation;
    public final Vector3d carryOffset;
    public final int epoch;
    public final boolean recoveringCarry;
    public final float holderYaw;
    public final Vector3d carryUp;

    public PropPose(Vector3d feet, Quaternion rotation, Vector3d carryOffset, int epoch, boolean recoveringCarry) {
        this(feet, rotation, carryOffset, epoch, recoveringCarry, Float.NaN, new Vector3d(0, 1, 0));
    }

    public PropPose(Vector3d feet, Quaternion rotation, Vector3d carryOffset, int epoch, boolean recoveringCarry,
        float holderYaw, Vector3d carryUp) {
        this.feet = feet;
        this.rotation = rotation;
        this.carryOffset = carryOffset;
        this.epoch = epoch;
        this.recoveringCarry = recoveringCarry;
        this.holderYaw = holderYaw;
        this.carryUp = carryUp;
    }

    public CompoundNBT encode() {
        CompoundNBT data = new CompoundNBT();
        data.func_74780_a("x", feet.field_72450_a);
        data.func_74780_a("y", feet.field_72448_b);
        data.func_74780_a("z", feet.field_72449_c);
        data.func_74776_a("i", rotation.func_195889_a());
        data.func_74776_a("j", rotation.func_195891_b());
        data.func_74776_a("k", rotation.func_195893_c());
        data.func_74776_a("r", rotation.func_195894_d());
        data.func_74768_a("e", epoch);
        if (Float.isFinite(holderYaw)) {
            data.func_74776_a("hy", holderYaw);
            data.func_74776_a("ux", (float) carryUp.field_72450_a);
            data.func_74776_a("uy", (float) carryUp.field_72448_b);
            data.func_74776_a("uz", (float) carryUp.field_72449_c);
        }
        if (recoveringCarry) {
            data.func_74757_a("recover", true);
        }
        if (carryOffset.func_189985_c() > 1e-8) {
            data.func_74776_a("a", (float) carryOffset.field_72450_a);
            data.func_74776_a("b", (float) carryOffset.field_72448_b);
            data.func_74776_a("c", (float) carryOffset.field_72449_c);
        }
        return data;
    }

    public static PropPose decode(CompoundNBT data) {
        if (!data.func_74764_b("e")) {
            return null;
        }
        return new PropPose(new Vector3d(data.func_74769_h("x"), data.func_74769_h("y"), data.func_74769_h("z")),
            Rotations.normalized(data.func_74760_g("i"), data.func_74760_g("j"), data.func_74760_g("k"), data.func_74760_g("r")),
            new Vector3d(data.func_74760_g("a"), data.func_74760_g("b"), data.func_74760_g("c")),
            data.func_74762_e("e"), data.func_74767_n("recover"),
            data.func_74764_b("hy") ? data.func_74760_g("hy") : Float.NaN,
            data.func_74764_b("hy") ? new Vector3d(data.func_74760_g("ux"), data.func_74760_g("uy"), data.func_74760_g("uz")) : new Vector3d(0, 1, 0));
    }

    public PropPose interpolate(PropPose next, float fraction) {
        if (epoch != next.epoch) {
            return next;
        }
        return new PropPose(lerp(feet, next.feet, fraction), Rotations.interpolate(rotation, next.rotation, fraction),
            lerp(carryOffset, next.carryOffset, fraction), epoch, next.recoveringCarry,
            Float.isFinite(holderYaw) && Float.isFinite(next.holderYaw)
                ? holderYaw + net.minecraft.util.math.MathHelper.func_76142_g(next.holderYaw - holderYaw) * fraction : next.holderYaw,
            next.carryUp);
    }

    public PropPose predictHeldYaw(float yaw) {
        if (!Float.isFinite(holderYaw) || recoveringCarry || carryUp.func_189985_c() < .5) {
            return this;
        }
        float delta = net.minecraft.util.math.MathHelper.func_76142_g(holderYaw - yaw);
        return new PropPose(feet, Rotations.turnAround(rotation, carryUp, delta), carryOffset,
            epoch, recoveringCarry, yaw, carryUp);
    }

    public static Vector3d vanillaFeet(Entity entity, float fraction) {
        return lerp(new Vector3d(entity.field_70142_S, entity.field_70137_T, entity.field_70136_U),
            entity.func_213303_ch(), fraction);
    }

    private static Vector3d lerp(Vector3d from, Vector3d to, float fraction) {
        return from.func_178787_e(to.func_178788_d(from).func_186678_a(fraction));
    }
}
