package org.powernukkitx.level;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.GameMockExtension;
import org.powernukkitx.level.format.IChunk;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(GameMockExtension.class)
class ChunkInitLockTest {

    @Test
    void getChunkAsyncDoesNotWaitForAChunkBeingInitialised(Level level) throws Exception {
        int chunkX = 4093, chunkZ = -4093;
        IChunk chunk = level.getProvider().getChunk(chunkX, chunkZ, true);
        assertFalse(chunk.isInitiated(), "the provider loads a chunk without initialising it");

        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread initialiser = new Thread(() -> {
            synchronized (chunk) {
                held.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "chunk-initialiser");
        initialiser.setDaemon(true);
        initialiser.start();
        assertTrue(held.await(5, TimeUnit.SECONDS));

        try {
            CompletableFuture<IChunk> future = assertTimeoutPreemptively(Duration.ofSeconds(2),
                () -> level.getChunkAsync(chunkX, chunkZ));
            assertFalse(future.isDone(), "the chunk cannot be initialised while its lock is held");

            release.countDown();
            IChunk loaded = future.get(10, TimeUnit.SECONDS);
            assertSame(chunk, loaded);
            assertTrue(loaded.isInitiated());
        } finally {
            release.countDown();
            initialiser.join(5000);
        }
    }
}
