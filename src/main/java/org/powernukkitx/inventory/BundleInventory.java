package org.powernukkitx.inventory;

import org.powernukkitx.Player;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemBundle;
import org.powernukkitx.item.StorageItem;
import org.powernukkitx.item.customitem.ItemDataDriven;
import org.powernukkitx.math.AtomicIntIncrementSupplier;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.utils.ItemHelper;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.InternalApi;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerEnumName;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName;
import org.cloudburstmc.protocol.bedrock.packet.InventoryContentPacket;

import java.util.Map;
import java.util.TreeMap;

@Slf4j
public class BundleInventory extends BaseInventory {

    private static final int MAX_FILL = 64;
    private static final AtomicIntIncrementSupplier BUNDLE_ID_INCREMENT = new AtomicIntIncrementSupplier(0, 1);

    public BundleInventory(ItemBundle holder) {
        this((StorageItem) holder);
    }

    /**
     * @param holder the item the stored items are inside, whose NBT they are read from
     */
    public BundleInventory(StorageItem holder) {
        super(holder, ContainerType.NONE, 64);
        this.holder = holder;
        CompoundTag tag = holder.getOrCreateNbt();
        tag.putInt("bundle_id", BUNDLE_ID_INCREMENT.getAsInt());
        if (!tag.containsList("storage_item_component_content")) {
            tag.putList("storage_item_component_content", new ListTag<CompoundTag>());
        }

        ListTag<CompoundTag> list = tag.getList("storage_item_component_content", CompoundTag.class);
        for (CompoundTag compound : list.getAll()) {
            Item item = ItemHelper.read(compound);
            this.setItemInternal(compound.getByte("Slot"), item);
        }
        holder.setNbt(tag);
    }

    @Override
    public boolean setItem(int index, Item item) {
        return super.setItem(index, item, true);
    }

    @Override
    public boolean setItem(int index, Item item, boolean send) {
        if (!item.isNull() && (index >= getHolder().getMaxStorageSlots() || !getHolder().canStore(item)
                || item instanceof ItemDataDriven dataDriven && dataDriven.getStorageWeight() == 0)) {
            return false;
        }
        Item previous = getUnclonedItem(index);
        int previousWeight = previous.isNull() ? 0 : getWeight(previous);
        int newWeight = getWeight() - previousWeight + getWeight(item);
        if (newWeight > getHolder().getMaxStorageWeight()) {
            log.warn("Tried to overfill bundle! {}", newWeight);
            return false;
        }
        if (super.setItem(index, item, send)) {
            getHolder().saveNBT();
            return true;
        }
        return false;
    }

    @Override
    public boolean clear(int index) {
        return this.clear(index, true);
    }

    @Override
    public boolean clear(int index, boolean send) {
        if (super.clear(index, send)) {
            compactContents();
            getHolder().saveNBT();
            return true;
        } else return false;
    }

    private void compactContents() {
        synchronized (slots) {
            Map<Integer, Item> contents = new TreeMap<>(slots);
            slots.clear();
            int index = 0;
            for (Item item : contents.values()) {
                if (!item.isNull()) {
                    slots.put(index++, item);
                }
            }
        }
    }

    /**
     * A stored storage item weighs 4 plus what it stores; a pack item with
     * {@code minecraft:storage_weight_modifier} weighs that much per item; any other item weighs its share
     * of a stack of 64.
     */
    protected int getWeight(Item item) {
        if (item instanceof StorageItem storage) {
            return ((BundleInventory) storage.getInventory()).getWeight() + 4;
        }
        if (item instanceof ItemDataDriven dataDriven && dataDriven.getStorageWeight() > 0) {
            return dataDriven.getStorageWeight() * item.getCount();
        }
        return (MAX_FILL / item.getMaxStackSize()) * item.getCount();
    }

    public int getWeight() {
        int weight = 0;
        for (Item item : getContents().values()) {
            weight += getWeight(item);
        }
        return weight;
    }

    @Override
    public void sendContents(Player... players) {
        final InventoryContentPacket pk = new InventoryContentPacket();
        int contentSize = getNetworkContentSize();
        for (int i = 0; i < contentSize; i++) {
            pk.getSlots().add(this.getUnclonedItem(i).toNetwork());
        }
        pk.setStorageItem(this.getHolder().toNetwork());
        pk.setFullContainerName(
            new FullContainerName(ContainerEnumName.DYNAMIC_CONTAINER, this.getHolder().getBundleId())
        );

        for (Player player : players) {
            int id = ContainerId.CONTAINER_ID_REGISTRY;
            pk.setContainerId(id);
            player.sendPacket(pk);
        }
    }

    private int getNetworkContentSize() {
        return getContents().keySet().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
    }

    @Override
    public Map<Integer, ContainerEnumName> slotTypeMap() {
        Map<Integer, ContainerEnumName> map = super.slotTypeMap();
        for (int i = 0; i < getSize(); i++) {
            map.put(i, ContainerEnumName.DYNAMIC_CONTAINER);
        }
        return map;
    }

    /**
     * @return the item the stored items are inside
     */
    @Override
    public StorageItem getHolder() {
        return (StorageItem) holder;
    }

    @InternalApi
    public void setHolder(StorageItem storage) {
        holder = storage;
    }
}
