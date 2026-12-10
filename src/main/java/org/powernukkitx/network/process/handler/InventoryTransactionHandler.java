package org.powernukkitx.network.process.handler;

import org.powernukkitx.AdventureSettings;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntitySpawnable;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.entity.item.EntityArmorStand;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.event.player.PlayerDropItemEvent;
import org.powernukkitx.event.player.PlayerHackDetectedEvent;
import org.powernukkitx.event.player.PlayerInteractEntityEvent;
import org.powernukkitx.event.player.PlayerInteractEvent;
import org.powernukkitx.event.player.PlayerKickEvent;
import org.powernukkitx.inventory.HumanInventory;
import org.powernukkitx.inventory.InventoryHolder;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemBlock;
import org.powernukkitx.item.ItemFireworkRocket;
import org.powernukkitx.item.ItemMace;
import org.powernukkitx.item.ItemSpear;
import org.powernukkitx.item.customitem.ItemDataDriven;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.GameRule;
import org.powernukkitx.level.Sound;
import org.powernukkitx.level.vibration.VibrationEvent;
import org.powernukkitx.level.vibration.VibrationType;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.BlockVector3;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorFlags;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.InventorySourceFlags;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.InventorySourceType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.ItemReleaseActionType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.ItemUseActionType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.ItemUseOnActorActionType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.data.InventoryTransactionDataType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.data.ItemReleaseInventoryTransaction;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.data.ItemUseInventoryTransaction;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.data.ItemUseOnActorInventoryTransaction;
import org.cloudburstmc.protocol.bedrock.packet.InventoryTransactionPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import lombok.extern.slf4j.Slf4j;

/**
 * @author Kaooot
 */
@Slf4j
public class InventoryTransactionHandler implements PacketHandler<InventoryTransactionPacket> {

    @Override
    public void handle(InventoryTransactionPacket packet, PlayerSessionHolder holder, Server server) {
        final PlayerHandle playerHandle = holder.getPlayerHandle();
        Player player = playerHandle.player;
        final var transaction = packet.getTransaction();
        if (transaction == null || !player.spawned) {
            return;
        }

        if (!player.isAlive()) {
            // The client may have placed a block before it learned it died, so undo its prediction
            if (transaction instanceof ItemUseInventoryTransaction itemUse && itemUse.getActionType() == ItemUseActionType.PLACE) {
                resyncPlace(player, itemUse);
            }
            return;
        }

        if (transaction.getType().equals(InventoryTransactionDataType.ITEM_USE)) {
            handleUseItem(playerHandle, (ItemUseInventoryTransaction) transaction);
        } else if (transaction.getType().equals(InventoryTransactionDataType.ITEM_USE_ON_ACTOR)) {
            handleUseItemOnEntity(playerHandle, (ItemUseOnActorInventoryTransaction) transaction);
        } else if (transaction.getType().equals(InventoryTransactionDataType.ITEM_RELEASE)) {
            try {
                final ItemReleaseInventoryTransaction releaseInventoryTransaction =
                        (ItemReleaseInventoryTransaction) transaction;
                ItemReleaseActionType type = releaseInventoryTransaction.getActionType();
                final Item itemFromNetwork = Item.fromNetwork(releaseInventoryTransaction.getItem());
                if (type.equals(ItemReleaseActionType.RELEASE)) {
                    int lastUseTick = player.getLastUseTick(itemFromNetwork.getId());
                    if (lastUseTick != -1) {
                        Item item = player.getInventory().getItemInMainHand();

                        int ticksUsed = player.getLevel().getTick() - lastUseTick;
                        if (item.isEdible() && ticksUsed >= item.getUsingTicks()) {
                            if (item.onUse(player, ticksUsed)) {
                                item.afterUse(player);
                            }
                        } else if (!item.onRelease(player, ticksUsed)) {
                            player.getInventory().sendContents(player);
                        }

                        player.clearLastUsedItem();
                    } else {
                        player.getInventory().sendContents(player);
                    }
                } else {
                    log.debug("Unexpected release item action consume from {}", player.getName());
                }
            } finally {
                player.clearLastUsedItem();
            }
        } else if (transaction.getType().equals(InventoryTransactionDataType.NORMAL)) {
            // looks like an action index swap for u3
            if (transaction.getActions().getActions().size() == 2 &&
                    transaction.getActions().getActions().get(1).getSource().getSourceType().equals(InventorySourceType.WORLD_INTERACTION) &&
                    (transaction.getActions().getActions().get(1).getSource().getBitFlags() == null ||
                            transaction.getActions().getActions().get(1).getSource().getBitFlags().equals(InventorySourceFlags.NO_FLAG)) &&
                    transaction.getActions().getActions().getFirst().getSource().getSourceType().equals(InventorySourceType.CONTAINER_INVENTORY) &&
                    (transaction.getActions().getActions().getFirst().getSource().getBitFlags() == null ||
                            transaction.getActions().getActions().getFirst().getSource().getBitFlags().equals(InventorySourceFlags.NO_FLAG))) { //handle throw hotbar item for player
                final int slot = transaction.getActions().getActions().getFirst().getSlot();
                final int count = Math.min(transaction.getActions().getActions().get(1).getToItem().getCount(), player.getInventory().getItem(slot).getCount());
                dropHotBarItemForPlayer(slot, count, player);
            }
        }
    }

