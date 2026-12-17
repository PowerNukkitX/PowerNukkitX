package jmh;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.openjdk.jmh.annotations.*;
import org.powernukkitx.level.format.SubChunkLightData;
import org.powernukkitx.level.format.bitarray.BitArray;
import org.powernukkitx.level.format.bitarray.BitArrayVersion;
import org.powernukkitx.level.format.palette.Palette;

import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/**
 * Per-section costs of light nibble conversion, padded bit array access and palette word encoding.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 3)
@Fork(3)
public class ChunkSectionCodecBenchmark {

    private static final int SIZE = 4096;

    @Param({"V5", "V4"})
    public String version;

    private final byte[] expandedLight = new byte[SIZE];
    private final byte[] lightSource = new byte[SIZE];
    private SubChunkLightData light;
    private BitArray bitArray;
    private Palette<Integer> palette;
    private ByteBuf writeBuffer;
    private ByteBuf encodedPalette;
    private Palette<Integer> readTarget;

    @Setup
    public void setup() {
        SplittableRandom random = new SplittableRandom(42);
        for (int i = 0; i < SIZE; i++) lightSource[i] = (byte) random.nextInt(16);
        light = new SubChunkLightData();
        light.replaceBlockLightFrom(lightSource);

        BitArrayVersion bitArrayVersion = BitArrayVersion.valueOf(version);
        bitArray = bitArrayVersion.createArray(SIZE);
        int maxValue = bitArrayVersion.maxEntryValue;
        for (int i = 0; i < SIZE; i++) bitArray.set(i, random.nextInt(maxValue + 1));

        palette = new Palette<>(0, bitArrayVersion);
        for (int i = 0; i < SIZE; i++) palette.set(i, random.nextInt(maxValue));
        writeBuffer = Unpooled.directBuffer(16 * 1024);
        encodedPalette = Unpooled.directBuffer(16 * 1024);
        palette.writeToStorageRuntime(encodedPalette, value -> value, null);
        readTarget = new Palette<>(0);
    }

    @TearDown
    public void tearDown() {
        writeBuffer.release();
        encodedPalette.release();
    }

    @Benchmark
    public byte[] lightExpand() {
        light.copyBlockLightTo(expandedLight);
        return expandedLight;
    }

    @Benchmark
    public SubChunkLightData lightPack() {
        light.replaceBlockLightFrom(lightSource);
        return light;
    }

    @Benchmark
    public int bitArrayGetAll() {
        int sum = 0;
        for (int i = 0; i < SIZE; i++) sum += bitArray.get(i);
        return sum;
    }

    @Benchmark
    public BitArray bitArraySetAll() {
        for (int i = 0; i < SIZE; i++) bitArray.set(i, i & 15);
        return bitArray;
    }

    @Benchmark
    public ByteBuf paletteWrite() {
        writeBuffer.clear();
        palette.writeToStorageRuntime(writeBuffer, value -> value, null);
        return writeBuffer;
    }

    @Benchmark
    public Palette<Integer> paletteRead() {
        encodedPalette.readerIndex(0);
        readTarget.readFromStorageRuntime(encodedPalette, value -> value, null);
        return readTarget;
    }
}
