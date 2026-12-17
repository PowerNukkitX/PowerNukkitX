package org.powernukkitx.event.entity;

import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.effect.EffectType;
import org.powernukkitx.event.Cancellable;
import org.powernukkitx.event.HandlerList;
import org.powernukkitx.utils.EventException;
import com.google.common.collect.ImmutableMap;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * @author MagicDroidX (Nukkit Project)
 */
public class EntityDamageEvent extends EntityEvent implements Cancellable {
    private static final HandlerList handlers = new HandlerList();

    public static HandlerList getHandlers() {
        return handlers;
    }

    private final DamageCause cause;
    private final Map<DamageModifier, Float> modifiers;
    private final Map<DamageModifier, Float> originals;

    private boolean breakShield = false;
    private int attackCooldown = 10;
    private int ShieldBreakCoolDown = 100;

    private static Map<DamageModifier, Float> createDamageModifierMap(float baseDamage) {
        Map<DamageModifier, Float> modifiers = new EnumMap<>(DamageModifier.class);
        modifiers.put(DamageModifier.BASE, baseDamage);
        return modifiers;
    }

    public EntityDamageEvent(Entity entity, DamageCause cause, float damage) {
        this(entity, cause, createDamageModifierMap(damage));
    }

    public EntityDamageEvent(Entity entity, DamageCause cause, Map<DamageModifier, Float> modifiers) {
        this.entity = entity;
        this.cause = cause;
        this.modifiers = new EnumMap<>(modifiers);

        this.originals = ImmutableMap.copyOf(this.modifiers);

        if (!this.modifiers.containsKey(DamageModifier.BASE)) {
            throw new EventException("BASE Damage modifier missing");
        }

        if (this.canBeReducedByResistance() && entity.hasEffect(EffectType.RESISTANCE)) {
            double reduction = Math.min(1.0, 0.20 * entity.getEffect(EffectType.RESISTANCE).getLevel());
            this.setDamage((float) -(this.getDamage(DamageModifier.BASE) * reduction), DamageModifier.RESISTANCE);
        }
    }

    public DamageCause getCause() {
        return cause;
    }

    public float getOriginalDamage() {
        return this.getOriginalDamage(DamageModifier.BASE);
    }

    public float getOriginalDamage(DamageModifier type) {
        if (this.originals.containsKey(type)) {
            return this.originals.get(type);
        }

        return 0;
    }

    public float getDamage() {
        return this.getDamage(DamageModifier.BASE);
    }

    public float getDamage(DamageModifier type) {
        if (this.modifiers.containsKey(type)) {
            return this.modifiers.get(type);
        }

        return 0;
    }

    public void setDamage(float damage) {
        this.setDamage(damage, DamageModifier.BASE);
    }

    public void setDamage(float damage, DamageModifier type) {
        this.modifiers.put(type, damage);
    }

    public boolean isApplicable(DamageModifier type) {
        return this.modifiers.containsKey(type);
    }

    public float getFinalDamage() {
        float damage = 0;
        for (Float d : this.modifiers.values()) {
            if (d != null) {
                damage += d;
            }
        }

        return damage;
    }

    public int getAttackCooldown() {
        return this.attackCooldown;
    }

    public void setAttackCooldown(int attackCooldown) {
        this.attackCooldown = attackCooldown;
    }

    public boolean canBeReducedByArmor() {
        return switch (this.cause) {
            case FIRE_TICK, SUFFOCATION, DROWNING, HUNGER, FALL, VOID, MAGIC, SUICIDE, SONIC_BOOM -> false;
            default -> true;
        };
    }

    public boolean canBeReducedByResistance() {
        return switch (this.cause) {
            case VOID, SUICIDE -> false;
            default -> true;
        };
    }

    public boolean isBreakShield() {
        return breakShield;
    }

    public void setBreakShield(boolean breakShield) {
        this.breakShield = breakShield;
    }

    public int getShieldBreakCoolDown() {
        return ShieldBreakCoolDown;
    }

    public void setShieldBreakCoolDown(int shieldBreakCoolDown) {
        ShieldBreakCoolDown = shieldBreakCoolDown;
    }

