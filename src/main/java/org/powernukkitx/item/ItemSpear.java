package org.powernukkitx.item;

import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.event.player.PlayerSpearStabEvent;
import org.powernukkitx.item.definition.ItemDefinition;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Location;
import org.powernukkitx.level.Sound;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.Vector3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * @author Buddelbubi
 * @author xRookieFight
 * @since 16/31/2025
 */
public abstract class ItemSpear extends ItemTool {
    public static final ItemDefinition DEFINITION = TOOL.toBuilder()
            .spear(true)
            .usingTicks(72000)
            .build();

    public float MINIMUM_SPEED = 0.13f;
    public int MINIMUM_LUNGE_FOOD = 6;
    public int BASE_LUNGE_EXHAUST = 4;

    /** Sprint lunge reach (blocks). Bedrock kinetic_weapon uses the same band as the jab. */
    public static final double LUNGE_REACH = SpearRules.JAB_MAX_REACH;
    /** Longest reach (blocks) for a standing jab target. Bedrock wiki: spear jab maximum 4. */
    public static final double JAB_REACH = SpearRules.JAB_MAX_REACH;
    /** Shortest reach (blocks) for a jab. Closer targets are not hit. Bedrock wiki: spear minimum 2. */
    public static final double JAB_MIN_REACH = SpearRules.JAB_MIN_REACH;

    /** Shared use-cooldown key: Bedrock jab cooldown applies to every spear tier in the inventory. */
    public static final String JAB_COOLDOWN_KEY = "powernukkitx:spear_jab";
    /** Separate key: a charge attack can run while the jab cooldown is active. */
    public static final String CHARGE_COOLDOWN_KEY = "powernukkitx:spear_charge";

    /** Bedrock jab use cooldown in ticks, by tier. See {@link SpearRules}. */
    public int getBedrockJabCooldownTicks() {
        return SpearRules.jabCooldownTicks(this.getTier());
    }

    /** Charge damage multiplier by tier. See {@link SpearRules}. */
    public double getChargeDamageMultiplier() {
        return SpearRules.chargeMultiplier(this.getTier());
    }

    /**
     * A stab is a lunge only when the player is moving fast enough and is sprinting or riding.
     * Every other stab is a standing jab.
     */
    public static boolean isLunge(float movementSpeed, boolean sprinting, boolean riding) {
        return movementSpeed >= MIN_LUNGE_SPEED && (sprinting || riding);
    }

    /** Same value as {@link #MINIMUM_SPEED}, kept static so {@link #isLunge} can be tested without an item instance. */
    public static final float MIN_LUNGE_SPEED = 0.13f;

    public ItemSpear(String id, Integer meta, int count, String name) {
        this(id, meta, count, name, DEFINITION);
    }

    public ItemSpear(String id, Integer meta, int count, String name, ItemDefinition definition) {
        super(id, meta, count, name, definition);
    }

    public void onSpearStab(Player player, float movementSpeed) {
        onSpearStab(player, movementSpeed, null);
    }

    /**
     * Jab from an attack on a specific entity (Bedrock left click). The clicked entity is always hit,
     * even if the view ray misses it at point-blank range. Pass null for an air jab.
     */
    public void onSpearStab(Player player, float movementSpeed, @Nullable Entity clicked) {
        if (!player.isItemCoolDownEnd(JAB_COOLDOWN_KEY)) return;

        player.setItemCoolDown(getBedrockJabCooldownTicks(), JAB_COOLDOWN_KEY);

        PlayerSpearStabEvent event = new PlayerSpearStabEvent(player, this, movementSpeed);
        player.getServer().getPluginManager().callEvent(event);

        if (event.isCancelled()) return;

        Entity riding = player.getRiding();
        // Only a sprint (or riding) with enough speed is a lunge. Any other stab is a standing jab, which
        // still hits a target in front of the player, just at a shorter reach.
        boolean lunge = isLunge(movementSpeed, player.isSprinting(), riding != null);

        if (lunge) {
            applyLunge(player);
        }

        Level level = player.getLevel();
        Location loc = player.getLocation();

        Vector3 eyePos = loc.add(0, player.getEyeHeight(), 0);
        Vector3 direction = player.getDirectionVector().normalize();

        // Bedrock piercing_weapon (jab) and kinetic_weapon (charge) use the same reach band and hitbox margin.
        // Every living entity the view ray crosses inside the band is hit, so one stab can hit several targets.
        double maxDistance = player.isCreative() ? SpearRules.CREATIVE_REACH : SpearRules.JAB_MAX_REACH;
        List<Entity> targets = new ArrayList<>();

        AxisAlignedBB searchBox = player.getBoundingBox().grow(maxDistance, maxDistance, maxDistance);
        double m = SpearRules.HITBOX_MARGIN;

        for (Entity entity : level.getNearbyEntities(searchBox, player)) {
            if (entity == riding) continue;
            if (!(entity instanceof EntityLiving living) || !living.isAlive()) continue;

            AxisAlignedBB box = living.getBoundingBox();
            boolean hit = SpearRules.rayHitsBox(
                    eyePos.x, eyePos.y, eyePos.z,
                    direction.x, direction.y, direction.z,
                    box.getMinX() - m, box.getMinY() - m, box.getMinZ() - m,
                    box.getMaxX() + m, box.getMaxY() + m, box.getMaxZ() + m,
                    SpearRules.JAB_MIN_REACH, maxDistance);
            if (!hit) continue;

            targets.add(entity);
        }

        // A left click names its target: hit it even when the view ray misses at point-blank range.
        if (clicked != null && !targets.contains(clicked)) {
            targets.add(clicked);
        }

        if (!targets.isEmpty()) {
            for (Entity target : targets) {
                EntityDamageByEntityEvent damageEvent = new EntityDamageByEntityEvent(
                        player,
                        target,
                        EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                        getJabDamage()
                );

                target.attack(damageEvent);
            }
            SoundEvent hitSound = getHitSound();
            if (hitSound != null) {
                level.addLevelSoundEvent(player.getPosition(), hitSound);
            }
        } else {
            SoundEvent missSound = getMissSound();
            if (missSound != null) {
                level.addLevelSoundEvent(player.getPosition(), missSound);
            }
        }
    }

