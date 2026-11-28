package dev.sableprops;

import dev.sableprops.client.LightShaftBatch;
import java.nio.ByteBuffer;
import java.util.Random;

/** Verifies exact vertex data and nested portal subranges against the original pass filtering. */
final class LightShaftBatchProbe {
    static void check() {
        Random random = new Random(21731);
        float[] source = new float[1024 * 10];
        for (int vertex = 0; vertex < 1024; vertex++) {
            int offset = vertex * 10;
            for (int value = 0; value < 10; value++) {
                source[offset + value] = random.nextFloat() * 200 - 100;
            }
            for (int color = 3; color <= 6; color++) {
                source[offset + color] = random.nextInt(256);
            }
            source[offset + 7] = random.nextInt(5);
        }
        LightShaftBatch batch = new LightShaftBatch();
        verify(batch, source, 0, 1024);
        ByteBuffer previous = batch.vertices(0);
        verify(batch, source, 173, 913);
        if (batch.vertices(0) != previous) {
            throw new AssertionError("Smaller shaft batches should reuse their direct buffers");
        }
        verify(batch, source, 512, 512);
        verify(batch, source, 1016, 1024);
        verify(batch, source, 0, 1024);
    }

    private static void verify(LightShaftBatch batch, float[] source, int first, int end) {
        batch.pack(source, first, end);
        for (int pass = 0; pass < 5; pass++) {
            int count = 0;
            ByteBuffer vertices = batch.vertices(pass);
            for (int vertex = first; vertex < end; vertex++) {
                int offset = vertex * 10;
                if ((int) source[offset + 7] != pass) {
                    continue;
                }
                count++;
                for (int axis = 0; axis < 3; axis++) {
                    equal(source[offset + axis], vertices.getFloat());
                }
                for (int color = 3; color <= 6; color++) {
                    if ((vertices.get() & 255) != (int) source[offset + color]) {
                        throw new AssertionError("Shaft batch changed a color channel");
                    }
                }
                if (pass >= 3) {
                    equal(source[offset + 8], vertices.getFloat());
                    equal(source[offset + 9], vertices.getFloat());
                }
            }
            if (batch.count(pass) != count || count > 0 && vertices.hasRemaining()) {
                throw new AssertionError("Shaft batch changed pass counts or portal subrange");
            }
        }
    }

    private static void equal(float expected, float actual) {
        if (Float.floatToIntBits(expected) != Float.floatToIntBits(actual)) {
            throw new AssertionError("Shaft batch changed a position, UV or vertex order");
        }
    }
}
