package dev.sableprops.client;

import java.util.Random;

public final class GelNoise {
    static final int SIZE = 32;
    private static final int CELL_SIZE = 2;
    private static final int GRID = SIZE / CELL_SIZE + 1;

    private GelNoise() {}

    public static int[] pattern(long seed) {
        Random random = new Random(seed);
        int[] broad = new int[GRID * GRID];
        for (int i = 0; i < broad.length; i++) {
            broad[i] = random.nextInt(256);
        }
        int[] pixels = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int cell = (y / CELL_SIZE) * GRID + x / CELL_SIZE;
                int left = (CELL_SIZE - y % CELL_SIZE) * broad[cell] + (y % CELL_SIZE) * broad[cell + GRID];
                int right = (CELL_SIZE - y % CELL_SIZE) * broad[cell + 1] + (y % CELL_SIZE) * broad[cell + GRID + 1];
                int noise = ((CELL_SIZE - x % CELL_SIZE) * left + (x % CELL_SIZE) * right) / (CELL_SIZE * CELL_SIZE)
                    + random.nextInt(61) - 30;
                pixels[y * SIZE + x] = Math.max(0, Math.min(255, (noise - 101) * 5));
            }
        }
        return pixels;
    }

    public static int composite(int abgr, int rgb, int noise) {
        int alpha = abgr >>> 24;
        int strength = (noise * Math.max(0, alpha - 5) * 7 + 1250) / 2500;
        return (alpha << 24)
            | (blend((abgr >>> 16) & 255, rgb & 255, strength) << 16)
            | (blend((abgr >>> 8) & 255, (rgb >>> 8) & 255, strength) << 8)
            | blend(abgr & 255, (rgb >>> 16) & 255, strength);
    }

    private static int blend(int base, int gel, int strength) {
        return (base * (255 - strength) + gel * strength + 127) / 255;
    }
}
