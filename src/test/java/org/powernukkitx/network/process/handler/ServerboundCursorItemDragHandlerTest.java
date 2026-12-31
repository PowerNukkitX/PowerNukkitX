package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.data.payload.inventory.CursorItemDragState;
import org.cloudburstmc.protocol.bedrock.packet.ServerboundCursorItemDragPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.PlayerFixture;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.TestEventHandler;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.event.player.PlayerCursorItemDragEvent;
import org.powernukkitx.network.process.PacketHandlerRegistry;
import org.powernukkitx.network.process.PlayerSessionHolder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class ServerboundCursorItemDragHandlerTest {

    private TestPlayer player;
    private PlayerSessionHolder holder;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        ServerMockFixture.pluginManager.resetAll();
        player = PlayerFixture.get();
        player.spawned = true;
        holder = mock(PlayerSessionHolder.class);
        doReturn(new PlayerHandle(player)).when(holder).getPlayerHandle();
    }

    @AfterEach
    void cleanup() {
        ServerMockFixture.pluginManager.resetAll();
    }

    @SuppressWarnings("unchecked")
    private void send(CursorItemDragState state) {
        ServerboundCursorItemDragPacket packet = new ServerboundCursorItemDragPacket();
        packet.setState(state);
        PacketHandlerRegistry.getPacketHandler(ServerboundCursorItemDragPacket.class).handle(packet, holder, ServerMockFixture.server);
    }

    @Test
    void reportsStartAndStop() {
        List<CursorItemDragState> states = new ArrayList<>();
        ServerMockFixture.pluginManager.registerTestEventHandler(List.of(new TestEventHandler<PlayerCursorItemDragEvent>() {
            @Override
            public void handle(PlayerCursorItemDragEvent event) {
                states.add(event.getState());
            }
        }));

        send(CursorItemDragState.START);
        send(CursorItemDragState.STOP);

        assertEquals(List.of(CursorItemDragState.START, CursorItemDragState.STOP), states);
    }

    @Test
    void ignoresPlayersWhoHaveNotSpawned() {
        player.spawned = false;
        send(CursorItemDragState.START);

        assertEquals(0, ServerMockFixture.pluginManager.getCount(PlayerCursorItemDragEvent.class));
    }
}