    /**
     * Closing speed in blocks per second: how fast the player and target approach each other.
     * The player's share is the forward component of their speed toward the target. The target's share is
     * its own velocity toward the player.
     */
    public static double closingSpeedBps(Player player, Entity target, float playerSpeed) {
        Vector3 toTarget = target.getPosition().subtract(player.getPosition());
        double horizontal = Math.hypot(toTarget.x, toTarget.z);
        if (horizontal < 1e-6) return 0.0;
        double tx = toTarget.x / horizontal;
        double tz = toTarget.z / horizontal;

        Vector3 look = player.getDirectionVector();
        double lookLen = Math.hypot(look.x, look.z);
        double forward = lookLen < 1e-6 ? 0.0 : Math.max(0.0, (look.x / lookLen) * tx + (look.z / lookLen) * tz);
        double playerBps = playerSpeed * SpearRules.BLOCKS_PER_SECOND_PER_SPEED;

        Vector3 targetVel = target.getMotion();
        double targetApproach = Math.max(0.0, -(targetVel.x * tx + targetVel.z * tz)) * 20.0;

        return playerBps * forward + targetApproach;
    }

    public float getJabDamage() {
        float damage = getAttackDamage();

        int level = getEnchantmentLevel(Enchantment.ID_LUNGE);
        damage += level * 1.5f;

        return damage;
    }

    public void applyLunge(Player player) {
        if(this.canLunge(player)){
            int lungeLevel = getEnchantmentLevel(Enchantment.ID_LUNGE);
            Vector3 dir = player.getDirectionVector();
            dir.y = 0;

            if (dir.lengthSquared() == 0) return;

            dir = dir.normalize().multiply(0.5 + (lungeLevel * 0.4));

            player.setMotion(player.getMotion().add(dir));
            player.getLevel().addSound(player.getPosition(), Sound.ITEM_SPEAR_LUNGE);
            player.getFoodData().exhaust(BASE_LUNGE_EXHAUST * lungeLevel);
        }
    }

    public boolean canLunge(Player player) {
        int playerGamemode = player.getGamemode();
        int enchantmentLevel = getEnchantmentLevel(Enchantment.ID_LUNGE);

        if (player.isGliding() || player.isSwimming() || player.isInsideOfWater() || player.isTouchingWater()) {
            return false;
        }

        if ((playerGamemode == Player.SURVIVAL || playerGamemode == Player.ADVENTURE) && player.getFoodData().getFood() < MINIMUM_LUNGE_FOOD) {
            return false;
        }
        return enchantmentLevel > 0;
    }

    @Override
    public boolean onClickAir(Player player, Vector3 directionVector) {
        SoundEvent useSound = getUseSound();
        if (useSound != null) {
            player.getLevel().addLevelSoundEvent(player.getPosition(), useSound);
        }
        return true;
    }