    private static void dropHotBarItemForPlayer(int hotbarSlot, int dropCount, Player player) {
        final HumanInventory inventory = player.getInventory();
        Item item = inventory.getItem(hotbarSlot);
        if (item.isNull()) return;

        int c = item.getCount() - dropCount;
        if (c < 0) {
            player.getInventory().sendContents(player);
            log.warn("cannot drop more items than the current amount!");
            return;
        }

        PlayerDropItemEvent ev;
        player.getServer().getPluginManager().callEvent(ev = new PlayerDropItemEvent(player, item));
        if (ev.isCancelled()) {
            player.getInventory().sendContents(player);
            return;
        }

        if (c == 0) {
            inventory.clear(hotbarSlot);
        } else {
            item.setCount(c);
            inventory.setItem(hotbarSlot, item);
        }
        item.setCount(dropCount);
        player.dropItem(item);
    }

    private void handleUseItemOnEntity(@NotNull PlayerHandle playerHandle, @NotNull ItemUseOnActorInventoryTransaction transaction) {
        Player player = playerHandle.player;
        Entity target = player.level.getEntity(transaction.getRuntimeId());
        if (target == null) {
            return;
        }
        ItemUseOnActorActionType type = transaction.getActionType();
        if (player.getInventory().getHeldItemIndex() != transaction.getSlot()) {
            player.getInventory().equipItem(transaction.getSlot());
        }
        final Item itemFromNetwork = Item.fromNetwork(transaction.getItem());
        if (!itemFromNetwork.equalsExact(player.getInventory().getItemInMainHand())) {
            player.getInventory().sendHeldItem(player);
        }
        Item item = player.getInventory().getItemInMainHand();
        if (type.equals(ItemUseOnActorActionType.INTERACT)) {
            if (!player.canInteract(target, player.isCreative() ? 8 : 5)) {
                return;
            }
            PlayerInteractEntityEvent playerInteractEntityEvent = new PlayerInteractEntityEvent(player, target, item, Vector3.fromNetwork(transaction.getFromPosition()));
            if (player.isSpectator() || (player.getDataFlag(ActorFlags.SILENT) && !(target instanceof InventoryHolder)))
                playerInteractEntityEvent.setCancelled();
            playerHandle.setInteract();
            player.getServer().getPluginManager().callEvent(playerInteractEntityEvent);
            if (playerInteractEntityEvent.isCancelled()) {
                return;
            }
            if (!(target instanceof EntityArmorStand)) {
                player.level.getVibrationManager().callVibrationEvent(new VibrationEvent(target, target.getLocation(), VibrationType.ENTITY_INTERACT));
            } else {
                player.level.getVibrationManager().callVibrationEvent(new VibrationEvent(target, target.getLocation(), VibrationType.EQUIP));
            }
            if (target.onInteract(player, item, Vector3.fromNetwork(transaction.getFromPosition())) && (player.isSurvival() || player.isAdventure())) {
                boolean forceSetSlot = false;

                if (item.isTool()) {
                    if (item.useOn(target) && item.getDamage() >= item.getMaxDurability()) {
                        player.getLevel().addSound(player, Sound.RANDOM_BREAK);
                        item = new ItemBlock(Block.get(BlockID.AIR));
                    }
                } else if (item.isFilledBucketItem()) {
                    item = Item.get(Item.BUCKET);
                    forceSetSlot = true;
                } else {
                    if (item.count > 1) {
                        item.count--;
                    } else {
                        item = new ItemBlock(Block.get(BlockID.AIR));
                    }
                }

                if (forceSetSlot || item.isNull() || Objects.equals(player.getInventory().getItemInMainHand().getId(), item.getId())) {
                    player.getInventory().setItem(transaction.getSlot(), item);
                } else {
                    logTriedToSetButHadInHand(playerHandle, item, player.getInventory().getItemInMainHand());
                }
            } else {
                //Otherwise nametag still gets consumed on client side
                player.getInventory().sendContents(player);
            }
        } else if (type.equals(ItemUseOnActorActionType.ATTACK)) {
            if (target instanceof Player && !player.getAdventureSettings().get(AdventureSettings.Type.ATTACK_PLAYERS)
                    || !(target instanceof Player) && !player.getAdventureSettings().get(AdventureSettings.Type.ATTACK_MOBS))
                return;
            if (target.runtimeId() == player.runtimeId()) {
                PlayerHackDetectedEvent event = new PlayerHackDetectedEvent(player, PlayerHackDetectedEvent.HackType.INVALID_PVP);
                player.getServer().getPluginManager().callEvent(event);

                if (event.isKick())
                    player.kick(PlayerKickEvent.Reason.INVALID_PVP, "Attempting to attack yourself");

                log.warn("{} tried to attack oneself", player.getName());
                return;
            }
            if (!player.canInteract(target, player.isCreative() ? 8 : 5)) {
                return;
            } else if (target instanceof Player targetPlayer
                    && (targetPlayer.isCreative() || !player.getServer().getSettings().gameplaySettings().pvp())) {
                return;
            }

            player.interruptShieldBlockingForAttack();

            // Bedrock: a spear's left click is its jab, an area attack that hits every valid target in the cone.
            if (item instanceof ItemSpear spear) {
                float spearSpeed = player.getRiding() != null
                        ? (float) player.getRiding().getMotion().length()
                        : player.getMovementSpeed();
                spear.onSpearStab(player, spearSpeed, target);
                return;
            }

            float itemDamage = item.getAttackDamage(player);
            Enchantment[] enchantments = item.getEnchantments();
            if (item.applyEnchantments()) {
                for (Enchantment enchantment : enchantments) {
                    itemDamage += enchantment.getDamageBonus(target, player);
                }
            }
            Map<EntityDamageEvent.DamageModifier, Float> damage = new EnumMap<>(EntityDamageEvent.DamageModifier.class);
            damage.put(EntityDamageEvent.DamageModifier.BASE, itemDamage);
            float knockBack = 0.3f;
            if (player.isSprinting()) {
                knockBack += 0.09f;
            }
            EntityDamageByEntityEvent entityDamageByEntityEvent = new EntityDamageByEntityEvent(player, target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, damage, knockBack, item.applyEnchantments() ? enchantments : null);
            entityDamageByEntityEvent.setBreakShield(item.canBreakShield());
            if (player.isSpectator()) entityDamageByEntityEvent.setCancelled();
            if ((target instanceof Player) && !player.level.getGameRules().getBoolean(GameRule.PVP)) {
                entityDamageByEntityEvent.setCancelled();
            }

            //lastAttackEntity
            if (!entityDamageByEntityEvent.isCancelled()) {
                playerHandle.setLastAttackEntity(entityDamageByEntityEvent.getEntity());
            }
            if (target instanceof EntityLiving living) {
                living.preAttack(player);
            }
            try {
                if (!target.attack(entityDamageByEntityEvent)) {
                    if (item.isTool() && player.isSurvival()) {
                        player.getInventory().sendContents(player);
                    }
                    return;
                }
            } finally {
                if (target instanceof EntityLiving living) {
                    living.postAttack(player);
                }
            }
            if (target instanceof EntityLiving && (player.isSurvival() || player.isAdventure())) {
                player.getFoodData().exhaust(0.1);
            }
            if (item instanceof ItemMace mace) {
                mace.onPostAttack(target, itemDamage);
            }
            if (item.isTool() && (player.isSurvival() || player.isAdventure())) {
                if (item.useOn(target) && item.getDamage() >= item.getMaxDurability()) {
                    player.getLevel().addSound(player, Sound.RANDOM_BREAK);
                    player.getInventory().setItem(transaction.getSlot(), Item.AIR);
                } else {
                    if (item.isNull() || Objects.equals(player.getInventory().getItemInMainHand().getId(), item.getId())) {
                        player.getInventory().setItem(transaction.getSlot(), item);
                    } else {
                        logTriedToSetButHadInHand(playerHandle, item, player.getInventory().getItemInMainHand());
                    }
                }
            }
        }
    }

