package org.powernukkitx.network.process.handler;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.cloudburstmc.protocol.bedrock.packet.InteractPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.GameMockExtension;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.event.inventory.InventoryCloseEvent;
import org.powernukkitx.inventory.CraftingGridInventory;
import org.powernukkitx.inventory.HumanInventory;
import org.powernukkitx.inventory.PlayerCursorInventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.network.process.PlayerSessionHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

@ExtendWith(GameMockExtension.class)
class InteractHandlerInventoryTest {
    private TestPlayer player;
    private Level level;

    @BeforeEach
    void setUp(TestPlayer fixture, Level level) throws IllegalAccessException {
        this.level = level;
        player = new TestPlayer(fixture.getSession(), fixture.getPlayerInfo());
        player.setLevel(level);
        player.temporalVector = new Vector3();
        FieldUtils.writeField(player, "inventory", new HumanInventory(player), true);
        FieldUtils.writeField(player, "craftingGridInventory", new CraftingGridInventory(player), true);
        FieldUtils.writeField(player, "playerCursorInventory", new PlayerCursorInventory(player), true);
        player.spawned = true;
        level.addEntity(player);
    }

    @AfterEach
    void tearDown() {
        level.removeEntity(player);
    }

    @Test
    void anInventoryStuckOpenIsClosedThenOpensAgain() {
        openInventory();
        assertTrue(player.isInventoryOpen());
        player.getCursorInventory().setItem(0, Item.get(ItemID.DIAMOND, 0, 3));
        ServerMockFixture.pluginManager.resetCount(InventoryCloseEvent.class);

        openInventory();

        assertFalse(player.isInventoryOpen());
        assertEquals(Integer.MIN_VALUE, player.getInventoryWindowId());
        assertEquals(1, ServerMockFixture.pluginManager.getCount(InventoryCloseEvent.class));
        assertTrue(player.getCursorInventory().getItem(0).isNull());
        assertEquals(3, player.getInventory().getItem(0).getCount());

        openInventory();

        assertTrue(player.isInventoryOpen());
    }

    private void openInventory() {
        PlayerSessionHolder holder = mock(PlayerSessionHolder.class);
        doReturn(player).when(holder).getPlayer();
        doReturn(new PlayerHandle(player)).when(holder).getPlayerHandle();
        InteractPacket packet = new InteractPacket();
        packet.setAction(InteractPacket.Action.OPEN_INVENTORY);
        packet.setTargetRuntimeID(player.runtimeId());

        new InteractHandler().handle(packet, holder, ServerMockFixture.server);
    }
}
