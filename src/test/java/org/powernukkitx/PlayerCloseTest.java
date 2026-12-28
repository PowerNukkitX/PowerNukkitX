package org.powernukkitx;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.event.entity.EntityDespawnEvent;
import org.powernukkitx.inventory.HumanInventory;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.Vector3;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

@ExtendWith(GameMockExtension.class)
class PlayerCloseTest {
    private TestPlayer player;
    private Level level;
    private IChunk chunk;

    @BeforeEach
    void setUp(TestPlayer fixture, Level level) throws IllegalAccessException {
        this.level = level;
        this.chunk = level.getChunk(0, 0, true);
        player = spy(new TestPlayer(fixture.getSession(), fixture.getPlayerInfo()));
        player.setLevel(level);
        player.temporalVector = new Vector3();
        FieldUtils.writeField(player, "inventory", new HumanInventory(player), true);
        player.chunk = chunk;
        chunk.addEntity(player);
        level.addEntity(player);
    }

    @AfterEach
    void tearDown() {
        TestPluginManager.handlers.remove(EntityDespawnEvent.class);
        chunk.removeEntity(player);
        level.removeEntity(player);
    }

    @Test
    void aFailingStepDoesNotKeepThePlayerOnTheServer() {
        doThrow(new IllegalStateException("inventory")).when(player).resetInventory();
        doThrow(new IllegalStateException("chunks")).when(player).unloadAllUsedChunk();

        closeAndCheckThePlayerIsGone();
    }

    @Test
    void aCancelledDespawnDoesNotKeepThePlayerInTheLevel() {
        onDespawn(EntityDespawnEvent::setCancelled);

        closeAndCheckThePlayerIsGone();
    }

    @Test
    void aFailingDespawnDoesNotKeepThePlayerInTheLevel() {
        onDespawn(_ -> {
            throw new IllegalStateException("despawn");
        });

        closeAndCheckThePlayerIsGone();
    }

    private void closeAndCheckThePlayerIsGone() {
        player.close("test");

        verify(player.getServer()).removeOnlinePlayer(same(player));
        verify(player.getServer()).removePlayer(same(player));
        assertTrue(player.isClosed());
        assertFalse(Arrays.asList(level.getEntities()).contains(player));
        assertFalse(level.getPlayers().containsValue(player));
        assertFalse(chunk.getEntities().containsValue(player));
    }

    private static void onDespawn(Consumer<EntityDespawnEvent> handler) {
        ServerMockFixture.pluginManager.registerTestEventHandler(List.of(new TestEventHandler<EntityDespawnEvent>() {
            @Override
            public void handle(EntityDespawnEvent event) {
                handler.accept(event);
            }
        }));
    }
}
