package org.powernukkitx;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.level.Location;

import java.time.Duration;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(GameMockExtension.class)
class PlayerMovementQueueTest {

    @Test
    void pollingWhileAnotherThreadClearsNeverHangs(TestPlayer player) {
        Queue<Location> queue = player.clientMovements;
        Location movement = new Location(1, 2, 3);
        AtomicBoolean stop = new AtomicBoolean();
        startDaemon(() -> queue.offer(movement), stop);
        startDaemon(queue::clear, stop);
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
                long end = System.nanoTime() + Duration.ofSeconds(2).toNanos();
                long polled = 0;
                while (System.nanoTime() < end) {
                    Location next;
                    while ((next = queue.poll()) != null) {
                        assertSame(movement, next);
                        polled++;
                    }
                }
                assertTrue(polled > 0);
            });
        } finally {
            stop.set(true);
        }
    }

    private static void startDaemon(Runnable action, AtomicBoolean stop) {
        Thread thread = new Thread(() -> {
            while (!stop.get()) {
                action.run();
            }
        });
        thread.setDaemon(true);
        thread.start();
    }
}
