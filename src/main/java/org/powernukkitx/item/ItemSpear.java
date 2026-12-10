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

    public ItemSpear(String id, Integer meta, int count, String name) {
        this(id, meta, count, name, DEFINITION);
    }

    public ItemSpear(String id, Integer meta, int count, String name, ItemDefinition definition) {
        super(id, meta, count, name, definition);
    }

    /**
     * Survival melee reach for a spear's normal attack packet, in blocks. Kept equal to the jab maximum so the
     * extended reach stays on spears only. Creative uses the default creative reach.
     * TODO: point this at SpearRules.JAB_MAX_REACH once the spear reach branch lands on beta.
     */
    public static final double MELEE_REACH_SURVIVAL = 4.0;

    @Override
    public double getMeleeReach(boolean creative) {
        return creative ? MeleeReach.CREATIVE : MELEE_REACH_SURVIVAL;
    }

    public void onSpearStab(Player player, float movementSpeed) {
        if (!player.isItemCoolDownEnd(this.getIdentifier())) return;

        player.setItemCoolDown(20, this.getIdentifier());

        PlayerSpearStabEvent event = new PlayerSpearStabEvent(player, this, movementSpeed);
        player.getServer().getPluginManager().callEvent(event);

        if (event.isCancelled()) return;

        applyLunge(player);

        Entity riding = player.getRiding();

        if (movementSpeed < MINIMUM_SPEED || (!player.isSprinting() && riding == null)) {
            SoundEvent missSound = getMissSound();
            if (missSound != null) {
                player.getLevel().addLevelSoundEvent(player.getPosition(), missSound);
            }
            return;
        }

        Level level = player.getLevel();
        Location loc = player.getLocation();

        Vector3 eyePos = loc.add(0, player.getEyeHeight(), 0);
        Vector3 direction = player.getDirectionVector().normalize();

        double maxDistance = 5.0;
        double minDot = riding != null ? 0.75 : 0.866;
        double bestScore = -1;

        Entity target = null;

        AxisAlignedBB searchBox = player.getBoundingBox().grow(maxDistance, maxDistance, maxDistance);

        for (Entity entity : level.getNearbyEntities(searchBox, player)) {
            if (entity == riding) continue;
            if (!(entity instanceof EntityLiving living) || !living.isAlive()) continue;

            Vector3 targetPos = entity.getPosition().add(0, living.getEyeHeight() * 0.5, 0);

            double distance = eyePos.distance(targetPos);
            if (distance > maxDistance) continue;

            Vector3 toEntity = targetPos.subtract(eyePos).normalize();
            double dot = direction.dot(toEntity);

            if (dot < minDot) continue;

            double score = dot - (distance / maxDistance) * 0.1;
            if (score <= bestScore) continue;

            bestScore = score;
            target = entity;
        }

        if (target != null) {
            EntityDamageByEntityEvent damageEvent = new EntityDamageByEntityEvent(
                    player,
                    target,
                    EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                    getJabDamage()
            );

            target.attack(damageEvent);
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
        if (!player.isItemCoolDownEnd(this.getIdentifier())) return;

        player.setItemCoolDown(5, this.getIdentifier());
        Entity riding = player.getRiding();
        float playerSpeed = riding != null
                ? (float) riding.getMotion().length()
                : player.getMovementSpeed();

        if (playerSpeed < MINIMUM_SPEED) {
            return;
        }

        Level level = player.getLevel();
        Vector3 dir = player.getDirectionVector().normalize().multiply(1.5);

        AxisAlignedBB hitBox = player.getBoundingBox()
                .grow(1.5, 1.0, 1.5)
                .offset(dir.x, dir.y, dir.z);

        float damage = getAttackDamage() * 1.5f;

        EntityLiving closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity entity : level.getNearbyEntities(hitBox, player)) {
            if (entity == riding) continue;
            if (!(entity instanceof EntityLiving living) || !living.isAlive()) {
                continue;
            }

            double dist = living.distanceSquared(player);

            if (dist < closestDistance) {
                closestDistance = dist;
                closest = living;
            }
        }

        if (closest != null) {
            float finalDamage = (float) (damage + (playerSpeed * 3.0));

            EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
                    player,
                    closest,
                    EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                    finalDamage
            );

            closest.attack(event);
            SoundEvent hitSound = getHitSound();
            if (hitSound != null) {
                level.addLevelSoundEvent(player.getPosition(), hitSound);
            }
        }
    }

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
