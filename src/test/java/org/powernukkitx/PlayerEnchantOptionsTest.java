package org.powernukkitx;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemEnchantOption;
import org.junit.jupiter.api.Test;
import org.powernukkitx.item.enchantment.EnchantmentHelper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlayerEnchantOptionsTest {

    @Test
    void keepsOffersSeparateForEachPlayer() throws IllegalAccessException {
        Player first = player();
        Player second = player();
        ItemEnchantOption offer = new ItemEnchantOption(10, null, "test", 100001);
        first.setEnchantOptions(List.of(offer));

        assertSame(offer, first.getEnchantOption(100001).getOption());
        assertNull(second.getEnchantOption(100001));
        second.clearEnchantOptions();
        assertNotNull(first.getEnchantOption(100001));
    }

    @Test
    void replacesAndClearsPreviousOffers() throws IllegalAccessException {
        Player player = player();
        player.setEnchantOptions(List.of(new ItemEnchantOption(10, null, "old", 100001)));
        player.setEnchantOptions(List.of(new ItemEnchantOption(20, null, "new", 100002)));

        assertNull(player.getEnchantOption(100001));
        assertNotNull(player.getEnchantOption(100002));
        player.clearEnchantOptions();
        assertNull(player.getEnchantOption(100002));
    }

    @Test
    void assignsLapisCostsByOfferOrder() throws IllegalAccessException {
        Player player = player();
        player.setEnchantOptions(List.of(
                new ItemEnchantOption(5, null, "first", 100001),
                new ItemEnchantOption(15, null, "second", 100002),
                new ItemEnchantOption(30, null, "third", 100003)));

        assertEquals(0, player.getEnchantOption(100001).getEntry());
        assertEquals(1, player.getEnchantOption(100002).getEntry());
        assertEquals(2, player.getEnchantOption(100003).getEntry());
    }

    private Player player() throws IllegalAccessException {
        Player player = mock(Player.class);
        FieldUtils.writeDeclaredField(player, "enchantOptions",
                new Int2ObjectOpenHashMap<EnchantmentHelper.ItemEnchantOptionWithEntry>(), true);
        doCallRealMethod().when(player).setEnchantOptions(anyList());
        doCallRealMethod().when(player).getEnchantOption(anyInt());
        doCallRealMethod().when(player).clearEnchantOptions();
        return player;
    }
}
