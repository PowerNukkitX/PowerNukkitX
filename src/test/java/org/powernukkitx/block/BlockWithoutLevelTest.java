package org.powernukkitx.block;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.inventory.InventoryHolder;
import org.powernukkitx.level.Position;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Blocks and hoppers can be handled once more after their level was unloaded.
 */
class BlockWithoutLevelTest {

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
    }

    @Test
    void aBlockWithoutALevelCannotBeChanged() {
        assertFalse(new BlockStone().isBlockChangeAllowed());
    }

    @Test
    void aHopperWithoutALevelPullsNothing() {
        InventoryHolder holder = mock(InventoryHolder.class);
        doReturn(mock(Inventory.class)).when(holder).getInventory();
        BlockHopper.IHopper hopper = Position::new;

        assertFalse(hopper.pullItems(holder, new Position()));
    }
}
