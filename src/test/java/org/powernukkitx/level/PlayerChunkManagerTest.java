package org.powernukkitx.level;

import org.junit.jupiter.api.Test;
import org.powernukkitx.Player;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class PlayerChunkManagerTest {

    private static PlayerChunkManager newManager() {
        Player player = mock(Player.class);
        doReturn(8).when(player).getViewDistance();
        return new PlayerChunkManager(player);
    }

    @Test
    void lookingUpASentChunkDoesNotWaitForTheManager() throws InterruptedException {
        PlayerChunkManager manager = newManager();
        long sent = Level.chunkHash(3, -4);
        manager.getUsedChunks().add(sent);

        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread ticking = new Thread(() -> {
            synchronized (manager) {
                held.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        ticking.setDaemon(true);
        ticking.start();
        assertTrue(held.await(5, TimeUnit.SECONDS));

        try {
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
                assertTrue(manager.isSentChunk(sent));
                assertFalse(manager.isSentChunk(Level.chunkHash(0, 0)));
            });
        } finally {
            release.countDown();
            ticking.join(5000);
        }
    }
}