    private void resyncPlace(@NotNull Player player, @NotNull ItemUseInventoryTransaction transaction) {
        player.getInventory().sendSlot(transaction.getSlot(), player);
        BlockVector3 blockVector = BlockVector3.fromNetwork(transaction.getPosition());
        if (blockVector.distanceSquared(player) > 10000) {
            return;
        }
        Block target = player.level.getBlock(blockVector.asVector3());
        Block block = target.getSide(BlockFace.fromIndex(transaction.getFace()));
        player.level.resyncBlocksFor(player, target, block);
    }

    private void handleUseItem(@NotNull PlayerHandle playerHandle, @NotNull ItemUseInventoryTransaction transaction) {
        Player player = playerHandle.player;
        BlockVector3 blockVector = BlockVector3.fromNetwork(transaction.getPosition());
        BlockFace face = BlockFace.fromIndex(transaction.getFace());
        ItemUseActionType type = transaction.getActionType();
        if (player.getInventory().getHeldItemIndex() != transaction.getSlot()) {
            player.getInventory().equipItem(transaction.getSlot());
        }
        switch (type) {
            case PLACE -> {
                final Item itemInHandNet = Item.fromNetwork(transaction.getItem());
                if (!itemInHandNet.canBeActivated()) player.setDataFlag(ActorFlags.USING_ITEM, false);
                if (player.canInteract(blockVector.add(0.5, 0.5, 0.5))) {
                    if (player.isCreative()) {
                        Item i = player.getInventory().getItemInMainHand();
                        if (player.level.useItemOn(blockVector.asVector3(), i, face, transaction, player) != null) {
                            return;
                        }
                    } else if (player.getInventory().getItemInMainHand().equals(itemInHandNet, true, false)) {
                        Item i = player.getInventory().getItemInMainHand();
                        Item oldItem = i.clone();
                        //TODO: Implement adventure mode checks
                        if ((i = player.level.useItemOn(blockVector.asVector3(), i, face, transaction, player)) != null) {
                            if (!i.equals(oldItem) || i.getCount() != oldItem.getCount()) {
                                if (Objects.equals(oldItem.getId(), i.getId()) || i.isNull()) {
                                    player.getInventory().setItem(transaction.getSlot(), i);
                                } else {
                                    logTriedToSetButHadInHand(playerHandle, i, oldItem);
                                }
                                player.getInventory().sendSlot(transaction.getSlot(), player.getViewers().values());
                            }
                            return;
                        }
                    }
                }
                resyncPlace(player, transaction);
            }
            case USE -> {
                Item item;
                Item useItemDataItem = Item.fromNetwork(transaction.getItem());
                Item serverItemInHand = player.getInventory().getItemInMainHand();
                Vector3 directionVector = player.getDirectionVector();
                // Removes Damage Tag that the client adds, but we do not store.
                if (useItemDataItem.hasNbt() && (!serverItemInHand.hasNbt() || !serverItemInHand.getNbt().contains("Damage"))) {
                    if (useItemDataItem.getNbt().contains("Damage")) {
                        useItemDataItem.setNbt(useItemDataItem.getNbt().remove("Damage"));
                    }
                }

                if (player.isCreative()) {
                    item = serverItemInHand;
                } else if (!serverItemInHand.equals(useItemDataItem)) {
                    player.getServer().getLogger().debug("Item received did not match item in hand."); //Client seems to send multiple packets with the same durability.
                    player.getInventory().sendHeldItem(player);
                    return;
                } else {
                    item = serverItemInHand;
                }
                PlayerInteractEvent interactEvent = new PlayerInteractEvent(player, item.clone(), directionVector, face, PlayerInteractEvent.Action.RIGHT_CLICK_AIR);
                player.getServer().getPluginManager().callEvent(interactEvent);
                playerHandle.setInteract();
                if (interactEvent.isCancelled()) {
                    if (interactEvent.getItem() != null && interactEvent.getItem().isWearable()) {
                        player.getInventory().sendArmorContents(player);
                    }
                    // Client predicts the elytra boost locally, so we resync its motion to undo it
                    if (interactEvent.getItem() instanceof ItemFireworkRocket && player.isGliding()) {
                        player.setMotion(player.getMotion());
                    }
                    player.getInventory().sendSlot(transaction.getSlot(), player);
                    return;
                }
                if (item.onClickAir(player, directionVector)) {
                    if (!player.isCreative()) {
                        if (item.isNull() || Objects.equals(player.getInventory().getItemInMainHand().getId(), item.getId())) {
                            player.getInventory().setItem(transaction.getSlot(), item);
                        } else {
                            logTriedToSetButHadInHand(playerHandle, item, player.getInventory().getItemInMainHand());
                        }
                    }
                    if (!player.isUsingItem(item.getId())) {
                        player.setLastUsedItem(item);
                        if (item.getUsingTicks() <= 0) {
                            if (item.onUse(player, 0)) {
                                item.afterUse(player);
                            }
                            player.clearLastUsedItem();
                            return;
                        }
                        return;
                    }

                    Item lastUsedItem = player.getLastUsedItem();
                    int ticksUsed = player.getLevel().getTick() - player.getLastUseTick(lastUsedItem.getId());
                    if (lastUsedItem.onUse(player, ticksUsed)) {
                        lastUsedItem.afterUse(player);
                        player.clearLastUsedItem();
                    }
                }
            }
            case DESTROY -> {
                //Creative mode use PlayerActionPacket.ACTION_CREATIVE_PLAYER_DESTROY_BLOCK
                if (player.isCreative()) {
                    return;
                }
                player.resetInventory();
                Item i = player.getInventory().getItemInMainHand();
                Item oldItem = i.clone();
                if (player.isSurvival() || player.isAdventure()) {
                    if (player.canInteract(blockVector.add(0.5, 0.5, 0.5), 7) && (i = player.level.useBreakOn(blockVector.asVector3(), face, i, player, true)) != null) {
                        player.getFoodData().exhaust(0.005);
                        if (!i.equals(oldItem) || i.getCount() != oldItem.getCount()) {
                            if (Objects.equals(oldItem.getId(), i.getId()) || i.isNull()) {
                                player.getInventory().setItem(transaction.getSlot(), i);
                            } else {
                                logTriedToSetButHadInHand(playerHandle, i, oldItem);
                            }
                            player.getInventory().sendSlot(transaction.getSlot(), player.getViewers().values());
                        }
                        return;
                    }
                }
                player.getInventory().sendContents(player);
                if (blockVector.distanceSquared(player) < 10000) {
                    Block target = player.level.getBlock(blockVector.asVector3());
                    player.level.sendBlocks(new Player[]{player}, new Block[]{target}, UpdateBlockPacket.FLAG_ALL_PRIORITY, 0);

                    BlockEntity blockEntity = player.level.getBlockEntity(blockVector.asVector3());
                    if (blockEntity instanceof BlockEntitySpawnable) {
                        ((BlockEntitySpawnable) blockEntity).spawnTo(player);
                    }
                }
            }
            case USE_AS_ATTACK -> {
                Item item;
                Item useItemDataItem = Item.fromNetwork(transaction.getItem());
                Item serverItemInHand = player.getInventory().getItemInMainHand();
                Vector3 directionVector = player.getDirectionVector();
                // Removes Damage Tag that the client adds, but we do not store.
                if (useItemDataItem.hasNbt() && (!serverItemInHand.hasNbt() || !serverItemInHand.getNbt().contains("Damage"))) {
                    if (useItemDataItem.getNbt().contains("Damage")) {
                        useItemDataItem.getNbt().remove("Damage");
                    }
                }

                if (player.isCreative()) {
                    item = serverItemInHand;
                } else if (!serverItemInHand.equals(useItemDataItem)) {
                    player.getServer().getLogger().debug("Item received did not match item in hand.");
                    player.getInventory().sendHeldItem(player);
                    return;
                } else {
                    item = serverItemInHand;
                }

                PlayerInteractEvent interactEvent = new PlayerInteractEvent(player, item.clone(), directionVector, face, PlayerInteractEvent.Action.RIGHT_CLICK_AIR);
                player.getServer().getPluginManager().callEvent(interactEvent);
                playerHandle.setInteract();

                if (interactEvent.isCancelled()) {
                    player.getInventory().sendSlot(transaction.getSlot(), player);
                    return;
                }

                if (item instanceof ItemDataDriven dataDriven) {
                    dataDriven.pierce(player);
                    return;
                }
                if (!(item instanceof ItemSpear spear)) {
                    return;
                }

                float spearSpeed = player.getRiding() != null
                        ? (float) player.getRiding().getMotion().length()
                        : player.getMovementSpeed();
                spear.onSpearStab(player, spearSpeed);
            }
            default -> log.debug("{} sent invalid item use action type {}", player.getName(), type);
        }
    }

    private void logTriedToSetButHadInHand(PlayerHandle playerHandle, Item tried, Item had) {
        log.debug("Tried to set item {} but {} had item {} in their hand slot", tried.getId(), playerHandle.getUsername(), had.getId());
    }
}
