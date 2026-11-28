package dev.sableprops;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;

public final class GelVolume {
    public static final int MAX_SIZE = 128;
    public static final int MAX_OFFSET = 128;
    public static final GelVolume DEFAULT = centered(16);

    public final int width;
    public final int height;
    public final int depth;
    public final float offsetX;
    public final float offsetY;
    public final float offsetZ;
    public final boolean gradual;
    public final Source source;

    public GelVolume(int width, int height, int depth, float offsetX, float offsetY, float offsetZ,
        boolean gradual, Source source) {
        this.width = size(width);
        this.height = size(height);
        this.depth = size(depth);
        this.offsetX = offset(offsetX);
        this.offsetY = offset(offsetY);
        this.offsetZ = offset(offsetZ);
        this.gradual = gradual;
        this.source = source;
    }

    static GelVolume centered(int radius) {
        int r = Math.max(1, Math.min(64, radius));
        return new GelVolume(2 * r, 2 * r, 2 * r, .5f - r, .5f - r, .5f - r, false, Source.CENTER);
    }

    public AxisAlignedBB bounds(BlockPos origin) {
        double x = origin.func_177958_n() + (double) offsetX;
        double y = origin.func_177956_o() + (double) offsetY;
        double z = origin.func_177952_p() + (double) offsetZ;
        return new AxisAlignedBB(x, y, z, x + width, y + height, z + depth);
    }

    public Vector3d marker(AxisAlignedBB bounds) {
        return bounds.func_189972_c().func_72441_c(source.x * width * .5, source.y * height * .5, source.z * depth * .5);
    }

    public double strength(Vector3d point, BlockPos origin) {
        double x = (point.field_72450_a - origin.func_177958_n() - offsetX) / width;
        double y = (point.field_72448_b - origin.func_177956_o() - offsetY) / height;
        double z = (point.field_72449_c - origin.func_177952_p() - offsetZ) / depth;
        if (x < 0 || x > 1 || y < 0 || y > 1 || z < 0 || z > 1) {
            return 0;
        }
        if (!gradual) {
            return 1;
        }
        if (source == Source.CENTER) {
            return 1 - 2 * Math.max(Math.abs(x - .5), Math.max(Math.abs(y - .5), Math.abs(z - .5)));
        }
        return .5 + source.x * (x - .5) + source.y * (y - .5) + source.z * (z - .5);
    }

    void write(CompoundNBT tag) {
        tag.func_74768_a("Width", width);
        tag.func_74768_a("Height", height);
        tag.func_74768_a("Depth", depth);
        tag.func_74776_a("OffsetX", offsetX);
        tag.func_74776_a("OffsetY", offsetY);
        tag.func_74776_a("OffsetZ", offsetZ);
        tag.func_74757_a("Gradual", gradual);
        tag.func_74778_a("Source", source.name());
    }

    static GelVolume read(CompoundNBT tag) {
        if (!tag.func_74764_b("Width")) {
            return tag.func_74764_b("Radius") ? centered(tag.func_74762_e("Radius")) : DEFAULT;
        }
        return new GelVolume(tag.func_74762_e("Width"), tag.func_74762_e("Height"), tag.func_74762_e("Depth"),
            tag.func_74760_g("OffsetX"), tag.func_74760_g("OffsetY"), tag.func_74760_g("OffsetZ"),
            tag.func_74767_n("Gradual"), Source.named(tag.func_74779_i("Source")));
    }

    void encode(PacketBuffer buffer) {
        buffer.writeByte(width);
        buffer.writeByte(height);
        buffer.writeByte(depth);
        buffer.writeFloat(offsetX);
        buffer.writeFloat(offsetY);
        buffer.writeFloat(offsetZ);
        buffer.writeBoolean(gradual);
        buffer.writeByte(source.ordinal());
    }

    static GelVolume decode(PacketBuffer buffer) {
        return new GelVolume(buffer.readUnsignedByte(), buffer.readUnsignedByte(), buffer.readUnsignedByte(),
            buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean(), Source.byId(buffer.readUnsignedByte()));
    }

    private static int size(int size) {
        return Math.max(1, Math.min(MAX_SIZE, size));
    }

    private static float offset(float offset) {
        return Float.isFinite(offset) ? Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, offset)) : 0;
    }

    public enum Source {
        CENTER(0, 0, 0), NORTH(0, 0, -1), SOUTH(0, 0, 1), WEST(-1, 0, 0), EAST(1, 0, 0), UP(0, 1, 0), DOWN(0, -1, 0);

        private static final Source[] ALL = values();
        final int x;
        final int y;
        final int z;

        Source(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public Source next() {
            return ALL[(ordinal() + 1) % ALL.length];
        }

        private static Source named(String name) {
            for (Source source : ALL) {
                if (source.name().equals(name)) {
                    return source;
                }
            }
            return CENTER;
        }

        private static Source byId(int id) {
            return id < ALL.length ? ALL[id] : CENTER;
        }
    }
}
