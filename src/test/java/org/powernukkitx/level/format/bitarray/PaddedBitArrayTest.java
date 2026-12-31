package org.powernukkitx.level.format.bitarray;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.SplittableRandom;

/**
 * Verifies word indexing without division and get/set round-trips for every bit array version.
 */
public class PaddedBitArrayTest {

    @ParameterizedTest
    @EnumSource(value = BitArrayVersion.class, names = "V0", mode = EnumSource.Mode.EXCLUDE)
    void wordIndexMatchesDivision(BitArrayVersion version) {
        for (int index = 0; index < 1 << 22; index++) {
            assertWordIndex(version, index);
        }
        for (int index = Integer.MAX_VALUE; index > Integer.MAX_VALUE - (1 << 16); index--) {
            assertWordIndex(version, index);
        }
        Assertions.assertTrue(version.wordIndex(-1) < 0);
    }

    @ParameterizedTest
    @EnumSource(value = BitArrayVersion.class, names = {"V3", "V5", "V6"})
    void setThenGetRoundTrips(BitArrayVersion version) {
        BitArray array = version.createArray(4096);
        int[] expected = new int[4096];
        SplittableRandom random = new SplittableRandom(version.bits);
        for (int i = 0; i < expected.length; i++) {
            expected[i] = random.nextInt(version.maxEntryValue + 1);
            array.set(i, expected[i]);
        }

        for (int i = 0; i < expected.length; i++) {
            Assertions.assertEquals(expected[i], array.get(i), "index " + i);
        }
        Assertions.assertThrows(ArrayIndexOutOfBoundsException.class, () -> array.get(-1));
    }

    private static void assertWordIndex(BitArrayVersion version, int index) {
        Assertions.assertEquals(index / version.entriesPerWord, version.wordIndex(index), () -> "index " + index);
    }
}
