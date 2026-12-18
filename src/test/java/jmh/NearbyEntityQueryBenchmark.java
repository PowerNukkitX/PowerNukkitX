package jmh;

import org.openjdk.jmh.annotations.*;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.math.SimpleAxisAlignedBB;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * A sensor-style "find the nearest entity" query, through the array returned by
 * {@link Level#getNearbyEntities(org.powernukkitx.math.AxisAlignedBB, Entity, boolean)} and through
 * {@link Level#forEachNearbyEntity}. Run with
 * {@code ./gradlew jmh -Pbenchmark="-prof gc NearbyEntityQueryBenchmark"}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Threads(1)
@Fork(2)
public class NearbyEntityQueryBenchmark {

    @Param({"10", "100"})
    public int entities;

    private Level level;
    private Entity origin;
    private SimpleAxisAlignedBB box;
    private final List<Entity> spawned = new ArrayList<>();

    @Setup
    public void setup() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
        Random random = new Random(7);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                level.loadChunk(cx, cz);
            }
        }
        origin = Entity.createEntity(EntityID.PIG, new Position(0.5, 80, 0.5, level));
        spawned.add(origin);
        while (spawned.size() <= entities) {
            Entity pig = Entity.createEntity(EntityID.PIG,
                    new Position(random.nextDouble() * 48 - 24, 64 + random.nextDouble() * 32, random.nextDouble() * 48 - 24, level));
            if (pig != null) {
                spawned.add(pig);
            }
        }
        box = new SimpleAxisAlignedBB(-16, 64, -16, 16, 96, 16);
        if (level.getNearbyEntities(box, origin, false).length == 0) {
            throw new IllegalStateException("no entity inside the query box, the benchmark would measure nothing");
        }
    }

    @TearDown
    public void tearDown() {
        spawned.forEach(Entity::close);
    }

    @Benchmark
    public Entity nearestThroughArray() {
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity candidate : level.getNearbyEntities(box, origin, false)) {
            double distance = origin.distanceSquared(candidate);
            if (distance < best) {
                best = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    private static final class Nearest {
        Entity entity;
        double distance = Double.MAX_VALUE;
    }

    @Benchmark
    public Entity nearestThroughVisitor() {
        Nearest nearest = new Nearest();
        level.forEachNearbyEntity(box, origin, false, candidate -> {
            double distance = origin.distanceSquared(candidate);
            if (distance < nearest.distance) {
                nearest.distance = distance;
                nearest.entity = candidate;
            }
        });
        return nearest.entity;
    }
}
