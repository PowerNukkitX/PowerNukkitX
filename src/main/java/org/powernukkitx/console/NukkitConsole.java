package org.powernukkitx.console;

import org.powernukkitx.Server;
import org.powernukkitx.event.server.ServerCommandEvent;
import org.powernukkitx.plugin.InternalPlugin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.minecrell.terminalconsole.SimpleTerminalConsole;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

@Slf4j
@RequiredArgsConstructor
public class NukkitConsole extends SimpleTerminalConsole {
    private final Server server;
    private final BlockingQueue<String> consoleQueue = new LinkedBlockingQueue<>();
    /**
     * Guarded by {@link #consoleQueue}, so a line read while command execution is switched on cannot be
     * queued after the queue was drained and then sit there forever.
     */
    private boolean executingCommands = false;

    @Override
    protected boolean isRunning() {
        return server.isRunning();
    }

    @Override
    protected void runCommand(String command) {
        synchronized (consoleQueue) {
            if (!executingCommands) {
                consoleQueue.add(command);
                return;
            }
        }
        dispatchCommand(command);
    }

    private void dispatchCommand(String command) {
        ServerCommandEvent event = new ServerCommandEvent(server.getConsoleSender(), command);
        if (server.getPluginManager() != null) {
            server.getPluginManager().callEvent(event);
        }
        if (!event.isCancelled()) {
            server.getScheduler().scheduleTask(InternalPlugin.INSTANCE, () -> server.executeCommand(event.getSender(), event.getCommand()));
        }
    }

    public String readLine() {
        try {
            return consoleQueue.take();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    protected void shutdown() {
        // The console thread is interrupted while the server stops, which JLine reports like a Ctrl+C
        if (server.isRunning()) {
            server.shutdown();
        }
    }

    @Override
    protected LineReader buildReader(LineReaderBuilder builder) {
        builder.completer(new NukkitConsoleCompleter(server));
        builder.appName("PowerNukkitX");
        builder.option(LineReader.Option.HISTORY_BEEP, false);
        builder.option(LineReader.Option.HISTORY_IGNORE_DUPS, true);
        builder.option(LineReader.Option.HISTORY_IGNORE_SPACE, true);
        return super.buildReader(builder);
    }

    public boolean isExecutingCommands() {
        synchronized (consoleQueue) {
            return executingCommands;
        }
    }

    /**
     * Switches between executing console input as commands and queueing it for {@link #readLine()}.
     * <p>
     * When execution is switched on, every line still queued - typically commands typed while the
     * server was starting - is dispatched in the order it was typed instead of being dropped.
     * Dispatched commands run on the main thread, see {@link #runCommand(String)}.
     *
     * @param executingCommands {@code true} to execute console input as commands
     */
    public void setExecutingCommands(boolean executingCommands) {
        synchronized (consoleQueue) {
            if (this.executingCommands == executingCommands) {
                return;
            }
            if (executingCommands) {
                // Still holding the lock, so a line typed now waits in runCommand and cannot overtake the backlog
                String command;
                while ((command = consoleQueue.poll()) != null) {
                    try {
                        dispatchCommand(command);
                    } catch (Exception e) {
                        log.error("Failed to run queued console command {}", command, e);
                    }
                }
            }
            this.executingCommands = executingCommands;
        }
    }
}
