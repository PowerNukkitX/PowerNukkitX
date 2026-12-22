package org.powernukkitx.level;

import it.unimi.dsi.fastutil.longs.LongArrayPriorityQueue;
import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.concurrent.TimeUnit;

/**
 * Pruning the chunk queue of a player who moved by half a view distance, the way it was done before
 * ({@code drainAndRefill}) and with {@code ChunkQueue#retain}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Threads(1)
@Fork(1)
public class ChunkQueuePruneBenchmark {

    @Param({"8", "16", "32"})
    private int viewDistance;

    private long[] queued;
    private LongOpenHashSet inRadius;
    private final LongOpenHashSet scratch = new LongOpenHashSet();
    private final LongComparator byDistance = (a, b) -> Long.compare(squaredDistance(a), squaredDistance(b));

    private static long squaredDistance(long hash) {
        long x = Level.getHashX(hash), z = Level.getHashZ(hash);
        return x * x + z * z;
    }

    @Setup
    public void setup() {
        LongOpenHashSet around = square(0);
        queued = around.toLongArray();
        inRadius = square(viewDistance / 2);
    }

    private LongOpenHashSet square(int offset) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (int x = -viewDistance; x <= viewDistance; x++) {
            for (int z = -viewDistance; z <= viewDistance; z++) {
                chunks.add(Level.chunkHash(x + offset, z));
            }
        }
        return chunks;
    }

    @Benchmark
    public int drainAndRefill() {
        LongArrayPriorityQueue queue = new LongArrayPriorityQueue(queued.length, byDistance);
        for (long chunk : queued) queue.enqueue(chunk);
        scratch.clear();
        while (!queue.isEmpty()) {
            long chunk = queue.dequeueLong();
            if (inRadius.contains(chunk)) scratch.add(chunk);
        }
        scratch.forEach(queue::enqueue);
        return queue.size();
    }

    @Benchmark
    public int retain() {
        PlayerChunkManager.ChunkQueue queue = new PlayerChunkManager.ChunkQueue(queued.length, byDistance);
        for (long chunk : queued) queue.enqueue(chunk);
        queue.retain(inRadius::contains);
        return queue.size();
    }

    public static void main(String[] args) throws RunnerException {
        new Runner(new OptionsBuilder().include(ChunkQueuePruneBenchmark.class.getSimpleName()).build()).run();
    }
}
