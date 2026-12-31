package org.powernukkitx.console;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.powernukkitx.Server;
import org.powernukkitx.command.ConsoleCommandSender;
import org.powernukkitx.plugin.InternalPlugin;
import org.powernukkitx.plugin.PluginManager;
import org.powernukkitx.scheduler.ServerScheduler;

class NukkitConsoleTest {

    private Server server;
    private ServerScheduler scheduler;
    private ConsoleCommandSender sender;
    private NukkitConsole console;

    @BeforeEach
    void setUp() {
        server = Mockito.mock(Server.class);
        scheduler = Mockito.mock(ServerScheduler.class);
        sender = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        Mockito.when(server.getConsoleSender()).thenReturn(sender);
        Mockito.when(server.getPluginManager()).thenReturn(Mockito.mock(PluginManager.class));
        Mockito.when(server.isRunning()).thenReturn(true);
        console = new NukkitConsole(server);
    }

    private void runScheduledTasks(int expected) {
        ArgumentCaptor<Runnable> tasks = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(scheduler, Mockito.times(expected)).scheduleTask(Mockito.eq(InternalPlugin.INSTANCE), tasks.capture());
        tasks.getAllValues().forEach(Runnable::run);
    }

    @Test
    void commandsTypedDuringStartupRunOnceExecutionIsEnabled() {
        console.runCommand("first");
        console.runCommand("second");
        Mockito.verifyNoInteractions(scheduler);

        console.setExecutingCommands(true);
        runScheduledTasks(2);

        InOrder order = Mockito.inOrder(server);
        order.verify(server).executeCommand(sender, "first");
        order.verify(server).executeCommand(sender, "second");
    }

    @Test
    void failingQueuedCommandDoesNotStopTheOthers() {
        Mockito.when(scheduler.scheduleTask(Mockito.eq(InternalPlugin.INSTANCE), Mockito.any(Runnable.class)))
            .thenThrow(new IllegalStateException("plugin disabled"))
            .thenReturn(null);
        console.runCommand("broken");
        console.runCommand("fine");

        Assertions.assertDoesNotThrow(() -> console.setExecutingCommands(true));
        Mockito.verify(scheduler, Mockito.times(2)).scheduleTask(Mockito.eq(InternalPlugin.INSTANCE), Mockito.any(Runnable.class));
    }

    @Test
    void queuedCommandsRunOnlyOnce() {
        console.runCommand("once");
        console.setExecutingCommands(true);
        console.setExecutingCommands(true);

        runScheduledTasks(1);
        Mockito.verify(server, Mockito.times(1)).executeCommand(sender, "once");
    }

    @Test
    void commandsRunDirectlyWhileExecutionIsEnabled() {
        console.setExecutingCommands(true);
        console.runCommand("live");

        runScheduledTasks(1);
        Mockito.verify(server).executeCommand(sender, "live");
        Assertions.assertTrue(console.isExecutingCommands());
    }

    @Test
    void interruptAfterShutdownDoesNotStopTheServerAgain() {
        Mockito.when(server.isRunning()).thenReturn(false);
        console.shutdown();
        Mockito.verify(server, Mockito.never()).shutdown();
    }

    @Test
    void interruptWhileRunningStopsTheServer() {
        console.shutdown();
        Mockito.verify(server).shutdown();
    }
}
