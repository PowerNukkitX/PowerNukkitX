package org.powernukkitx.level;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;

import java.util.Arrays;

class SensorEntitySnapshotTest {

    static Level level;
    private Entity pig;

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
    }

    @AfterEach
    void cleanup() {
        level.endSensorSnapshots();
        if (pig != null) {
            pig.close();
        }
    }

    @Test
    void sensorsShareOneSnapshotPerChunkDuringThePhase() {
        level.loadChunk(0, 0);
        pig = Entity.createEntity(EntityID.PIG, new Position(3.5, 80, 3.5, level));
        Assertions.assertNotNull(pig);

        level.beginSensorSnapshots();
        Entity[] first = level.getSensorEntities(0, 0);
        Entity[] second = level.getSensorEntities(0, 0);

        Assertions.assertSame(first, second);
        Assertions.assertTrue(Arrays.asList(first).contains(pig));
    }

    @Test
    void outsideThePhaseEveryCallSeesTheCurrentChunk() {
        level.loadChunk(0, 0);
        Entity[] before = level.getSensorEntities(0, 0);
        pig = Entity.createEntity(EntityID.PIG, new Position(4.5, 80, 4.5, level));
        Assertions.assertNotNull(pig);

        Entity[] after = level.getSensorEntities(0, 0);

        Assertions.assertNotSame(before, after);
        Assertions.assertTrue(Arrays.asList(after).contains(pig));
    }

    @Test
    void endingThePhaseDropsTheSnapshots() {
        level.loadChunk(0, 0);
        pig = Entity.createEntity(EntityID.PIG, new Position(5.5, 80, 5.5, level));
        Assertions.assertNotNull(pig);
        level.beginSensorSnapshots();
        Entity[] firstTick = level.getSensorEntities(0, 0);
        level.endSensorSnapshots();
        level.beginSensorSnapshots();

        Assertions.assertNotSame(firstTick, level.getSensorEntities(0, 0));
    }

    @Test
    void unloadedChunkGivesAnEmptyArray() {
        Assertions.assertEquals(0, level.getSensorEntities(100_000, 100_000).length);
    }
}
