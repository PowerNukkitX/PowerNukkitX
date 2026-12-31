package org.powernukkitx.level;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.GameMockExtension;
import org.powernukkitx.TestPlayer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

@ExtendWith(GameMockExtension.class)
class LevelGarbageCollectionTest {

    @Test
    void aPlayerInAnUnloadedChunkStaysInTheLevel(TestPlayer player, Level level) {
        double x = player.x, z = player.z;
        player.x = 160_000;
        player.z = -160_000;
        level.addEntity(player);
        try {
            assertFalse(level.isChunkLoaded(player.getChunkX(), player.getChunkZ()));

            level.doLevelGarbageCollection(true);

            assertSame(player, level.getEntity(player.runtimeId()));
            assertSame(player, level.getPlayers().get(player.runtimeId()));
        } finally {
            level.removeEntity(player);
            player.x = x;
            player.z = z;
        }
    }
}