    @Override
    public void whileUsing(Player player) {
        int now = player.getServer().getTick();
        ChargeState charge = CHARGES.computeIfAbsent(player, p -> new ChargeState());
        if (now - charge.lastTick > SpearRules.CHARGE_HOLD_GAP_TICKS) {
            // A new hold: restart the activation delay and forget earlier repeat-delay hits.
            charge.startTick = now;
            charge.lastHit.clear();
        }
        charge.lastTick = now;

        if (!player.isItemCoolDownEnd(CHARGE_COOLDOWN_KEY)) return;
        player.setItemCoolDown(5, CHARGE_COOLDOWN_KEY);

        if (!SpearRules.activated(charge.startTick, now, this.getTier())) return;

        Entity riding = player.getRiding();
        float playerSpeed = riding != null
                ? (float) riding.getMotion().length()
                : player.getMovementSpeed();

        Level level = player.getLevel();
        Vector3 dir = player.getDirectionVector().normalize().multiply(1.5);

        AxisAlignedBB hitBox = player.getBoundingBox()
                .grow(1.5, 1.0, 1.5)
                .offset(dir.x, dir.y, dir.z);

        EntityLiving closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity entity : level.getNearbyEntities(hitBox, player)) {
            if (entity == riding) continue;
            if (!(entity instanceof EntityLiving living) || !living.isAlive()) {
                continue;
            }
            if (!SpearRules.repeatAllowed(charge.lastHit.get(living.getId()), now)) continue;

            double dist = living.distanceSquared(player);

            if (dist < closestDistance) {
                closestDistance = dist;
                closest = living;
            }
        }

        if (closest == null) return;

        double closing = closingSpeedBps(player, closest, playerSpeed);
        if (!SpearRules.dealsDamage(closing)) return;

        float finalDamage = (float) (getChargeDamageMultiplier() * closing);
        float knockBack = SpearRules.dealsKnockback(closing) ? 0.4f : 0.0f;

        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
                player,
                closest,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                finalDamage,
                knockBack
        );

        closest.attack(event);
        charge.lastHit.put(closest.getId(), now);

        if (SpearRules.dismounts(this.getTier(), closing)) {
            Entity mount = closest.getRiding();
            if (mount != null) {
                mount.dismountEntity(closest);
            }
        }

        SoundEvent hitSound = getHitSound();
        if (hitSound != null) {
            level.addLevelSoundEvent(player.getPosition(), hitSound);
        }
    }

    /** Per-player charge state. Only the server tick thread touches it. */
    private static final class ChargeState {
        int lastTick = Integer.MIN_VALUE / 2;
        int startTick;
        final Map<Long, Integer> lastHit = new HashMap<>();
    }

    private static final Map<Player, ChargeState> CHARGES = new WeakHashMap<>();

    private @Nullable SoundEvent getHitSound() {
        return switch (this.getTier()) {
            case TIER_DIAMOND -> SoundEvent.DIAMOND_SPEAR_ATTACK_HIT;
            case TIER_GOLD -> SoundEvent.GOLDEN_SPEAR_ATTACK_HIT;
            case TIER_COPPER -> SoundEvent.COPPER_SPEAR_ATTACK_HIT;
            case TIER_IRON -> SoundEvent.IRON_SPEAR_ATTACK_HIT;
            case TIER_NETHERITE -> SoundEvent.NETHERITE_SPEAR_ATTACK_HIT;
            case TIER_WOODEN -> SoundEvent.WOODEN_SPEAR_ATTACK_HIT;
            default -> null;
        };
    }

    private @Nullable SoundEvent getMissSound() {
        return switch (this.getTier()) {
            case TIER_DIAMOND -> SoundEvent.DIAMOND_SPEAR_ATTACK_MISS;
            case TIER_GOLD -> SoundEvent.GOLDEN_SPEAR_ATTACK_MISS;
            case TIER_COPPER -> SoundEvent.COPPER_SPEAR_ATTACK_MISS;
            case TIER_IRON -> SoundEvent.IRON_SPEAR_ATTACK_MISS;
            case TIER_NETHERITE -> SoundEvent.NETHERITE_SPEAR_ATTACK_MISS;
            case TIER_WOODEN -> SoundEvent.WOODEN_SPEAR_ATTACK_MISS;
            default -> null;
        };
    }

    private @Nullable SoundEvent getUseSound() {
        return switch (this.getTier()) {
            case TIER_DIAMOND -> SoundEvent.DIAMOND_SPEAR_USE;
            case TIER_GOLD -> SoundEvent.GOLDEN_SPEAR_USE;
            case TIER_COPPER -> SoundEvent.COPPER_SPEAR_USE;
            case TIER_IRON -> SoundEvent.IRON_SPEAR_USE;
            case TIER_NETHERITE -> SoundEvent.NETHERITE_SPEAR_USE;
            case TIER_WOODEN -> SoundEvent.WOODEN_SPEAR_USE;
            default -> null;
        };
    }
}
