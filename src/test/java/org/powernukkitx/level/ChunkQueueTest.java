package org.powernukkitx.level;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkQueueTest {

    @Test
    void retainKeepsTheOrderOfTheRemainingChunks() {
        long[] chunks = new Random(42).longs(500, 0, 10_000).distinct().toArray();
        PlayerChunkManager.ChunkQueue queue = new PlayerChunkManager.ChunkQueue(16, Long::compare);
        for (long chunk : chunks) queue.enqueue(chunk);
        // Makes the queue remember its first element, which is then dropped
        assertEquals(LongStream.of(chunks).min().orElseThrow(), queue.firstLong());
        long smallest = queue.firstLong();

        queue.retain(chunk -> chunk != smallest && chunk % 3 != 0);

        long[] expected = LongStream.of(chunks).filter(chunk -> chunk != smallest && chunk % 3 != 0).sorted().toArray();
        long[] actual = new long[queue.size()];
        for (int i = 0; i < actual.length; i++) actual[i] = queue.dequeueLong();
        assertArrayEquals(expected, actual);
    }

    @Test
    void retainCanEmptyTheQueue() {
        PlayerChunkManager.ChunkQueue queue = new PlayerChunkManager.ChunkQueue(16, Long::compare);
        queue.retain(chunk -> false);
        queue.enqueue(1);

        queue.retain(chunk -> false);

        assertTrue(queue.isEmpty());
    }
}
