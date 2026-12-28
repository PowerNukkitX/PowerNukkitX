package org.powernukkitx.item;

import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ItemToNetworkTest {

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
    }

    @Test
    void anEmptySlotIsSentAsAir() {
        assertEquals(ItemData.AIR, Item.AIR.toNetwork());
        assertEquals(ItemData.AIR, Item.get(ItemID.DIAMOND, 0, 0).toNetwork());
    }

    @Test
    void anItemKeepsItsCount() {
        ItemData diamonds = Item.get(ItemID.DIAMOND, 0, 3).toNetwork();

        assertNotEquals(ItemData.AIR, diamonds);
        assertEquals(3, diamonds.getCount());
    }
}
