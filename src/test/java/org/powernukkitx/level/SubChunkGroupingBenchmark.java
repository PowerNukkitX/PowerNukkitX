package org.powernukkitx.level;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.openjdk.jmh.annotations.*;
import org.powernukkitx.math.Vector3;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Compares the boxed grouping that Level#sendChangedBlocks used before with {@link SubChunkChanges}.
 * Run with {@code ./gradlew jmh -Pbenchmark=SubChunkGroupingBenchmark}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Threads(1)
@Fork(1)
public class SubChunkGroupingBenchmark {
    private static final int MIN_HEIGHT = -64;
    private static final int MAX_HEIGHT = 319;

    @Param({"8", "64", "512"})
    public int changedBlocks;

    private IntOpenHashSet hashes;

    @Setup
    public void setup() {
        Random random = new Random(42);
        hashes = new IntOpenHashSet();
        while (hashes.size() < changedBlocks) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            int y = MIN_HEIGHT + random.nextInt(MAX_HEIGHT - MIN_HEIGHT + 1);
            byte hi = (byte) (x + (z << 4));
            short lo = (short) (y + 64);
            hashes.add((hi & 0xFF) << 16 | lo);
        }
    }

    @Benchmark
    public void boxedHashMap(Blackhole blackhole) {
        Map<Integer, List<Integer>> bySubChunk = new HashMap<>();
        for (int blockHash : hashes) {
            // the old code allocated a Vector3 through Level#getBlockXYZ to read Y
            Vector3 position = new Vector3(blockHash >>> 16 & 0xF, Math.max(Math.min((short) blockHash - 64, MAX_HEIGHT), MIN_HEIGHT), blockHash >>> 20 & 0xF);
            int subChunkY = position.getFloorY() >> 4;
            bySubChunk.computeIfAbsent(subChunkY, ignored -> new ArrayList<>()).add(blockHash);
        }
        for (Map.Entry<Integer, List<Integer>> entry : bySubChunk.entrySet()) {
            blackhole.consume(entry.getKey());
            for (int blockHash : entry.getValue()) {
                blackhole.consume(blockHash);
            }
        }
    }

    @Benchmark
    public void primitive(Blackhole blackhole) {
        Int2ObjectOpenHashMap<IntArrayList> bySubChunk = SubChunkChanges.groupBySubChunk(hashes, MIN_HEIGHT, MAX_HEIGHT);
        for (Int2ObjectOpenHashMap.Entry<IntArrayList> entry : bySubChunk.int2ObjectEntrySet()) {
            blackhole.consume(entry.getIntKey());
            IntArrayList list = entry.getValue();
            for (int i = 0, size = list.size(); i < size; i++) {
                blackhole.consume(list.getInt(i));
            }
        }
    }
}
