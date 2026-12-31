package org.powernukkitx.level.format.palette;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.powernukkitx.level.format.bitarray.BitArrayVersion;

import java.util.SplittableRandom;

/**
 * Verifies bulk palette word encoding matches per-int little-endian encoding on every buffer kind.
 */
public class PaletteWordsTest {

    @ParameterizedTest
    @ValueSource(strings = {"heap", "direct", "composite"})
    void wordsAreLittleEndianAndRoundTrip(String kind) {
        Palette<Integer> palette = new Palette<>(0, BitArrayVersion.V5);
        SplittableRandom random = new SplittableRandom(7);
        for (int i = 0; i < 4096; i++) palette.set(i, random.nextInt(20));

        ByteBuf buffer = buffer(kind);
        buffer.writeByte(0x55);
        palette.writeToStorageRuntime(buffer, Integer::intValue, null);

        Assertions.assertEquals(0x55, buffer.readUnsignedByte());
        buffer.markReaderIndex();
        buffer.readUnsignedByte();
        int[] words = palette.bitArray.words();
        for (int i = 0; i < words.length; i++) {
            Assertions.assertEquals(words[i], buffer.readIntLE(), "word " + i);
        }
        buffer.resetReaderIndex();

        Palette<Integer> read = new Palette<>(0);
        read.readFromStorageRuntime(buffer, value -> value, null);
        Assertions.assertEquals(0, buffer.readableBytes());
        for (int i = 0; i < 4096; i++) {
            Assertions.assertEquals(palette.get(i), read.get(i), "index " + i);
        }
        buffer.release();
    }

    private static ByteBuf buffer(String kind) {
        return switch (kind) {
            case "heap" -> Unpooled.buffer(16);
            case "direct" -> Unpooled.directBuffer(16);
            case "composite" -> {
                CompositeByteBuf composite = Unpooled.compositeBuffer();
                composite.addComponent(true, Unpooled.buffer(1024).writerIndex(1024));
                composite.addComponent(true, Unpooled.directBuffer(1024).writerIndex(1024));
                composite.writerIndex(0);
                yield composite;
            }
            default -> throw new IllegalArgumentException(kind);
        };
    }
}
