package org.powernukkitx.entity.ai.sensor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.mob.EntityZombie;
import org.powernukkitx.entity.passive.EntityPig;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import static org.mockito.Mockito.mock;

/** Entities that leave the level after a chunk snapshot was taken must not become a sensor's target. */
class NearestSensorSnapshotTest {

    private Level level;
    private EntityIntelligent zombie;
    private Entity near;
    private Entity far;

    @BeforeEach
    void setup() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.loadChunk(x, z);
            }
        }
        zombie = (EntityZombie) Entity.createEntity(EntityID.ZOMBIE, new Position(2.5, 80, 2.5, level));
        near = Entity.createEntity(EntityID.PIG, new Position(3.5, 80, 2.5, level));
        far = Entity.createEntity(EntityID.PIG, new Position(8.5, 80, 2.5, level));
        level.beginSensorSnapshots();
        Assertions.assertTrue(Arrays.asList(level.getSensorEntities(0, 0)).containsAll(List.of(near, far)));
    }

    @AfterEach
    void cleanup() {
        level.endSensorSnapshots();
        near.level = level;
        near.close();
        far.close();
        zombie.close();
    }

    private Entity sense(ISensor sensor) {
        zombie.getMemoryStorage().clear(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET);
        sensor.sense(zombie);
        return zombie.getMemoryStorage().get(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET);
    }

    private void assertEverySensorTargets(Entity expected) {
        Assertions.assertSame(expected, sense(new NearestEntitySensor(EntityPig.class, CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, 16, 0)));
        Assertions.assertSame(expected, sense(new NearestTargetEntitySensor<Entity>(0, 16, 1,
                List.of(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET), (Function<Entity, Boolean>[]) null)));
        Assertions.assertSame(expected, sense(new NearestTargetEntitySensor<Entity>(0, 16, 1,
                List.of(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET), entity -> entity instanceof EntityPig)));
    }

    @Test
    void closedEntityIsSkipped() {
        assertEverySensorTargets(near);
        near.close();
        assertEverySensorTargets(far);
    }

    @Test
    void entityThatMovedToAnotherLevelIsSkipped() {
        assertEverySensorTargets(near);
        near.level = mock(Level.class);
        assertEverySensorTargets(far);
    }
}
