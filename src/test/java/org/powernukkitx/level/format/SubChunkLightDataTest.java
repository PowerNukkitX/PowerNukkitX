package org.powernukkitx.level.format;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

/**
 * Verifies the expanded light copies agree with per-index reads and round-trip through packing.
 */
public class SubChunkLightDataTest {

    private static final int SIZE = 4096;

    @Test
    void blockLightRoundTripsAndMatchesPerIndexReads() {
        byte[] source = randomLight(1);
        SubChunkLightData light = new SubChunkLightData();
        light.replaceBlockLightFrom(source);

        for (int i = 0; i < SIZE; i++) {
            Assertions.assertEquals(source[i], light.getBlockLight(i), "index " + i);
        }

        byte[] expanded = new byte[SIZE];
        light.copyBlockLightTo(expanded);
        Assertions.assertArrayEquals(source, expanded);
    }

    @Test
    void skyLightRoundTripsAndMatchesPerIndexReads() {
        byte[] source = randomLight(2);
        SubChunkLightData light = new SubChunkLightData();
        light.replaceSkyLightFrom(source);

        for (int i = 0; i < SIZE; i++) {
            Assertions.assertEquals(source[i], light.getSkyLight(i), "index " + i);
        }

        byte[] expanded = new byte[SIZE];
        light.copySkyLightTo(expanded);
        Assertions.assertArrayEquals(source, expanded);
    }

    @Test
    void copyMatchesValuesWrittenPerIndex() {
        SubChunkLightData light = new SubChunkLightData();
        byte[] source = randomLight(3);
        for (int i = 0; i < SIZE; i++) light.setBlockLight(i, source[i]);

        byte[] expanded = new byte[SIZE];
        light.copyBlockLightTo(expanded);
        Assertions.assertArrayEquals(source, expanded);
    }

    private static byte[] randomLight(long seed) {
        SplittableRandom random = new SplittableRandom(seed);
        byte[] light = new byte[SIZE];
        for (int i = 0; i < SIZE; i++) light[i] = (byte) random.nextInt(16);
        light[0] = 15;
        light[1] = 0;
        light[SIZE - 1] = 15;
        return light;
    }
}
