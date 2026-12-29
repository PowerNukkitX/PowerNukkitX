package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.InventorySlotPacket;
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
import org.powernukkitx.block.BlockID;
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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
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
    private HumanInventory inventory;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        ServerMockFixture.pluginManager.resetAll();
        player = spy(PlayerFixture.get());
        player.spawned = true;
        holder = mock(PlayerSessionHolder.class);
        // A handle per request, so its rate limiter does not drop a second toggle sent right away
        doAnswer(invocation -> new PlayerHandle(player)).when(holder).getPlayerHandle();
        inventory = spy(new HumanInventory(player));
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
    void singleSlotUpdateKeepsHiddenArmorHidden() {
        player.setArmorHidden(true);

        inventory.sendArmorSlot(0, new Player[]{viewer, player});

        assertEquals(ItemData.AIR, lastHelmetSeen(2));
        // The owner still gets the real item
        ArgumentCaptor<InventorySlotPacket> slot = ArgumentCaptor.forClass(InventorySlotPacket.class);
        verify(player).sendPacket(slot.capture());
        assertNotEquals(ItemData.AIR, slot.getValue().getItem());
    }

    @Test
    void elytraHeadsAndPumpkinsStayVisible() {
        doReturn(Item.get(ItemID.ELYTRA)).when(inventory).getItem(HumanInventory.ARMORS_INDEX + 1);
        for (String helmet : List.of(BlockID.CARVED_PUMPKIN, BlockID.ZOMBIE_HEAD)) {
            doReturn(Item.get(helmet)).when(inventory).getItem(HumanInventory.ARMORS_INDEX);
            clearInvocations(viewer);

            player.setArmorHidden(true);

            ArgumentCaptor<MobArmorEquipmentPacket> sent = ArgumentCaptor.forClass(MobArmorEquipmentPacket.class);
            verify(viewer).sendPacket(sent.capture());
            assertNotEquals(ItemData.AIR, sent.getValue().getHead(), helmet);
            assertNotEquals(ItemData.AIR, sent.getValue().getTorso());
            player.setArmorHidden(false);
        }
    }

    @Test
    void settingWithoutInventoryOnlyStoresTheChoice() {
        doReturn(null).when(player).getInventory();

        player.setArmorHidden(true);

        assertTrue(player.isArmorHidden());
    }

    @Test
    void playerClosedByAListenerIsLeftAlone() {
        ServerMockFixture.pluginManager.registerTestEventHandler(List.of(new TestEventHandler<PlayerToggleArmorVisibilityEvent>() {
            @Override
            public void handle(PlayerToggleArmorVisibilityEvent event) {
                player.spawned = false;
            }
        }));

        toggle(true);

        assertFalse(player.isArmorHidden());
    }

    @Test
    void requestsOverTheRateLimitAreDropped() {
        PlayerHandle handle = new PlayerHandle(player);
        doReturn(handle).when(holder).getPlayerHandle();
        while (handle.packetRateLimiter.tryWorldInteraction()) {
            // use up the budget
        }

        toggle(true);

        assertEquals(0, ServerMockFixture.pluginManager.getCount(PlayerToggleArmorVisibilityEvent.class));
    }

    @Test
    void repeatedRequestIsIgnored() {
        toggle(false);

        assertEquals(0, ServerMockFixture.pluginManager.getCount(PlayerToggleArmorVisibilityEvent.class));
    }
}
