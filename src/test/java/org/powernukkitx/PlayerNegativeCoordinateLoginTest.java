package org.powernukkitx;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.level.Level;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

@ExtendWith(GameMockExtension.class)
class PlayerNegativeCoordinateLoginTest {

    @Test
    void aPlayerSavedJustBelowZeroJoinsTheChunkTheyStandIn(Server server, TestPlayer fixture, Level level) throws ReflectiveOperationException {
        FieldUtils.writeField(server, "actorUniqueIdManager", mock(ActorUniqueIdManager.class), true);
        Server.PlayerDataRecord data = (Server.PlayerDataRecord) MethodUtils.invokeMethod(server, true, "newPlayerData", UUID.randomUUID());
        data.nbt().putList("Pos", new ListTag<FloatTag>()
            .add(new FloatTag(-0.5f))
            .add(new FloatTag(100f))
            .add(new FloatTag(-0.5f)));
        doReturn(level).when(server).getLevelByName(level.getName());
        doReturn(data).when(server).getOfflinePlayerDataRecord(any(UUID.class), anyBoolean());
        TestPlayer player = new TestPlayer(fixture.getSession(), fixture.getPlayerInfo());

        player.processLogin();
        try {
            assertTrue(player.loggedIn);
            assertEquals(-0.5, player.x);
            assertEquals(-0.5, player.z);
            assertEquals(-1, player.chunk.getX());
            assertEquals(-1, player.chunk.getZ());
        } finally {
            player.chunk.removeEntity(player);
            level.removeEntity(player);
        }
    }
}
