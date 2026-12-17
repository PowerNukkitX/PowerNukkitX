package org.powernukkitx.inventory;

import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerEnumName;
import org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotInfo;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.DestroyAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TakeAction;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.VirtualContainerCloseCause;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.VirtualContainerCloseKind;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerOpenPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.event.inventory.ItemStackRequestActionEvent;
import org.powernukkitx.event.inventory.VirtualInventoryOpenFailEvent;
import org.powernukkitx.inventory.request.NetworkMapping;
import org.powernukkitx.item.Item;
import org.powernukkitx.plugin.PluginManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class VirtualInventoryTest {

    private final List<BedrockPacket> sent = new ArrayList<>();
    private Player player;
    private PluginManager pluginManager;
    private VirtualContainerManager manager;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        player = mock(Player.class);
        Server server = mock(Server.class);
        pluginManager = mock(PluginManager.class);
        manager = new VirtualContainerManager(player);
        when(server.getPluginManager()).thenReturn(pluginManager);
        when(player.getServer()).thenReturn(server);
        when(player.getVirtualContainerManager()).thenReturn(manager);
        when(player.getWindowId(any())).thenReturn(7);
        doAnswer(call -> {
            sent.add(call.getArgument(0));
            return null;
        }).when(player).sendPacket(any());
        doAnswer(call -> {
            call.<Inventory>getArgument(0).close(player);
            return null;
        }).when(player).removeWindow(any());
    }

    @Test
    void acceptsOnlySizesTheClientCanShow() {
        assertEquals(1, new VirtualInventory(VirtualInventory.MIN_SIZE, "min").getSize());
        assertEquals(54, new VirtualInventory(VirtualInventory.MAX_SIZE, "max").getSize());
        assertThrows(IllegalArgumentException.class, () -> new VirtualInventory(0, "empty"));
        assertThrows(IllegalArgumentException.class, () -> new VirtualInventory(55, "huge"));
    }

    @Test
    void measuresTitleInBytes() {
        assertDoesNotThrow(() -> new VirtualInventory(9, "a".repeat(256)));
        assertThrows(IllegalArgumentException.class, () -> new VirtualInventory(9, "a".repeat(257)));
        assertThrows(IllegalArgumentException.class, () -> new VirtualInventory(9, "ş".repeat(129)));
    }

    @Test
    void openCarriesTheContents() {
        VirtualInventory inventory = new VirtualInventory(9, "menu");
        inventory.setItem(3, Item.get(Item.DIAMOND));
        inventory.open(player);

        assertEquals(1, sent.size());
        VirtualContainerOpenPacket packet = (VirtualContainerOpenPacket) sent.getFirst();
        assertEquals(7, packet.getWindowId());
        assertEquals(1, packet.getSessionId());
        assertEquals("menu", packet.getTitle());
        assertEquals(9, packet.getSlots().size());
        assertEquals(1, packet.getSlots().get(3).getCount());
    }

    @Test
    void userCloseIsConfirmedAndRemovesTheWindow() {
        VirtualInventory inventory = new VirtualInventory(9, "menu");
        inventory.open(player);
        clientCloses(1, VirtualContainerCloseCause.USER_CLOSED);

        assertEquals(2, sent.size(), "a client side close must not be answered with a close request");
        assertClose(sent.get(1), 1, VirtualContainerCloseKind.CONFIRMED);
        verify(player).removeWindow(inventory);
        verify(pluginManager, never()).callEvent(any(VirtualInventoryOpenFailEvent.class));
        assertTrue(inventory.getViewers().isEmpty());
        assertFalse(manager.isClosing());
    }

    @Test
    void failedOpenFiresTheEvent() {
        VirtualInventory inventory = new VirtualInventory(9, "menu");
        inventory.open(player);
        clientCloses(1, VirtualContainerCloseCause.USER_BUSY);

        verify(pluginManager).callEvent(argThat(event -> event instanceof VirtualInventoryOpenFailEvent fail
                && fail.getInventory() == inventory && fail.getReason() == VirtualInventoryOpenFailReason.PLAYER_BUSY));
        verify(player).removeWindow(inventory);
    }

    @Test
    void nextInventoryWaitsForTheCloseHandshake() {
        VirtualInventory first = new VirtualInventory(9, "first");
        VirtualInventory second = new VirtualInventory(9, "second");
        first.open(player);
        first.close(player);
        assertClose(sent.get(1), 1, VirtualContainerCloseKind.REQUEST);
        assertTrue(manager.isClosing());

        second.open(player);
        assertEquals(2, sent.size(), "nothing may open before the client answered");

        clientCloses(1, VirtualContainerCloseCause.SERVER_REQUESTED);
        assertClose(sent.get(2), 1, VirtualContainerCloseKind.CONFIRMED);
        VirtualContainerOpenPacket opened = (VirtualContainerOpenPacket) sent.get(3);
        assertEquals("second", opened.getTitle());
        assertEquals(2, opened.getSessionId());
        assertFalse(manager.isClosing());
    }

    @Test
    void queuedInventoryCanBeClosedBeforeItShows() {
        VirtualInventory first = new VirtualInventory(9, "first");
        VirtualInventory second = new VirtualInventory(9, "second");
        first.open(player);
        first.close(player);
        second.open(player);
        second.close(player);
        clientCloses(1, VirtualContainerCloseCause.SERVER_REQUESTED);

        assertEquals(3, sent.size());
        assertClose(sent.get(2), 1, VirtualContainerCloseKind.CONFIRMED);
    }

    @Test
    void staleSessionIsConfirmedWithoutTouchingTheCurrentOne() {
        new VirtualInventory(9, "menu").open(player);
        clientCloses(99, VirtualContainerCloseCause.USER_CLOSED);

        assertClose(sent.get(1), 99, VirtualContainerCloseKind.CONFIRMED);
        verify(player, never()).removeWindow(any());
    }

    @Test
    void networkMappingOnlyResolvesAnOpenVirtualInventory() {
        VirtualInventory inventory = new VirtualInventory(9, "menu");
        when(player.getTopWindow()).thenReturn(Optional.of(inventory));
        assertSame(inventory, NetworkMapping.getInventory(player, ContainerEnumName.VIRTUAL_CONTAINER, null));

        when(player.getTopWindow()).thenReturn(Optional.of(mock(Inventory.class)));
        assertThrows(IllegalArgumentException.class, () -> NetworkMapping.getInventory(player, ContainerEnumName.VIRTUAL_CONTAINER, null));
        when(player.getTopWindow()).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> NetworkMapping.getInventory(player, ContainerEnumName.VIRTUAL_CONTAINER, null));
    }

    @Test
    void handlersCanRefuseEveryWayOutOfASlot() {
        VirtualInventory inventory = new VirtualInventory(9, "menu");
        when(player.getTopWindow()).thenReturn(Optional.of(inventory));
        inventory.setDefaultItemHandler((inv, slot, oldItem, newItem, event) -> event.setCancelled());

        assertTrue(handle(inventory, new TakeAction(1, slot(0), slot(1))).isCancelled());
        assertTrue(handle(inventory, new DestroyAction(1, slot(0))).isCancelled());

        List<Integer> touched = new ArrayList<>();
        inventory.setDefaultItemHandler((inv, slot, oldItem, newItem, event) -> touched.add(slot));
        assertFalse(handle(inventory, new TakeAction(1, slot(2), slot(5))).isCancelled());
        assertEquals(List.of(2, 5), touched);
    }

    private ItemStackRequestActionEvent handle(VirtualInventory inventory, ItemStackRequestAction action) {
        ItemStackRequestActionEvent event = new ItemStackRequestActionEvent(player, action, null);
        inventory.handle(event);
        return event;
    }

    private static ItemStackRequestSlotInfo slot(int slot) {
        return new ItemStackRequestSlotInfo(ContainerEnumName.VIRTUAL_CONTAINER, slot, 0,
                new FullContainerName(ContainerEnumName.VIRTUAL_CONTAINER, null));
    }

    private void clientCloses(long sessionId, VirtualContainerCloseCause cause) {
        VirtualContainerClosePacket packet = new VirtualContainerClosePacket();
        packet.setSessionId(sessionId);
        packet.setKind(VirtualContainerCloseKind.CLOSED);
        packet.setCause(cause);
        manager.handleClose(packet);
    }

    private static void assertClose(BedrockPacket packet, long sessionId, VirtualContainerCloseKind kind) {
        VirtualContainerClosePacket close = assertInstanceOf(VirtualContainerClosePacket.class, packet);
        assertEquals(sessionId, close.getSessionId());
        assertEquals(kind, close.getKind());
    }
}
