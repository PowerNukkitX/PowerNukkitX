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
import java.util.HashMap;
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

    /** Search radius (blocks) for a sprint lunge target. */
    public static final double LUNGE_REACH = 5.0;
    /** Longest reach (blocks) for a standing jab target. Bedrock wiki: spear jab maximum 4. */
    public static final double JAB_REACH = SpearRules.JAB_MAX_REACH;
    /** Shortest reach (blocks) for a jab. Closer targets are not hit. Bedrock wiki: spear minimum 2. */
    public static final double JAB_MIN_REACH = SpearRules.JAB_MIN_REACH;
    /** Minimum dot product between the look direction and the target direction for a jab (about 30 degrees). */
    public static final double JAB_MIN_DOT = 0.866;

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
     * Jab (left click). The stab is an area attack: every living entity in the cone is hit.
     *
     * @param clicked the entity the player left-clicked, or {@code null} when the click hit no entity.
     *                It is always hit, even when it is closer than {@link #JAB_MIN_REACH} or outside the cone,
     *                because the client already validated the click against it.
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

        double maxDistance = lunge ? LUNGE_REACH : JAB_REACH;
        double minDot = lunge && riding != null ? 0.75 : JAB_MIN_DOT;
        boolean hitAny = false;

        AxisAlignedBB searchBox = player.getBoundingBox().grow(maxDistance, maxDistance, maxDistance);

        for (Entity entity : level.getNearbyEntities(searchBox, player)) {
            if (entity == riding) continue;
            if (!(entity instanceof EntityLiving living) || !living.isAlive()) continue;

            if (entity != clicked) {
                Vector3 targetPos = entity.getPosition().add(0, living.getEyeHeight() * 0.5, 0);

                double distance = eyePos.distance(targetPos);
                if (distance > maxDistance) continue;
                if (!lunge && distance < JAB_MIN_REACH) continue;

                Vector3 toEntity = targetPos.subtract(eyePos).normalize();
                double dot = direction.dot(toEntity);

                if (dot < minDot) continue;
            }

            // The stab is an area attack: every valid target in the cone is hit, not only the closest one.
            EntityDamageByEntityEvent damageEvent = new EntityDamageByEntityEvent(
                    player,
                    entity,
                    EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                    getJabDamage()
            );

            entity.attack(damageEvent);
            hitAny = true;
        }

        if (hitAny) {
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
