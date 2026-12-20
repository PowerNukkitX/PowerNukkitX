package org.powernukkitx.level.updater.block;

import org.powernukkitx.level.updater.Updater;
import org.powernukkitx.level.updater.util.tagupdater.CompoundTagUpdaterContext;

import java.util.Map;

/**
 * 1.26.70 made the locked bar of repeaters and the bottom frame of scaffolding block states.
 * Older states start without either, the next block update works out the real value.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class BlockStateUpdater_1_26_70 implements Updater {

    public static final Updater INSTANCE = new BlockStateUpdater_1_26_70();

    /**
     * Every property each block gained, with the value a state saved before 1.26.70 starts from
     */
    public static final Map<String, Map<String, Object>> ADDED_PROPERTIES = Map.of(
        "minecraft:powered_repeater", Map.of("locked", (byte) 0),
        "minecraft:unpowered_repeater", Map.of("locked", (byte) 0),
        "minecraft:scaffolding", Map.of("bottom", (byte) 0)
    );

    @Override
    public void registerUpdaters(CompoundTagUpdaterContext ctx) {
        ADDED_PROPERTIES.forEach((identifier, properties) -> {
            var builder = ctx.addUpdater(1, 26, 70, false, false)
                .match("name", identifier)
                .visit("states");
            properties.forEach(builder::tryAdd);
        });
    }
}
