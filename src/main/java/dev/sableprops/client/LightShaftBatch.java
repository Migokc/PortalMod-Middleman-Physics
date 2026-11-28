package dev.sableprops.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Packs the shaft's deferred passes without changing their vertex order. */
public final class LightShaftBatch {
    public static final int PASSES = 5;
    private final int[] counts = new int[PASSES];
    private final ByteBuffer[] buffers = new ByteBuffer[PASSES];

    public void pack(float[] source, int first, int end) {
        Arrays.fill(counts, 0);
        for (int vertex = first; vertex < end; vertex++) {
            counts[(int) source[vertex * 10 + 7]]++;
        }
        for (int pass = 0; pass < PASSES; pass++) {
            int bytes = Math.multiplyExact(counts[pass], stride(pass));
            if (bytes == 0) {
                continue;
            }
            ByteBuffer buffer = buffers[pass];
            if (buffer == null || buffer.capacity() < bytes) {
                int capacity = Math.max(4096, bytes);
                if (buffer != null && buffer.capacity() <= Integer.MAX_VALUE / 2) {
                    capacity = Math.max(capacity, buffer.capacity() * 2);
                }
                buffers[pass] = buffer = ByteBuffer.allocateDirect(capacity).order(ByteOrder.nativeOrder());
            }
            buffer.clear();
            buffer.limit(bytes);
        }
        for (int vertex = first; vertex < end; vertex++) {
            int offset = vertex * 10;
            int pass = (int) source[offset + 7];
            ByteBuffer buffer = buffers[pass];
            buffer.putFloat(source[offset]).putFloat(source[offset + 1]).putFloat(source[offset + 2]);
            buffer.put((byte) (int) source[offset + 3]).put((byte) (int) source[offset + 4])
                .put((byte) (int) source[offset + 5]).put((byte) (int) source[offset + 6]);
            if (pass >= 3) {
                buffer.putFloat(source[offset + 8]).putFloat(source[offset + 9]);
            }
        }
        for (int pass = 0; pass < PASSES; pass++) {
            if (counts[pass] > 0) {
                buffers[pass].flip();
            }
        }
    }

    public int count(int pass) {
        return counts[pass];
    }

    public ByteBuffer vertices(int pass) {
        return buffers[pass];
    }

    public static int stride(int pass) {
        return pass < 3 ? 16 : 24;
    }
}
