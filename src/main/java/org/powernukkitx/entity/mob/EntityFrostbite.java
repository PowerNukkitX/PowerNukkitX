package org.powernukkitx.entity.mob;

import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataTypes;
import org.jetbrains.annotations.NotNull;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.ai.behavior.Behavior;
import org.powernukkitx.entity.ai.behaviorgroup.BehaviorGroup;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.MeleeAttackExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.AttackSensor;
import org.powernukkitx.entity.ai.sensor.NearestPlayerSensor;
import org.powernukkitx.entity.ai.sensor.NearestTargetEntitySensor;
import org.powernukkitx.entity.components.HealthComponent;
import org.powernukkitx.entity.components.MovementComponent;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.EffectType;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.event.entity.EntityTransformEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The zombie of the ice caves. Its hits freeze the target for a moment, and drowning turns it back
 * into a plain zombie.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class EntityFrostbite extends EntityZombie {

    private static final int MELEE_COOLDOWN = 30;
    private static final int FREEZING_DURATION = 60;

    @Override
    @NotNull
    public String getIdentifier() {
        return FROSTBITE;
    }

    public EntityFrostbite(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    @Override
    public IBehaviorGroup requireBehaviorGroup() {
        return BehaviorGroup.builder(this)
                .behaviors(
                        new Behavior(new MeleeAttackExecutor(CoreMemoryTypes.ATTACK_TARGET, 0.3f, 40, true, MELEE_COOLDOWN, freezing()), new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET), 4, 1),
                        new Behavior(new MeleeAttackExecutor(CoreMemoryTypes.NEAREST_PLAYER, 0.3f, 40, false, MELEE_COOLDOWN, freezing()), new EntityCheckEvaluator(CoreMemoryTypes.NEAREST_PLAYER), 3, 1),
                        new Behavior(new MeleeAttackExecutor(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, 0.3f, 40, true, MELEE_COOLDOWN, freezing()), new EntityCheckEvaluator(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET), 2, 1),
                        new Behavior(new FlatRandomRoamExecutor(0.3f, 12, 100, false, -1, true, 10), none(), 1, 1)
                )
                .sensors(
                        new AttackSensor(),
                        new NearestPlayerSensor(40, 0, 20),
                        new NearestTargetEntitySensor<>(0, 16, 20,
                                List.of(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET), this::attackTarget)
                )
                .controllers(new WalkController(), new LookController(true, true))
                .routeFinder(new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), this))
                .build();
    }

    private static Effect freezing() {
        return Effect.get(EffectType.FREEZING).setDuration(FREEZING_DURATION);
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        // ok so the client knows the sounds already, it only needs to be told how often to play them
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_INTERVAL, 8f);
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_INTERVAL_RANGE, 16f);
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_EVENT_NAME, "ambient");
    }

    @Override
    public HealthComponent getComponentHealth() {
        return HealthComponent.value(24);
    }

    @Override
    protected MovementComponent getComponentMovement() {
        return MovementComponent.value(this.isBaby() ? 0.35f : 0.21f);
    }

    @Override
    public String getOriginalName() {
        return "Frostbite";
    }

    @Override
    public Set<String> typeFamily() {
        return Set.of("frostbite", "zombie", "undead", "monster", "mob");
    }

    @Override
    public boolean attack(EntityDamageEvent source) {
        if (source.getCause() == EntityDamageEvent.DamageCause.FREEZING) {
            return false;
        }
        return super.attack(source);
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        int looting = weapon.getEnchantmentLevel(Enchantment.ID_LOOTING);
        List<Item> drops = new ArrayList<>(2);

        int flesh = Utils.rand(0, 2 + looting);
        if (flesh > 0) {
            drops.add(Item.get(Item.ROTTEN_FLESH, 0, flesh));
        }
        int iceBalls = Utils.rand(0, 3 + looting);
        if (iceBalls > 0) {
            drops.add(Item.get(Item.ICE_BALL, 0, iceBalls));
        }
        return drops.toArray(Item.EMPTY_ARRAY);
    }

    @Override
    protected boolean transform() {
        this.saveNBT();
        Entity zombie = new EntityZombie(this.getChunk(), this.getNbt().copy().remove("Health"));
        EntityTransformEvent event = new EntityTransformEvent(this, zombie);
        server.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            zombie.close();
            return false;
        }
        this.close();
        zombie.spawnToAll();
        zombie.level.addLevelSoundEvent(zombie, SoundEvent.CONVERT_TO_ZOMBIE);
        return true;
    }
}
