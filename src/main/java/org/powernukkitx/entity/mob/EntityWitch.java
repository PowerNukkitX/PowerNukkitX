package org.powernukkitx.entity.mob;

import org.powernukkitx.Player;
import org.powernukkitx.entity.EntityWalkable;
import org.powernukkitx.entity.ai.EntityAI;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.evaluator.MemoryCheckEmptyEvaluator;
import org.powernukkitx.entity.ai.evaluator.MemoryCheckNotEmptyEvaluator;
import org.powernukkitx.entity.ai.evaluator.RandomSoundEvaluator;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.MoveToTargetExecutor;
import org.powernukkitx.entity.ai.executor.PlaySoundExecutor;
import org.powernukkitx.entity.ai.executor.PotionThrowExecutor;
import org.powernukkitx.entity.ai.executor.UsePotionExecutor;
import org.powernukkitx.entity.ai.executor.RaiderCelebrationExecutor;
import org.powernukkitx.entity.ai.executor.RaidHealingExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.ISensor;
import org.powernukkitx.entity.ai.sensor.NearestEntitySensor;
import org.powernukkitx.entity.ai.sensor.NearestPlayerSensor;
import org.powernukkitx.entity.ai.sensor.RaidHealingSensor;
import org.powernukkitx.entity.components.HealthComponent;
import org.powernukkitx.entity.components.MovementComponent;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.Sound;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.village.VillageManager;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.Utils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * @author PikyCZ
 */
public class EntityWitch extends EntityMob implements EntityWalkable {

    @Override
    @NotNull public String getIdentifier() {
        return WITCH;
    }

    public EntityWitch(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    @Override
    protected IBehaviorGroup requireBehaviorGroup() {
        return EntityAI.of(this)
                .coreBehavior(new PlaySoundExecutor(Sound.MOB_WITCH_AMBIENT))
                        .when(new RandomSoundEvaluator())
                .coreBehavior(new MoveToTargetExecutor(CoreMemoryTypes.RAID_TARGET, 0.3f, true))
                        .when(all(new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.RAID_TARGET),
                                new MemoryCheckEmptyEvaluator(CoreMemoryTypes.ATTACK_TARGET),
                                new MemoryCheckEmptyEvaluator(CoreMemoryTypes.RAID_HEAL_TARGET)))
                .coreBehavior(new FlatRandomRoamExecutor(0.3f, 12, 100, false, -1, true, 10))
                        .when(new MemoryCheckEmptyEvaluator(CoreMemoryTypes.RAID_HEAL_TARGET))

                .behavior(new RaiderCelebrationExecutor(Sound.MOB_WITCH_CELEBRATE, VillageManager.CELEBRATION_DURATION, 20, 50, 40, 100))
                        .when(entity -> getMemoryStorage().get(CoreMemoryTypes.CELEBRATING))
                .behavior(new UsePotionExecutor(0.3f, 30, 20))
                        .when(all(
                                new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.LAST_BE_ATTACKED_TIME),
                                entity -> entity.getLevel().getTick() - getMemoryStorage().get(CoreMemoryTypes.LAST_BE_ATTACKED_TIME) <= 1
                        ))
                        .evaluateOnce()
                .behavior(new PotionThrowExecutor(CoreMemoryTypes.ATTACK_TARGET, 0.3f, 15, true, 30, 20))
                        .when(new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET))
                .behavior(new PotionThrowExecutor(CoreMemoryTypes.NEAREST_GOLEM, 0.3f, 15, true, 30, 20))
                        .when(new EntityCheckEvaluator(CoreMemoryTypes.NEAREST_GOLEM))
                .behavior(new PotionThrowExecutor(CoreMemoryTypes.NEAREST_PLAYER, 0.3f, 15, true, 30, 20))
                        .when(new EntityCheckEvaluator(CoreMemoryTypes.NEAREST_PLAYER))
                .behavior(new RaidHealingExecutor())
                        .when(new EntityCheckEvaluator(CoreMemoryTypes.RAID_HEAL_TARGET))
                .sensors(
                        new RaidHealingSensor(),
                        new NearestPlayerSensor(16, 0, 20),
                        new NearestEntitySensor(EntityGolem.class, CoreMemoryTypes.NEAREST_GOLEM, 42, 0, ISensor.DEFAULT_TARGETING_PERIOD)
                )
                .controllers(new WalkController(), new LookController(true, true))
                .routeFinder(new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), this))
                .build();
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 1.9f;
    }

    @Override
    public HealthComponent getComponentHealth() {
        return HealthComponent.value(26);
    }

    @Override
    protected @Nullable MovementComponent getComponentMovement() {
        return MovementComponent.value(0.25f);
    }

    @Override
    public String getOriginalName() {
        return "Witch";
    }

    @Override
    public Set<String> typeFamily() {
        return Set.of("witch", "monster", "mob");
    }

    @Override
    public boolean isPreventingSleep(Player player) {
        return true;
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        int looting = weapon.getEnchantmentLevel(Enchantment.ID_LOOTING);
        List<Item> drops = new ArrayList<>();

        drops.add(Item.get(
                Item.REDSTONE,
                0,
                Utils.rand(4, 8 + looting)
        ));

        int rolls = Utils.rand(1, 3);
        for (int i = 0; i < rolls; i++) {
            // the stick is twice as likely as the five other entries
            String id = switch (Utils.rand(0, 6)) {
                case 0, 1 -> Item.STICK;
                case 2 -> Item.SPIDER_EYE;
                case 3 -> Item.GLOWSTONE_DUST;
                case 4 -> Item.GUNPOWDER;
                case 5 -> Item.SUGAR;
                default -> Item.GLASS_BOTTLE;
            };

            int amount = Utils.rand(0, 2 + looting);
            if (amount > 0) {
                drops.add(Item.get(id, 0, amount));
            }
        }

        return drops.toArray(Item.EMPTY_ARRAY);
    }
}