    public enum DamageModifier {
        /**
         * Raw amount of damage
         */
        BASE,
        /**
         * Damage reduction caused by wearing armor
         */
        ARMOR,
        /**
         * Additional damage caused by damager's Strength potion effect
         */
        STRENGTH,
        /**
         * Damage reduction caused by damager's Weakness potion effect
         */
        WEAKNESS,
        /**
         * Damage reduction caused by the Resistance potion effect
         */
        RESISTANCE,
        /**
         * Damage reduction caused by the Damage absorption effect
         */
        ABSORPTION,
        /**
         * Damage reduction caused by the armor enchantments worn.
         */
        ARMOR_ENCHANTMENTS,
        /**
         * Additional damage caused by a critical hit.
         */
        CRITICAL
    }

    public enum DamageCause {
        /**
         * Damage caused by contact with a block such as a Cactus
         */
        CONTACT("contact"),
        /**
         * Damage caused by being attacked by another entity
         */
        ENTITY_ATTACK("entity_attack"),
        /**
         * Damage caused by being hit by a projectile such as an Arrow
         */
        PROJECTILE("projectile"),
        /**
         * Damage caused by being put in a block
         */
        SUFFOCATION("suffocation"),
        /**
         * Fall damage
         */
        FALL("fall"),
        /**
         * Damage caused by standing in fire
         */
        FIRE("fire"),
        /**
         * Burn damage
         */
        FIRE_TICK("fire_tick"),
        /**
         * Damage caused by standing in lava
         */
        LAVA("lava"),
        /**
         * Damage caused by running out of air underwater
         */
        DROWNING("drowning"),
        /**
         * Block explosion damage
         */
        BLOCK_EXPLOSION("block_explosion"),
        /**
         * Entity explosion damage
         */
        ENTITY_EXPLOSION("entity_explosion"),
        /**
         * Damage caused by falling into the void
         */
        VOID("void"),
        /**
         * Player commits suicide
         */
        SUICIDE("suicide"),
        /**
         * Potion or spell damage
         */
        MAGIC("magic"),
        /**
         * Plugins
         */
        CUSTOM(null),
        /**
         * Damage caused by being struck by lightning
         */
        LIGHTNING("lightning"),
        /**
         * Damage caused by hunger
         */
        HUNGER("starve"),
        /**
         * Damage caused by Wither
         */
        WITHER("wither"),
        /**
         * Damage caused by weather like a snowman takes damage by rain
         */
        WEATHER("temperature"),
        /**
         * Damage caused by thorns
         */
        THORNS("thorns"),
        /**
         * Damage caused by falling block
         */
        FALLING_BLOCK("falling_block"),
        /**
         * Damage caused by flying into wall
         */
        FLYING_INTO_WALL("fly_into_wall"),
        /**
         * Damage caused when an entity steps on a hot block, like {@link org.powernukkitx.block.BlockID#MAGMA}
         */
        HOT_FLOOR("magma"),
        /**
         * Damage caused by fireworks
         */
        FIREWORKS("fireworks"),
        /**
         * Damage caused by temperature
         */
        FREEZING("freezing"),
        /**
         * Damage caused by no reason (eg: /damage command with cause NONE)
         */
        NONE("none"),
        /**
         * Damage caused by a lot of (>24) entities colliding together
         */
        COLLIDE(null),
        /**
         * Damage caused by mace attack
         */
        MACE_SMASH("mace_smash"),
        /**
         * Damage caused by ageing
         */
        AGE(null),
        /**
         * Damage caused by a Warden sonic boom
         */
        SONIC_BOOM("sonic_boom");

        private final @Nullable String bedrockName;

        DamageCause(@Nullable String bedrockName) {
            this.bedrockName = bedrockName;
        }

        /**
         * @return the name Bedrock gives this cause, as behaviour packs write it in fields such as
         * {@code absorbable_causes}, or null when Bedrock has no such cause
         */
        public @Nullable String getBedrockName() {
            return bedrockName;
        }
    }
}
