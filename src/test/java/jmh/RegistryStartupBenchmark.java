package jmh;

import org.openjdk.jmh.annotations.*;
import org.powernukkitx.registry.Registries;

import java.util.concurrent.TimeUnit;

/**
 * Cold-start cost of each registry init, as paid once per server boot.
 * <p>
 * Every measurement runs in a fresh JVM (single shot, no warmup) so class loading and resource
 * parsing are included, like on a real startup. Prerequisites a registry needs are initialised in
 * the state's setup and are not part of the measured time.
 * <p>
 * Run with {@code ./gradlew jmh -Pbenchmark=RegistryStartupBenchmark}.
 */
public class RegistryStartupBenchmark {

    @BenchmarkMode(Mode.SingleShotTime)
    @OutputTimeUnit(TimeUnit.MILLISECONDS)
    @Warmup(iterations = 0)
    @Measurement(iterations = 1)
    @Fork(5)
    public abstract static class ColdStart {
    }

    @State(Scope.Benchmark)
    public static class NoPrerequisites extends ColdStart {
        @Benchmark
        public void block() {
            Registries.BLOCK.init();
        }

        @Benchmark
        public void itemRuntimeId() {
            Registries.ITEM_RUNTIMEID.init();
        }

        @Benchmark
        public void biome() {
            Registries.BIOME.init();
        }

        @Benchmark
        public void entity() {
            Registries.ENTITY.init();
        }

        @Benchmark
        public void blockEntity() {
            Registries.BLOCKENTITY.init();
        }

        @Benchmark
        public void voxelShape() {
            Registries.VOXEL_SHAPE.init();
        }
    }

    @State(Scope.Benchmark)
    public static class AfterBlock extends ColdStart {
        @Setup(Level.Trial)
        public void setup() {
            Registries.BLOCK.init();
        }

        @Benchmark
        public void blockState() {
            Registries.BLOCKSTATE.init();
        }

        @Benchmark
        public void structure() {
            Registries.STRUCTURE.init();
        }
    }

    @State(Scope.Benchmark)
    public static class AfterItemPrerequisites extends ColdStart {
        @Setup(Level.Trial)
        public void setup() {
            Registries.POTION.init();
            Registries.EFFECT.init();
        }

        @Benchmark
        public void item() {
            Registries.ITEM.init();
        }
    }

    @State(Scope.Benchmark)
    public static class AfterCreativePrerequisites extends ColdStart {
        @Setup(Level.Trial)
        public void setup() {
            initCreativePrerequisites();
        }

        @Benchmark
        public void creative() {
            Registries.CREATIVE.init();
        }
    }

    @State(Scope.Benchmark)
    public static class AfterRecipePrerequisites extends ColdStart {
        @Setup(Level.Trial)
        public void setup() {
            initCreativePrerequisites();
            Registries.CREATIVE.init();
        }

        @Benchmark
        public void recipe() {
            Registries.RECIPE.init();
        }
    }

    private static void initCreativePrerequisites() {
        Registries.BLOCK.init();
        Registries.BLOCKSTATE.init();
        Registries.POTION.init();
        Registries.EFFECT.init();
        Registries.ITEM.init();
        Registries.ENTITY.init();
        Registries.ITEM_RUNTIMEID.init();
    }
}
