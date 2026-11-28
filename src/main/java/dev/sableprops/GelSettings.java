package dev.sableprops;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.vector.Vector3d;

public final class GelSettings {
    static final int WIRE_BYTES = 28 + Double.BYTES;
    public static final int MIN_JUMP = 25;
    public static final int MAX_JUMP = 300;
    public static final int MIN_ENERGY = -75;
    public static final int MAX_ENERGY = 75;
    public static final double MIN_SPEED = 1;
    public static final double MAX_SPEED = 60;
    public static final double DEFAULT_ACCELERATION = 20;
    public static final double MAX_ACCELERATION = 240;
    public static final GelSettings DEFAULT = new GelSettings(16, 100, 0, 0);

    public final GelVolume volume;
    public final int firstJump;
    public final int energy;
    public final double propulsionSpeed;
    public final double propulsionAcceleration;
    public final double strength;

    public GelSettings(int radius, int firstJump, int energy, double propulsionSpeed) {
        this(GelVolume.centered(radius), firstJump, energy, propulsionSpeed);
    }

    public GelSettings(GelVolume volume, int firstJump, int energy, double propulsionSpeed) {
        this(volume, firstJump, energy, propulsionSpeed, -1);
    }

    public GelSettings(GelVolume volume, int firstJump, int energy, double propulsionSpeed, double propulsionAcceleration) {
        this(volume, firstJump, energy, propulsionSpeed, propulsionAcceleration, 1);
    }

    private GelSettings(GelVolume volume, int firstJump, int energy, double propulsionSpeed, double propulsionAcceleration,
        double strength) {
        this.volume = volume;
        this.firstJump = bound(firstJump, MIN_JUMP, MAX_JUMP);
        this.energy = bound(energy, MIN_ENERGY, MAX_ENERGY);
        this.propulsionSpeed = Double.isFinite(propulsionSpeed) && propulsionSpeed > 0
            ? Math.max(MIN_SPEED, Math.min(MAX_SPEED, propulsionSpeed)) : 0;
        this.propulsionAcceleration = Double.isFinite(propulsionAcceleration) && propulsionAcceleration >= 0
            ? Math.min(MAX_ACCELERATION, propulsionAcceleration) : -1;
        this.strength = strength;
    }

    GelSettings withStrength(double strength) {
        return strength == 1 ? this : new GelSettings(volume, firstJump, energy, propulsionSpeed, propulsionAcceleration, strength);
    }

    public double jumpMultiplier() {
        return 1 + (firstJump - 100) / 100.0 * strength;
    }

    public double reboundMultiplier() {
        return Math.sqrt(1 + energy / 100.0 * strength);
    }

    public boolean tunesPropulsion() {
        return propulsionSpeed > 0 || propulsionAcceleration >= 0;
    }

    Vector3d propel(Vector3d velocity, Vector3d steering, double normalLimit) {
        if (!tunesPropulsion()) {
            return velocity;
        }
        double limit = propulsionSpeed > 0 ? propulsionSpeed / 20 : normalLimit;
        double speed = Math.hypot(velocity.field_72450_a, velocity.field_72449_c);
        Vector3d input = steering.func_216372_d(1, 0, 1);
        double strength = Math.min(1, input.func_72433_c());
        if (strength < 1e-4) {
            return velocity;
        }
        Vector3d direction = input.func_72432_b();
        double forward = velocity.func_72430_b(direction);
        double sidewaysSquared = Math.max(0, speed * speed - forward * forward);
        double available = Math.sqrt(Math.max(0, limit * limit - sidewaysSquared)) - forward;
        double acceleration = propulsionAcceleration < 0 ? DEFAULT_ACCELERATION : propulsionAcceleration;
        double extra = Math.min(acceleration / 400 * strength, available);
        return extra > 0 ? velocity.func_178787_e(direction.func_186678_a(extra)) : velocity;
    }

    public Vector3d adjustedPropulsion(Vector3d normalGel, Vector3d incoming, Vector3d steering, double normalLimit) {
        if (!tunesPropulsion() || steering.func_189985_c() < 1e-8) {
            return normalGel;
        }
        Vector3d configured = propel(incoming, steering, normalLimit);
        return normalGel.func_178787_e(configured.func_178788_d(normalGel).func_186678_a(strength));
    }

    public void write(CompoundNBT tag) {
        volume.write(tag);
        tag.func_74768_a("FirstJump", firstJump);
        tag.func_74768_a("Energy", energy);
        tag.func_74780_a("PropulsionSpeed", propulsionSpeed);
        tag.func_74780_a("PropulsionAcceleration", propulsionAcceleration);
    }

    public static GelSettings read(CompoundNBT tag) {
        return tag.func_74764_b("FirstJump") ? new GelSettings(GelVolume.read(tag), tag.func_74762_e("FirstJump"),
            tag.func_74762_e("Energy"), tag.func_74769_h("PropulsionSpeed"),
            tag.func_150297_b("PropulsionAcceleration", 99) ? tag.func_74769_h("PropulsionAcceleration") : -1) : DEFAULT;
    }

    void encode(PacketBuffer buffer) {
        volume.encode(buffer);
        buffer.writeShort(firstJump);
        buffer.writeByte(energy);
        buffer.writeDouble(propulsionSpeed);
        buffer.writeDouble(propulsionAcceleration);
    }

    static GelSettings decode(PacketBuffer buffer) {
        return new GelSettings(GelVolume.decode(buffer), buffer.readUnsignedShort(), buffer.readByte(), buffer.readDouble(),
            buffer.readDouble());
    }

    private static int bound(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
