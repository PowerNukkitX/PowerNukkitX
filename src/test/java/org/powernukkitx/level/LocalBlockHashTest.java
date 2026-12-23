package org.powernukkitx.level;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.powernukkitx.math.Vector3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class LocalBlockHashTest {
    @ParameterizedTest
    @ValueSource(ints = {-512, -256, -65, -64, 0, 511})
    void preservesLocalCoordinatesAndLayerInMaxDimensions(int y) {
        Level level = mock(Level.class);
        doReturn(DimensionData.max("pnx:max", Level.DIMENSION_MIN_CUSTOM)).when(level).getDimensionData();
        doCallRealMethod().when(level).ensureY(anyInt());

        int x = -30;
        int z = 37;
        long chunk = Level.chunkHash(x >> 4, z >> 4);
        int hash = Level.localBlockHash(x, y, z, level);
        int layeredHash = Level.localBlockHash(x, y, z, 1, level);

        assertEquals(y, (short) hash);
        assertEquals(y, (short) layeredHash);
        assertEquals(new Vector3(x, y, z), Level.getBlockXYZ(chunk, hash, level));
        assertEquals(new Vector3(x, y, z), Level.getBlockXYZ(chunk, layeredHash, level));
        assertEquals(hash, Level.localBlockHash(x, y, z, 0, level));
        assertEquals(1, layeredHash >>> 24);
        assertNotEquals(hash, Level.localBlockHash((x + 1), y, z, level));
        assertNotEquals(hash, Level.localBlockHash(x, y, z + 1, level));
        assertNotEquals(layeredHash, Level.localBlockHash(x + 1, y, z, 1, level));
        assertNotEquals(layeredHash, Level.localBlockHash(x, y, z + 1, 1, level));
    }
}
