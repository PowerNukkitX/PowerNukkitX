package org.powernukkitx.entity;

import org.powernukkitx.Player;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.event.entity.EntityDamageEvent.DamageCause;
import org.powernukkitx.event.entity.EntityDamageEvent.DamageModifier;
import org.powernukkitx.inventory.EntityHandItem;
import org.powernukkitx.inventory.HumanEnderChestInventory;
import org.powernukkitx.inventory.HumanInventory;
import org.powernukkitx.inventory.HumanOffHandInventory;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemShield;
import org.powernukkitx.item.customitem.ItemDataDriven;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.Sound;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.Utils;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public abstract class EntityHumanType extends EntityCreature implements IHuman, EntityHandItem {

    protected HumanInventory inventory;
    protected HumanEnderChestInventory enderChestInventory;
    protected HumanOffHandInventory offhandInventory;

    public EntityHumanType(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    @Override
    public HumanInventory getInventory() {
        return inventory;
    }

    public HumanOffHandInventory getOffhandInventory() {
        return offhandInventory;
    }

    public HumanEnderChestInventory getEnderChestInventory() {
        return enderChestInventory;
    }

    @Override
    public Item getItemInHand() {
        return this.getInventory().getItemInMainHand();
    }

    @Override
    public void setInventories(Inventory[] inventory) {
        this.inventory = (HumanInventory) inventory[0];
        this.offhandInventory = (HumanOffHandInventory) inventory[1];
        this.enderChestInventory = (HumanEnderChestInventory) inventory[2];
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        if (this.inventory != null) {
            List<Item> drops = new ArrayList<>(this.inventory.getContents().values());
            drops.addAll(this.offhandInventory.getContents().values());
            return drops.stream().filter(item -> !item.keepOnDeath()).toList().toArray(Item.EMPTY_ARRAY);
        }
        return Item.EMPTY_ARRAY;
    }

    @Override
    public boolean attack(EntityDamageEvent source) {
        if (this.isClosed() || !this.isAlive()) {
            return false;
        }
        int absorbingSlot = absorbingArmorSlot(source.getCause());
        if (absorbingSlot >= 0) {
            source.setDamage(-source.getFinalDamage(), DamageModifier.ARMOR);
        } else if (source.getCause() != DamageCause.VOID && source.getCause() != DamageCause.CUSTOM && source.getCause() != DamageCause.MAGIC && source.getCause() != DamageCause.HUNGER && source.getCause() != DamageCause.SONIC_BOOM) {
            int armorPoints = 0;
            int toughnessPoints = 0;
            int epf = 0;

            for (Item armor : inventory.getArmorContents()) {
                armorPoints += armor.getArmorPoints();
                toughnessPoints += armor.getToughness();
                epf += calculateEnchantmentProtectionFactor(armor, source);
            }

            if (source.canBeReducedByArmor()) {
                source.setDamage(-calculateDamageReduction(
                        source.getFinalDamage(), armorPoints, toughnessPoints), DamageModifier.ARMOR);
            }

            source.setDamage(-source.getFinalDamage() * Math.min(Math.min(NukkitMath.ceilFloat(Math.min(epf, 25)), 20) * 0.04f, 0.8f),
                    DamageModifier.ARMOR_ENCHANTMENTS);
        }

        if (super.attack(source)) {
            if (absorbingSlot >= 0) {
                wearAbsorbingArmor(absorbingSlot, -source.getDamage(DamageModifier.ARMOR));
                return true;
            }
            Entity damager = null;

            if (source instanceof EntityDamageByEntityEvent event) {
                damager = event.getDamager();
            }

            for (int slot = 0; slot < 4; slot++) {
                Item armorOld = this.inventory.getArmorItem(slot);
                if (armorOld.isArmor()) {
                    Item armor = damageArmor(armorOld, damager, source);
                    inventory.setArmorItem(slot, armor, armor.getId() != BlockID.AIR);
                }
            }

            return true;
        } else {
            return false;
        }
    }

    /**
     * @return the armour slot of the first worn behaviour pack item whose {@code minecraft:damage_absorption}
     * takes damage of this cause, or -1 when none does
     */
    private int absorbingArmorSlot(DamageCause cause) {
        for (int slot = 0; slot < 4; slot++) {
            if (this.inventory.getArmorItem(slot) instanceof ItemDataDriven dataDriven && dataDriven.absorbs(cause)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Wears the absorbing armour by the damage it took in place of the wearer, breaking it at its durability.
     */
    private void wearAbsorbingArmor(int slot, float absorbed) {
        Item armor = this.inventory.getArmorItem(slot);
        armor.setDamage(armor.getDamage() + Math.max(1, Math.round(absorbed)));
        boolean broken = armor.getMaxDurability() > 0 && armor.getDamage() >= armor.getMaxDurability();
        this.inventory.setArmorItem(slot, broken ? Item.AIR : armor, true);
    }

    protected double calculateEnchantmentProtectionFactor(Item item, EntityDamageEvent source) {
        if (!item.hasEnchantments()) {
            return 0;
        }

        double epf = 0;

        if (item.applyEnchantments()) {
            for (Enchantment ench : item.getEnchantments()) {
                if(ench.canEnchant(item)) { //only apply enchantment when applicable to the item
                    epf += ench.getProtectionFactor(source);
                }
            }
        }

        return epf;
    }

    @Override
    public void setOnFire(int seconds) {
        int fireProtectionLevel = 0;

        for (Item armor : this.inventory.getArmorContents()) {
            Enchantment fireProtection = armor.getEnchantment(Enchantment.ID_PROTECTION_FIRE);

            if (fireProtection != null && fireProtection.getLevel() > 0) {
                fireProtectionLevel += fireProtection.getLevel();
            }
        }

        if (fireProtectionLevel >= 7) {
            return;
        }

        double reduction = Math.min(1.0, fireProtectionLevel * 0.15);
        seconds = (int) Math.ceil(seconds * (1.0 - reduction));

        if (seconds <= 0) {
            return;
        }

        super.setOnFire(seconds);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected boolean applyNameTag(@NotNull Player player, @NotNull Item item) {
        return false;
    }

    protected Item damageArmor(Item armor, Entity damager, EntityDamageEvent event) {
        if (armor.hasEnchantments()) {
            if (damager != null) {
                if (armor.applyEnchantments()) {
                    for (Enchantment enchantment : armor.getEnchantments()) {
                        enchantment.doPostAttack(damager, this);
                    }
                }
            }

            Enchantment durability = armor.getEnchantment(Enchantment.ID_DURABILITY);
            if (durability != null
                    && durability.getLevel() > 0
                    && (100 / (durability.getLevel() + 1)) <= Utils.random.nextInt(100)) {
                return armor;
            }
        }

        if (shouldDamageArmor(armor) &&
                event.getCause() != EntityDamageEvent.DamageCause.VOID &&
                event.getCause() != EntityDamageEvent.DamageCause.MAGIC &&
                event.getCause() != EntityDamageEvent.DamageCause.HUNGER &&
                event.getCause() != EntityDamageEvent.DamageCause.DROWNING &&
                event.getCause() != EntityDamageEvent.DamageCause.SUFFOCATION &&
                event.getCause() != EntityDamageEvent.DamageCause.SUICIDE &&
                event.getCause() != EntityDamageEvent.DamageCause.FIRE_TICK &&
                event.getCause() != EntityDamageEvent.DamageCause.FALL &&
                event.getCause() != EntityDamageEvent.DamageCause.SONIC_BOOM) {

            if (armor instanceof ItemShield) {
                armor.setDamage(armor.getDamage() + (event.getDamage() >= 3 ? (int) event.getDamage() + 1 : 0));
            } else {
                armor.setDamage(armor.getDamage() + Math.max(1, (int) (event.getDamage() / 4.0f)));
            }

            if (armor.getMaxDurability() > 0 && armor.getDamage() >= armor.getMaxDurability()) {
                getLevel().addSound(this, Sound.RANDOM_BREAK);
                return Item.get(BlockID.AIR, 0, 0);
            }
        }

        return armor;
    }

    public boolean shouldDamageArmor(Item armor) {
        if (armor.isUnbreakable() || armor.getMaxDurability() <= 0) return false;

        int min = armor.getDamageChanceMin();
        int max = armor.getDamageChanceMax();
        int chance = (min == max) ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        return ThreadLocalRandom.current().nextInt(100) < chance;
    }

    @Override
    public int getNetworkId() {
        return NETWORK_ID;
    }

    @Override
    public @NotNull String getIdentifier() {
        return PLAYER;
    }
}
