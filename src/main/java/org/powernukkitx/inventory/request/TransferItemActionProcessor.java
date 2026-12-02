package org.powernukkitx.inventory.request;

import org.cloudburstmc.protocol.bedrock.data.payload.common.RedactableString;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.net.ItemStackNetId;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.command.selector.args.impl.R;
import org.powernukkitx.inventory.CreativeOutputInventory;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.inventory.SmeltingInventory;
import org.powernukkitx.inventory.SoleInventory;
import org.powernukkitx.item.INBT;
import org.powernukkitx.item.Item;
import com.google.common.collect.Lists;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerEnumName;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TransferItemStackRequestAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponseContainerInfo;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponseSlotInfo;

import java.util.List;

import static org.powernukkitx.inventory.request.CraftCreativeActionProcessor.CRAFT_CREATIVE_KEY;

@Slf4j
public abstract class TransferItemActionProcessor<T extends TransferItemStackRequestAction> implements ItemStackRequestActionProcessor<T> {
    @Override
    public ActionResponse handle(T action, Player player, ItemStackRequestContext context) {
        var srcFCN = action.getSource().getFullContainerName();
        var dstFCN = action.getDestination().getFullContainerName();

        ContainerEnumName sourceSlotType = srcFCN.getContainerName();
        ContainerEnumName destinationSlotType = dstFCN.getContainerName();
        Integer dynamicSrc = srcFCN.getDynamicID();
        Integer dynamicDst = dstFCN.getDynamicID();

        Inventory source = NetworkMapping.getInventory(player, sourceSlotType, dynamicSrc);
        Inventory destination = NetworkMapping.getInventory(player, destinationSlotType, dynamicDst);

        int sourceSlot = source.fromNetworkSlot(action.getSource().getSlot());
        int sourceStackNetworkId = action.getSource().getStackNetworkId();
        int destinationSlot = destination.fromNetworkSlot(action.getDestination().getSlot());
        int destinationStackNetworkId = action.getDestination().getStackNetworkId();
        int count = action.getAmount();
        var sourItem = source.getUnclonedItem(sourceSlot);
        if (sourItem.isNull()) {
            log.debug("transfer an air item is not allowed");
            return context.error();
        }
        if (sourItem.isUsingNetId()) {
            if (validateStackNetworkId(sourItem.getNetId(), sourceStackNetworkId)) {
                log.warn("mismatch source stack network id!");
                return context.error();
            }
        }
        if (sourItem.getCount() < count) {
            log.warn("transfer an item that has not enough count is not allowed. Expected: {}, Actual: {}", sourItem.getCount(), count);
            return context.error();
        }

        if (context.has(CRAFT_CREATIVE_KEY) && (Boolean) context.get(CRAFT_CREATIVE_KEY)) {//If the player takes an item from creative mode, the destination is overridden directly
            if (source instanceof CreativeOutputInventory) {
                sourItem = sourItem.clone().autoAssignStackNetworkId();
                if (sourItem instanceof INBT inbt) {
                    inbt.onChange(destination);
                    sendSlotAfterResponse(destination, destinationSlot, player);
                }
                destination.setItem(destinationSlot, sourItem, false);
                return context.success(List.of(new ItemStackResponseContainerInfo(
                    destination.getContainerEnumName(destinationSlot),
                    Lists.newArrayList(
                        new ItemStackResponseSlotInfo(
                            destination.toNetworkSlot(destinationSlot),
                            destination.toNetworkSlot(destinationSlot),
                            sourItem.getCount(),
                            new ItemStackNetId(sourItem.getNetId()),
                            new RedactableString(sourItem.getCustomName(), ""),
                            sourItem.getDamage()
                        )
                    ),
                    action.getDestination().getFullContainerName()
                )));
            }
        }

        var destItem = destination.getUnclonedItem(destinationSlot);
        if (!destItem.isNull() && !destItem.equals(sourItem, true, true)) {
            log.warn("transfer an item to a slot that has a different item is not allowed");
            return context.error();
        }
        if (validateStackNetworkId(destItem.getNetId(), destinationStackNetworkId)) {
            log.warn("mismatch destination stack network id!");
            return context.error();
        }
        // An empty destination slot holds air, whose stack size says nothing about what is going in.
        int maxStackSize = Math.min(destItem.isNull() ? sourItem.getMaxStackSize() : destItem.getMaxStackSize(), destination.getMaxStackSize());
        if (destItem.getCount() + count > maxStackSize) {
            log.warn("destination stack size bigger than the max stack size!");
            return context.error();
        }

        Item resultSourItem;
        Item resultDestItem;
        // Not sending the source helps avoid drag distribution glitches for normal inventories.
        // HOWEVER: equipment containers (OFFHAND/ARMOR) must be sent, otherwise viewers won't get MobEquipment/MobArmor updates.
        boolean sendSource = sourceSlotType == ContainerEnumName.OFFHAND_CONTAINER || sourceSlotType == ContainerEnumName.ARMOR_CONTAINER;
        boolean sendDest = !(destination instanceof SoleInventory);

        if (sourItem.getCount() == count) { // first case：transfer all item
            Item newDest;
            if (!destItem.isNull()) {
                newDest = destItem.clone();
                newDest.setCount(destItem.getCount() + count);
            } else {
                if (source instanceof CreativeOutputInventory) {
                    sourItem = sourItem.clone().autoAssignStackNetworkId();
                    if (sourItem instanceof INBT) {
                        sendSlotAfterResponse(destination, destinationSlot, player);
                    }
                }
                newDest = sourItem;
            }

            if (!destination.setItem(destinationSlot, newDest, sendDest)) {
                return context.error();
            }

            if (!source.clear(sourceSlot, sendSource)) {
                destination.setItem(destinationSlot, destItem, sendDest);
                return context.error();
            }

            resultDestItem = destination.getItem(destinationSlot);
            resultSourItem = source.getItem(sourceSlot);

        } else {// second case：transfer a part of item
            Item newDest;
            if (!destItem.isNull()) {
                newDest = destItem.clone();
                newDest.setCount(destItem.getCount() + count);
            } else {
                newDest = sourItem.clone().autoAssignStackNetworkId();
                newDest.setCount(count);
            }

            if (!destination.setItem(destinationSlot, newDest, sendDest)) {
                return context.error();
            }

            resultSourItem = sourItem.clone();
            resultSourItem.setCount(resultSourItem.getCount() - count);

            if (!source.setItem(sourceSlot, resultSourItem, sendSource)) {
                destination.setItem(destinationSlot, destItem, sendDest);
                return context.error();
            }

            resultDestItem = destination.getItem(destinationSlot);
        }

        // Drop furnace experience when player takes item out of the result slot
        if (source instanceof SmeltingInventory inventory) {
            if (sourceSlot == SmeltingInventory.SLOT_RESULT && (sourItem.isNull() || sourItem.getCount() > 0)) {
                var holder = inventory.getHolder();
                holder.dropXp();
            }
        }

        var destItemStackResponseSlot =
            new ItemStackResponseContainerInfo(
                destination.getContainerEnumName(destinationSlot),
                Lists.newArrayList(
                    new ItemStackResponseSlotInfo(
                        destination.toNetworkSlot(destinationSlot),
                        destination.toNetworkSlot(destinationSlot),
                        resultDestItem.getCount(),
                        new ItemStackNetId(resultDestItem.getNetId()),
                        new RedactableString(resultDestItem.getCustomName(), ""),
                        resultDestItem.getDamage()
                    )
                ),
                action.getDestination().getFullContainerName()
            );
        // CREATED_OUTPUT does not require a source response
        if (source instanceof CreativeOutputInventory) {
            return context.success(List.of(destItemStackResponseSlot));
        } else {
            return context.success(List.of(
                new ItemStackResponseContainerInfo(
                    source.getContainerEnumName(sourceSlot),
                    Lists.newArrayList(
                        new ItemStackResponseSlotInfo(
                            source.toNetworkSlot(sourceSlot),
                            source.toNetworkSlot(sourceSlot),
                            resultSourItem.getCount(),
                            new ItemStackNetId(resultSourItem.getNetId()),
                            new RedactableString(resultSourItem.getCustomName(), ""),
                            resultSourItem.getDamage()
                        )
                    ),
                    action.getSource().getFullContainerName()
                ), destItemStackResponseSlot));
        }
    }

    /**
     * Sends the slot once the request is answered, because the response makes the client keep the NBT it
     * predicted for a created item.
     */
    private static void sendSlotAfterResponse(Inventory inventory, int slot, Player player) {
        Server.getInstance().getScheduler().scheduleTask(() -> inventory.sendSlot(slot, player));
    }
}
