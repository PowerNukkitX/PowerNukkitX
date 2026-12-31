package jmh;

import org.openjdk.jmh.annotations.*;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.sensor.NearestEntitySensor;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.math.NukkitMath;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Every mob of a crowd runs a nearest-entity sensor once, as in one AI tick. {@code betaIteratesChunkMaps} is
 * the sensor loop from beta, which iterates each chunk's entity map directly; {@code sensorsShareSnapshots}
 * is the current sensor with the snapshots of {@link Level#getSensorEntities(int, int)} shared between mobs.
 * Single-threaded; the server runs the same work on a parallel stream. Run with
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
    private static final double SENSOR_RANGE = 16;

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
        sensor = new NearestEntitySensor(Entity.class, CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, SENSOR_RANGE, 0);
    }

    private Position randomPosition(Random random) {
        return new Position(random.nextDouble() * 48 - 24, 64 + random.nextDouble() * 8, random.nextDouble() * 48 - 24, level);
    }

    @TearDown
    public void tearDown() {
        spawned.forEach(Entity::close);
    }

    @Benchmark
    public void betaIteratesChunkMaps() {
        for (EntityIntelligent mob : crowd) {
            betaSense(mob);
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

    /** {@code NearestEntitySensor#sense} as it is on beta, for the same sensor settings. */
    private static void betaSense(EntityIntelligent entity) {
        Entity ent = null;
        double nearestSquared = 0;
        double range = SENSOR_RANGE;
        double rangeSquared = range * range;
        Level level = entity.getLevel();
        int minChunkX = NukkitMath.floorDouble((entity.x - range - 2) * 0.0625);
        int maxChunkX = NukkitMath.ceilDouble((entity.x + range + 2) * 0.0625);
        int minChunkZ = NukkitMath.floorDouble((entity.z - range - 2) * 0.0625);
        int maxChunkZ = NukkitMath.ceilDouble((entity.z + range + 2) * 0.0625);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; ++chunkX) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; ++chunkZ) {
                for (Entity e : level.getChunkEntities(chunkX, chunkZ, false).values()) {
                    double distanceSquared = entity.distanceSquared(e);
                    if (distanceSquared <= rangeSquared && (ent == null || distanceSquared < nearestSquared)) {
                        ent = e;
                        nearestSquared = distanceSquared;
                    }
                }
            }
        }
        if (ent == null) {
            entity.getMemoryStorage().clear(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET);
        } else {
            entity.getMemoryStorage().put(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, ent);
        }
    }
}
