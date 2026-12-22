package org.powernukkitx.item;

import org.junit.jupiter.api.Test;
import org.powernukkitx.PlayerFixture;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ItemFilledMapTest {

    @Test
    void usingAMapWithoutItsDataDoesNothing() {
        TestPlayer player = PlayerFixture.get();

        assertFalse(new ItemFilledMap().onClickAir(player, new Vector3(0, 0, 1)));
    }

    @Test
    void usingAMapOfAnUnknownLevelDoesNothing() {
        TestPlayer player = PlayerFixture.get();
        ItemFilledMap map = new ItemFilledMap();
        map.setNbt(new CompoundTag().putInt("map_level", Integer.MAX_VALUE));

        assertFalse(map.onClickAir(player, new Vector3(0, 0, 1)));
    }
}
