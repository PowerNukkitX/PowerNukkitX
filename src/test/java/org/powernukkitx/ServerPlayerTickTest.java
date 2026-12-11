package org.powernukkitx;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.powernukkitx.config.ServerSettings;
import org.powernukkitx.config.category.LevelSettings;
import org.powernukkitx.level.Level;

import java.net.InetSocketAddress;
import java.util.Map;

import static org.mockito.Mockito.*;

class ServerPlayerTickTest {

    private Server server(Player player, boolean threaded, boolean alwaysTickPlayers) throws Exception {
        Server server = mock(Server.class);
        ServerSettings settings = mock(ServerSettings.class);
        LevelSettings levels = mock(LevelSettings.class);
        when(server.getSettings()).thenReturn(settings);
        when(settings.levelSettings()).thenReturn(levels);
        when(levels.alwaysTickPlayers()).thenReturn(alwaysTickPlayers);
        when(levels.baseTickRate()).thenReturn(1);
        FieldUtils.writeDeclaredField(server, "players", Map.of(new InetSocketAddress("127.0.0.1", 19132), player), true);
        FieldUtils.writeDeclaredField(server, "levelThreadMode", threaded, true);
        FieldUtils.writeDeclaredField(server, "levelArray", new Level[0], true);
        return server;
    }

    private void tick(Server server, int tick) throws Exception {
        var method = Server.class.getDeclaredMethod("checkTickUpdates", int.class);
        method.setAccessible(true);
        method.invoke(server, tick);
    }

    @ParameterizedTest
    @CsvSource({"false,false,0", "false,true,1", "true,false,0", "true,true,0"})
    void mainLoopTicksPlayersOnlyWhenItOwnsTheirUpdates(boolean threaded, boolean alwaysTickPlayers, int updates) throws Exception {
        Player player = mock(Player.class);
        player.spawned = true;
        Server server = server(player, threaded, alwaysTickPlayers);
        tick(server, 1000);
        tick(server, 1001);
        verify(player, times(updates)).onUpdate(1000);
        verify(player, times(updates)).onUpdate(1001);
        verify(player, never()).checkNetwork();
    }

    @Test
    void threadedModeStillProcessesNetworkBeforeSpawn() throws Exception {
        Player player = mock(Player.class);
        player.spawned = false;
        Server server = server(player, true, true);
        tick(server, 1000);
        verify(player).checkNetwork();
        verify(player, never()).onUpdate(anyInt());
    }
}
