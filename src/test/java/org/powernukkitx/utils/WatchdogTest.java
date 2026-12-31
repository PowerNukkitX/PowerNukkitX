package org.powernukkitx.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.Server;
import org.powernukkitx.network.Network;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WatchdogTest {
    // Long enough for the watchdog to be stopped before it would end the test JVM
    private static final long TIMEOUT_MILLIS = 60_000L;

    private final CompletableFuture<Thread> shutdown = new CompletableFuture<>();
    private Server server;
    private Watchdog watchdog;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
        when(server.getNetwork()).thenReturn(mock(Network.class));
        when(server.getPrimaryThread()).thenReturn(Thread.currentThread());
        doAnswer(_ -> shutdown.complete(Thread.currentThread())).when(server).forceShutdown();
        watchdog = new Watchdog(server, TIMEOUT_MILLIS);
    }

    @AfterEach
    void stopWatchdog() throws InterruptedException {
        watchdog.kill();
        watchdog.join(5000);
    }

    @Test
    void shutsAFrozenServerDownFromAnotherThread() throws Exception {
        start(-1L, 2 * TIMEOUT_MILLIS);

        assertNotSame(watchdog, shutdown.get(10, TimeUnit.SECONDS));
    }

    @Test
    void givesABusyServerMoreTime() {
        start(System.currentTimeMillis(), 2 * TIMEOUT_MILLIS);

        verify(server, after(1000).never()).forceShutdown();
    }

    @Test
    void shutsDownAServerWhoseBusyOperationNeverFinishes() throws Exception {
        start(System.currentTimeMillis(), 6 * TIMEOUT_MILLIS);

        assertNotSame(watchdog, shutdown.get(10, TimeUnit.SECONDS));
    }

    private void start(long busyingTime, long frozenForMillis) {
        when(server.getBusyingTime()).thenReturn(busyingTime);
        when(server.getNextTick()).thenReturn(System.currentTimeMillis() - frozenForMillis);
        watchdog.start();
    }
}
