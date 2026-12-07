package org.powernukkitx.level;

import org.openjdk.jmh.annotations.*;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.sensor.NearestEntitySensor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Every mob of a crowd runs a nearest-entity sensor once, as in one AI tick, with and without the chunk
 * snapshots of {@link Level#getSensorEntities(int, int)} being shared. Single-threaded; the server runs the
 * same work on a parallel stream. Run with
 * {@code ./gradlew jmh -Pbenchmark="-prof gc SharedSensorSnapshotBenchmark"}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Threads(1)
@Fork(2)
public class SharedSensorSnapshotBenchmark {

    @Param({"20", "100"})
    public int mobs;

    private static final int OTHER_ENTITIES = 100;

    private Level level;
    private final List<EntityIntelligent> crowd = new ArrayList<>();
    private final List<Entity> spawned = new ArrayList<>();
    private NearestEntitySensor sensor;

    @Setup
    public void setup() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                level.loadChunk(cx, cz);
            }
        }
        Random random = new Random(11);
        while (crowd.size() < mobs) {
            if (Entity.createEntity("minecraft:zombie", randomPosition(random)) instanceof EntityIntelligent zombie) {
                crowd.add(zombie);
                spawned.add(zombie);
            }
        }
        while (spawned.size() < mobs + OTHER_ENTITIES) {
            Entity pig = Entity.createEntity("minecraft:pig", randomPosition(random));
            if (pig != null) {
                spawned.add(pig);
            }
        }
        sensor = new NearestEntitySensor(Entity.class, CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, 16, 0);
    }

    private Position randomPosition(Random random) {
        return new Position(random.nextDouble() * 48 - 24, 64 + random.nextDouble() * 8, random.nextDouble() * 48 - 24, level);
    }

    @TearDown
    public void tearDown() {
        spawned.forEach(Entity::close);
    }

    @Benchmark
    public void eachSensorScansAlone() {
        for (EntityIntelligent mob : crowd) {
            sensor.sense(mob);
        }
    }

    @Benchmark
    public void sensorsShareSnapshots() {
        level.beginSensorSnapshots();
        try {
            for (EntityIntelligent mob : crowd) {
                sensor.sense(mob);
            }
        } finally {
            level.endSensorSnapshots();
        }
    }
}
