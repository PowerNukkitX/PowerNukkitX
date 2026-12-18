package org.powernukkitx.level;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.math.SimpleAxisAlignedBB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class ForEachNearbyEntityTest {

    static Level level;
    private final List<Entity> spawned = new ArrayList<>();

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
    }

    @AfterEach
    void cleanup() {
        spawned.forEach(Entity::close);
    }

    private Entity pig(double x, double y, double z) {
        level.loadChunk((int) x >> 4, (int) z >> 4);
        Entity pig = Entity.createEntity(EntityID.PIG, new Position(x, y, z, level));
        Assertions.assertNotNull(pig);
        spawned.add(pig);
        return pig;
    }

    @Test
    void visitsExactlyWhatGetNearbyEntitiesReturns() {
        Entity near = pig(2.5, 80, 2.5);
        Entity otherChunk = pig(18.5, 80, 2.5);
        Entity far = pig(200.5, 80, 200.5);
        SimpleAxisAlignedBB bb = new SimpleAxisAlignedBB(-8, 70, -8, 24, 90, 24);

        Set<Entity> visited = new HashSet<>();
        level.forEachNearbyEntity(bb, null, false, visited::add);

        Assertions.assertEquals(Set.of(level.getNearbyEntities(bb)), visited);
        Assertions.assertTrue(visited.contains(near));
        Assertions.assertTrue(visited.contains(otherChunk));
        Assertions.assertFalse(visited.contains(far));
    }

    @Test
    void skipsTheExcludedEntityAndEntitiesOutsideTheBoxHeight() {
        Entity self = pig(4.5, 80, 4.5);
        Entity other = pig(5.5, 80, 5.5);
        Entity below = pig(5.5, 20, 5.5);
        SimpleAxisAlignedBB bb = new SimpleAxisAlignedBB(0, 75, 0, 10, 85, 10);

        List<Entity> visited = new ArrayList<>();
        level.forEachNearbyEntity(bb, self, false, visited::add);

        Assertions.assertTrue(visited.contains(other));
        Assertions.assertFalse(visited.contains(self));
        Assertions.assertFalse(visited.contains(below));
        Assertions.assertEquals(visited.size(), new HashSet<>(visited).size(), "each entity is visited once");
    }
}
