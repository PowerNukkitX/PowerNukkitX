package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.MobArmorEquipmentPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerToggleArmorVisibilityRequestPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerFixture;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.TestEventHandler;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.event.player.PlayerToggleArmorVisibilityEvent;
import org.powernukkitx.inventory.HumanInventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.network.process.PlayerSessionHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class PlayerToggleArmorVisibilityRequestHandlerTest {

    private Player viewer;
    private TestPlayer player;
    private PlayerSessionHolder holder;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        ServerMockFixture.pluginManager.resetAll();
        player = spy(PlayerFixture.get());
        player.spawned = true;
        holder = mock(PlayerSessionHolder.class);
        doReturn(new PlayerHandle(player)).when(holder).getPlayerHandle();
        HumanInventory inventory = spy(new HumanInventory(player));
        doReturn(Item.get(ItemID.DIAMOND_HELMET)).when(inventory).getItem(HumanInventory.ARMORS_INDEX);
        viewer = mock(Player.class);
        doReturn(inventory).when(player).getInventory();
        doReturn(Map.of(1, viewer)).when(player).getViewers();
    }

    @AfterEach
    void cleanup() {
        player.setArmorHidden(false);
        ServerMockFixture.pluginManager.resetAll();
    }

    private void toggle(boolean hide) {
        PlayerToggleArmorVisibilityRequestPacket packet = new PlayerToggleArmorVisibilityRequestPacket();
        packet.setHideArmor(hide);
        new PlayerToggleArmorVisibilityRequestHandler().handle(packet, holder, ServerMockFixture.server);
    }

    private ItemData lastHelmetSeen(int packets) {
        ArgumentCaptor<MobArmorEquipmentPacket> sent = ArgumentCaptor.forClass(MobArmorEquipmentPacket.class);
        verify(viewer, times(packets)).sendPacket(sent.capture());
        return sent.getValue().getHead();
    }

    @Test
    void viewersStopAndStartSeeingTheArmor() {
        toggle(true);
        assertTrue(player.isArmorHidden());
        assertEquals(ItemData.AIR, lastHelmetSeen(1));

        toggle(false);
        assertFalse(player.isArmorHidden());
        assertNotEquals(ItemData.AIR, lastHelmetSeen(2));
    }

    @Test
    void cancelledRequestChangesNothing() {
        ServerMockFixture.pluginManager.registerTestEventHandler(List.of(new TestEventHandler<PlayerToggleArmorVisibilityEvent>() {
            @Override
            public void handle(PlayerToggleArmorVisibilityEvent event) {
                event.setCancelled();
            }
        }));

        toggle(true);

        assertFalse(player.isArmorHidden());
        verify(viewer, never()).sendPacket(any(MobArmorEquipmentPacket.class));
    }

    @Test
    void repeatedRequestIsIgnored() {
        toggle(false);

        assertEquals(0, ServerMockFixture.pluginManager.getCount(PlayerToggleArmorVisibilityEvent.class));
    }
}
