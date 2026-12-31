package org.powernukkitx.registry;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import io.netty.util.internal.EmptyArrays;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeGroupInfoPayload;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeItemCategory;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeItemEntryPayload;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeItemNetId;
import org.jetbrains.annotations.NotNull;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.item.customitem.data.CreativeCategory;
import org.powernukkitx.item.customitem.data.CreativeGroup;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.MapParsingUtils;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/**
 * Allay Project 12/21/2023
 *
 * @author Cool_Loong
 */
@Slf4j
public class CreativeItemRegistry implements ItemID, IRegistry<Integer, Item, Item> {
    static final Int2ObjectLinkedOpenHashMap<Item> MAP = new Int2ObjectLinkedOpenHashMap<>();
    static final Int2ObjectOpenHashMap<Item> INTERNAL_DIFF_ITEM = new Int2ObjectOpenHashMap<>();
    static final AtomicBoolean isLoad = new AtomicBoolean(false);
    private static volatile boolean enabled = true;

    static final ObjectLinkedOpenHashSet<CreativeGroupInfoPayload> GROUPS = new ObjectLinkedOpenHashSet<>();
    public static final ObjectLinkedOpenHashSet<CreativeItemEntryPayload> ITEM_DATA = new ObjectLinkedOpenHashSet<>();
    public static final Map<String, String> ITEM_GROUP_MAP = new HashMap<>();
    /**
     * Custom items an item catalog lists outside any group, to the category whose ungrouped items they join.
     * Cleared once the creative inventory is finalised.
     */
    public static final Map<String, CreativeCategory> ITEM_CATEGORY_MAP = new HashMap<>();
    /**
     * Custom items in the order item catalogs list them, as positions starting at 0. Listed items keep this
     * order within their group; items no catalog lists follow them. Cleared once the creative inventory is
     * finalised.
     */
    public static final Map<String, Integer> ITEM_ORDER_MAP = new HashMap<>();
    public static final Set<String> CUSTOM_ITEM_IDENTIFIERS = new HashSet<>();
    static final Map<CreativeCategory, Map<String, Integer>> CATEGORY_GROUP_INDEX_MAP = new HashMap<>();
    private static final Map<String, BlockState> ITEM_BLOCK_STATES = new HashMap<>();

    // GROUPS is a set: compared by value, the unnamed groups would be merged
    static final class DistinctGroup extends CreativeGroupInfoPayload {
        @Override
        public boolean equals(Object o) {
            return this == o;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }

    public static int LAST_CONSTRUCTION_INDEX = -1;
    public static int LAST_EQUIPMENTS_INDEX = -1;
    public static int LAST_ITEMS_INDEX = -1;
    public static int LAST_NATURE_INDEX = -1;
    private static final Function<String, RuntimeException> CREATIVE_ITEMS_ERROR =
        field -> new IllegalArgumentException("Invalid creative_items data: " + field);

    @Override
    public void init() {
        if (isLoad.getAndSet(true))
            return;

        try (var input = CreativeItemRegistry.class.getClassLoader().getResourceAsStream("gamedata/kaooot/creative_items.json");
             InputStreamReader reader = new InputStreamReader(input)) {
            Map<String, Object> data = new Gson().fromJson(reader, new TypeToken<Map<String, Object>>() {
            }.getType());
            List<Map<String, Object>> groups = MapParsingUtils.stringObjectMapList(data.get("groups"), "groups", CREATIVE_ITEMS_ERROR);
            int index = 0;
            for (Map<String, Object> tag : groups) {
                int creativeCategory = ((Number) tag.getOrDefault("creative_category", 0)).intValue();
                String name = (String) tag.get("name");
                Map iconMap = (Map) tag.get("icon");
                Item icon = Item.get((String) iconMap.get("id"));
                CreativeGroupInfoPayload group = new DistinctGroup();
                group.setCreativeCategory(CreativeItemCategory.values()[creativeCategory]);
                group.setName(name);
                group.setGroupIconItem(icon.toNetwork());
                GROUPS.add(group);

                CreativeCategory category = CreativeCategory.fromID(creativeCategory);
                CATEGORY_GROUP_INDEX_MAP.computeIfAbsent(category, k -> new HashMap<>());
                CATEGORY_GROUP_INDEX_MAP.get(category).put(name, index);
                index++;
            }
            CreativeItemRegistry.LAST_CONSTRUCTION_INDEX = getLastGroupIndexFrom("CONSTRUCTION");
            CreativeItemRegistry.LAST_EQUIPMENTS_INDEX = getLastGroupIndexFrom("EQUIPMENT");
            CreativeItemRegistry.LAST_ITEMS_INDEX = getLastGroupIndexFrom("ITEMS");
            CreativeItemRegistry.LAST_NATURE_INDEX = getLastGroupIndexFrom("NATURE");

            List<Map<String, Object>> items = MapParsingUtils.stringObjectMapList(data.get("items"), "items", CREATIVE_ITEMS_ERROR);
            for (int i = 0; i < items.size(); i++) {
                Map<String, Object> tag = items.get(i);
                int damage = ((Number) tag.getOrDefault("damage", 0)).intValue();
                int groupIndex = ((Number) tag.getOrDefault("group_index", -1)).intValue();
                byte[] nbt = tag.containsKey("nbt_b64") ? Base64.getDecoder().decode(tag.get("nbt_b64").toString()) : EmptyArrays.EMPTY_BYTES;
                String name = tag.get("id").toString();
                // the dump can carry education blocks, which are not registered unless education is on
                if (BlockRegistry.shouldSkip(name)) {
                    continue;
                }
                Item item = Item.get(name, damage, 1, nbt, false);
                item.setNbtBytes(nbt);
                if (item.isNull() || (item.isBlock() && item.getBlockUnsafe().isAir())) {
                    item = Item.AIR;
                    log.warn("load creative item {} damage {} is null", name, damage);
                }
                var isBlock = tag.containsKey("block_state_b64");
                if (isBlock) {
                    byte[] blockTag = Base64.getDecoder().decode(tag.get("block_state_b64").toString());
                    NbtMap blockCompoundTag;
                    try (var inputStream = new ByteArrayInputStream(blockTag);
                         var nbtInputStream = NbtUtils.createReaderLE(inputStream)) {
                        blockCompoundTag = (NbtMap) nbtInputStream.readTag();
                    }
                    int blockHash = blockCompoundTag.getInt("network_id");
                    BlockState block = Registries.BLOCKSTATE.get(blockHash);
                    if (block == null) {
                        item = Item.AIR;
                        log.warn("load creative item {} blockHash {} is null", name, blockHash);
                    } else {
                        item.setBlockUnsafe(block.toBlock());
                        ITEM_BLOCK_STATES.put(name + "#" + damage, block);

                        Item updateDamage = block.toBlock().toItem();
                        if (updateDamage.getDamage() != 0) {
                            item.setDamage(updateDamage.getDamage());
                        }
                    }
                } else {
                    INTERNAL_DIFF_ITEM.put(i, item.clone());
                    item.setBlockUnsafe(null);
                }

                final CreativeItemEntryPayload entryPayload = new CreativeItemEntryPayload();
                entryPayload.setCreativeNetId(new CreativeItemNetId(i));
                entryPayload.setItemInstance(item.toNetwork());
                entryPayload.setGroupIndex(groupIndex);

                ITEM_DATA.add(entryPayload);
                register(i, item);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (RegisterException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Get the index of the specified item in {@link CreativeItemRegistry}
     *
     * @param item specified item
     * @return Unable to find return -1
     */
    public int getCreativeItemIndex(Item item) {
        for (int i = 0; i < MAP.size(); i++) {
            if (item.equals(MAP.get(i), !item.isTool())) {
                return i;
            }
        }
        return -1;
    }

    @NotNull
    public Item getCreativeItem(int index) {
        if (INTERNAL_DIFF_ITEM.containsKey(index)) {
            return INTERNAL_DIFF_ITEM.get(index);
        }
        return (index >= 0 && index < MAP.size()) ? MAP.get(index) : Item.AIR;
    }

    /**
     * Cancel the Creative of items in the backpack in Creative mode
     */
    public void clearCreativeItems() {
        MAP.clear();
        INTERNAL_DIFF_ITEM.clear();
    }

    /**
     * Get all creative items
     */
    public Item[] getCreativeItems() {
        return MAP.values().toArray(Item[]::new);
    }

    /**
     * Add an item to {@link CreativeItemRegistry}
     */
    public void addCreativeItem(Item item) {
        if (!enabled) return;
        int i = MAP.lastIntKey();
        try {
            CUSTOM_ITEM_IDENTIFIERS.add(item.getItemDefinition().getIdentifier());
            this.register(i + 1, item.clone());
        } catch (RegisterException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Add an item to {@link CreativeItemRegistry} with a specific group index.
     */
    public void addCreativeItem(Item item, int groupIndex) {
        if (!enabled) return;
        int i = MAP.isEmpty() ? 0 : MAP.lastIntKey() + 1;
        try {
            CUSTOM_ITEM_IDENTIFIERS.add(item.getItemDefinition().getIdentifier());
            this.register(i, item.clone(), groupIndex);
        } catch (RegisterException e) {
            throw new RuntimeException(e);
        }
    }

    public BlockState getItemBlockState(String id, int damage) {
        BlockState state = ITEM_BLOCK_STATES.get(id + "#" + damage);

        if (state == null) {
            state = ITEM_BLOCK_STATES.get(id + "#0");
        }

        return state;
    }

    public int getCreativeItemGroupIndex(String id) {
        if (id == null || id.isEmpty()) {
            return CreativeItemRegistry.LAST_ITEMS_INDEX;
        }

        try {
            // 1. If we already resolved a group name for this item, use it
            String groupName = ITEM_GROUP_MAP.get(id);
            if (groupName != null && !groupName.isEmpty()) {
                for (Map<String, Integer> groupMap : CATEGORY_GROUP_INDEX_MAP.values()) {
                    Integer index = groupMap.get(groupName);
                    if (index != null) {
                        return index;
                    }
                }
            }

            // 2. Try resolving by direct group-name match (id == group)
            for (Map<String, Integer> groupMap : CATEGORY_GROUP_INDEX_MAP.values()) {
                Integer index = groupMap.get(id);
                if (index != null) {
                    return index;
                }
            }

        } catch (Exception e) {
            log.warn(
                "Failed to resolve creative group index for '{}': {}",
                id,
                e.getMessage()
            );
        }

        // 3. Final fallback (items tab tail)
        return CreativeItemRegistry.LAST_ITEMS_INDEX;
    }

    /**
     * Determines whether a block should be shown in the creative inventory <p>
     * based on its NBT "menu_category" tag.
     */
    public boolean shouldBeRegisteredBlock(@NotNull CompoundTag nbt) {
        if (nbt.contains("menu_category")) {
            CompoundTag menu = nbt.getCompound("menu_category");

            if (menu.contains("category")) {
                try {
                    CreativeCategory category = CreativeCategory.valueOf(menu.getString("category").toUpperCase());
                    return category != CreativeCategory.NONE;
                } catch (IllegalArgumentException e) {
                    log.warn("Invalid creative category in NBT: {}", e.getMessage());
                    return true;
                }
            }
        }
        return true;
    }

    /**
     * Determines if a custom item should be registered in creative inventory. <p>
     * Based on the `item_properties.creative_category` component.
     */
    public boolean shouldBeRegisteredItem(@NotNull CompoundTag nbt) {
        if (nbt.contains("components")) {
            CompoundTag components = nbt.getCompound("components");
            if (components.contains("item_properties")) {
                CompoundTag props = components.getCompound("item_properties");
                if (props.contains("creative_category")) {
                    int cat = props.getInt("creative_category");
                    return CreativeCategory.fromID(cat) != CreativeCategory.NONE;
                }
            }
        }
        return true;
    }

    /**
     * Whether an entry with the item's identifier is already listed. The identifier is read once: building
     * the item's definition converts its components to network NBT.
     */
    private static boolean isListed(Item item) {
        String identifier = item.getItemDefinition().getIdentifier();
        for (CreativeItemEntryPayload data : ITEM_DATA) {
            if (identifier.equals(data.getItemInstance().getDefinition().getIdentifier())) return true;
        }
        return false;
    }

    /**
     * Register a creative item and specify its group index directly.
     */
    public void register(Integer key, Item value, int groupIndex) throws RegisterException {
        if (!enabled) return;
        if (MAP.putIfAbsent(key, value) != null || isListed(value)) {
            return;
        }
        final CreativeItemEntryPayload entryPayload = new CreativeItemEntryPayload();
        entryPayload.setCreativeNetId(new CreativeItemNetId(MAP.isEmpty() ? 0 : MAP.lastIntKey()));
        entryPayload.setItemInstance(value.toCreativeNetwork());
        entryPayload.setGroupIndex(groupIndex);
        ITEM_DATA.add(entryPayload);
    }

    @Override
    public void register(Integer key, Item value) throws RegisterException {
        if (!enabled) return;
        if (MAP.putIfAbsent(key, value) != null || isListed(value)) {
            return;
            //throw new RegisterException("This creative item has already been registered with the identifier: " + key);
        } else {
            final CreativeItemEntryPayload entryPayload = new CreativeItemEntryPayload();
            entryPayload.setCreativeNetId(new CreativeItemNetId(MAP.isEmpty() ? 0 : MAP.lastIntKey()));
            entryPayload.setItemInstance(value.toCreativeNetwork());
            entryPayload.setGroupIndex(CreativeItemRegistry.LAST_ITEMS_INDEX);
            ITEM_DATA.add(entryPayload);
        }
    }


    /**
     * Swaps the item a creative entry hands out, keeping the entry's position, so an item can take over
     * the entry another item with the same identifier registered - a block's item form replaced by an
     * item definition, for instance.
     *
     * @param identifier the identifier of the entry to replace
     * @param item       the item the entry hands out from now on
     * @param groupIndex the group the entry is listed in from now on
     * @return false when no entry has the identifier, or the registry is disabled
     */
    public boolean replaceCreativeItem(@NotNull String identifier, @NotNull Item item, int groupIndex) {
        if (!enabled) return false;
        int index = -1;
        for (Int2ObjectMap.Entry<Item> entry : MAP.int2ObjectEntrySet()) {
            if (identifier.equals(entry.getValue().getId())) {
                index = entry.getIntKey();
                break;
            }
        }
        if (index == -1) return false;
        MAP.put(index, item.clone());
        INTERNAL_DIFF_ITEM.remove(index);
        List<CreativeItemEntryPayload> rebuilt = new ArrayList<>(ITEM_DATA.size());
        for (CreativeItemEntryPayload data : ITEM_DATA) {
            if (identifier.equals(data.getItemInstance().getDefinition().getIdentifier())) {
                CreativeItemEntryPayload payload = new CreativeItemEntryPayload();
                payload.setCreativeNetId(data.getCreativeNetId());
                payload.setItemInstance(item.toCreativeNetwork());
                payload.setGroupIndex(groupIndex);
                rebuilt.add(payload);
            } else {
                rebuilt.add(data);
            }
        }
        ITEM_DATA.clear();
        ITEM_DATA.addAll(rebuilt);
        return true;
    }

    /**
     * Remove a specified created item
     */
    public void removeCreativeItem(Item item) {
        int index = getCreativeItemIndex(item);
        if (index != -1) {
            int lastIntKey = MAP.lastIntKey();
            for (var i = index; i < lastIntKey; ++i) {
                MAP.put(i, MAP.get(i + 1));
            }
            MAP.remove(lastIntKey);
            INTERNAL_DIFF_ITEM.remove(index);
        }
    }

    public ObjectLinkedOpenHashSet<CreativeGroupInfoPayload> getCreativeGroups() {
        return GROUPS;
    }

    public ObjectLinkedOpenHashSet<CreativeGroupInfoPayload> getGroupList() {
        return GROUPS;
    }

    public ObjectLinkedOpenHashSet<CreativeItemEntryPayload> getCreativeItemData() {
        return ITEM_DATA;
    }

    /**
     * Detect if the item exists in the Creative backpack
     */
    public boolean isCreativeItem(Item item) {
        for (Item aCreative : INTERNAL_DIFF_ITEM.values()) {
            if (item.equals(aCreative, !item.isTool())) {
                return true;
            }
        }
        for (Item aCreative : MAP.values()) {
            if (item.equals(aCreative, !item.isTool())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Item get(Integer key) {
        if (INTERNAL_DIFF_ITEM.containsKey(key.intValue())) {
            return INTERNAL_DIFF_ITEM.get(key.intValue());
        }
        return MAP.get(key.intValue());
    }

    @Override
    public void trim() {
        MAP.trim();
        INTERNAL_DIFF_ITEM.trim();
    }

    @Override
    public void reload() {
        isLoad.set(false);
        MAP.clear();
        INTERNAL_DIFF_ITEM.clear();
        ITEM_BLOCK_STATES.clear();
        CUSTOM_ITEM_IDENTIFIERS.clear();
        if (enabled) {
            init();
        } else {
            initDisabled();
        }
    }

    /**
     * Whether the creative inventory registry is enabled. When disabled via
     * {@code gameplay-settings.enable-creative-inventory}, the registry is empty
     * and clients receive an empty creative inventory.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Initializes the registry in disabled state: no creative items or groups are
     * loaded, so clients receive an empty creative inventory. All lookups return
     * {@code null}/empty results.
     */
    public void initDisabled() {
        if (isLoad.getAndSet(true)) return;
        enabled = false;
        log.info("Creative inventory registry disabled by gameplay settings; clients will receive an empty creative inventory");
    }

    public int resolveGroupIndexFromBlockDefinition(String identifier, CompoundTag nbt) {
        if (nbt != null && nbt.contains("menu_category")) {
            CompoundTag menu = nbt.getCompound("menu_category");

            if (menu.contains("category")) {
                try {
                    String categoryStr = menu.getString("category");
                    CreativeCategory category = CreativeCategory.valueOf(categoryStr.toUpperCase());
                    Map<String, Integer> groupMap = CATEGORY_GROUP_INDEX_MAP.getOrDefault(category, Map.of());

                    if (menu.contains("group")) {
                        String groupName = menu.getString("group");
                        boolean noGroup = groupName == null || groupName.isBlank() || "NONE".equalsIgnoreCase(groupName);

                        if (!noGroup) {
                            CreativeItemRegistry.ITEM_GROUP_MAP.put(identifier, groupName);
                            Integer index = groupMap.get(groupName);
                            if (index != null) {
                                return index;
                            }
                        } else {
                            CreativeItemRegistry.ITEM_GROUP_MAP.remove(identifier);
                        }
                    }
                    return tailIndexForCategory(category);
                } catch (Exception e) {
                    log.warn("Invalid creative category/group in block definition NBT for '{}': {}", identifier, e.getMessage());
                }
            }
        }
        return CreativeItemRegistry.LAST_CONSTRUCTION_INDEX;
    }

    public int resolveGroupIndexFromGroupName(String identifier) {
        if (identifier == null || identifier.isEmpty()) {
            return CreativeItemRegistry.LAST_CONSTRUCTION_INDEX;
        }

        try {
            String groupName = identifier;

            // Search all categories for this group
            for (Map<String, Integer> groupMap : CATEGORY_GROUP_INDEX_MAP.values()) {
                Integer index = groupMap.get(groupName);
                if (index != null) {
                    return index;
                }
            }

            log.warn("Unknown creative group '{}'", groupName);
        } catch (Exception e) {
            log.warn(
                "Failed to resolve creative group index from group name '{}': {}",
                identifier,
                e.getMessage()
            );
        }

        return CreativeItemRegistry.LAST_CONSTRUCTION_INDEX;
    }


    public int resolveGroupIndexFromItemDefinition(String identifier, CompoundTag nbt) {
        if (nbt != null && nbt.contains("components")) {
            CompoundTag components = nbt.getCompound("components");

            if (components.contains("item_properties")) {
                CompoundTag itemProps = components.getCompound("item_properties");

                if (itemProps.contains("creative_category")) {
                    try {
                        int catId = itemProps.getInt("creative_category");
                        CreativeCategory category = CreativeCategory.fromID(catId);
                        if (category == CreativeCategory.NONE) {
                            return CreativeItemRegistry.LAST_ITEMS_INDEX;
                        }

                        Map<String, Integer> groupMap = CATEGORY_GROUP_INDEX_MAP.getOrDefault(category, Map.of());
                        String groupName = itemProps.contains("creative_group") ? itemProps.getString("creative_group") : "";
                        boolean noGroup = groupName == null || groupName.isBlank() || "NONE".equalsIgnoreCase(groupName);

                        if (!noGroup) {
                            CreativeItemRegistry.ITEM_GROUP_MAP.put(identifier, groupName);
                            Integer idx = groupMap.get(groupName);
                            if (idx != null) {
                                return idx;
                            }
                        } else {
                            CreativeItemRegistry.ITEM_GROUP_MAP.remove(identifier);
                        }
                        return tailIndexForCategory(category);
                    } catch (Exception e) {
                        log.warn("Invalid creative category/group in item definition NBT for '{}': {}", identifier, e.getMessage());
                    }
                }
            }
        }
        return CreativeItemRegistry.LAST_ITEMS_INDEX;
    }

    public int resolveGroupIndexForSpawnEgg(String identifier) {
        CreativeCategory category = CreativeCategory.NATURE;
        String groupName = CreativeGroup.MOB_EGGS.getGroupName();
        Map<String, Integer> groupMap = CATEGORY_GROUP_INDEX_MAP.getOrDefault(category, Map.of());
        Integer idx = groupMap.get(groupName);

        CreativeItemRegistry.ITEM_GROUP_MAP.put(identifier, groupName);

        if (idx != null) return idx;
        return getLastGroupIndexFrom(category.name());
    }

    public static int getLastGroupIndexFrom(String categoryName) {
        try {
            CreativeCategory category = CreativeCategory.valueOf(categoryName.toUpperCase());
            Map<String, Integer> groupMap = CreativeItemRegistry.CATEGORY_GROUP_INDEX_MAP.getOrDefault(category, Map.of());
            if (!groupMap.isEmpty()) {
                return groupMap.values().stream().mapToInt(i -> i).max().orElse(CreativeItemRegistry.LAST_ITEMS_INDEX);
            }
        } catch (IllegalArgumentException e) {
            log.warn("Invalid category '{}', cannot resolve last group index.", categoryName);
        }

        return CreativeItemRegistry.LAST_ITEMS_INDEX;
    }

    private static int tailIndexForCategory(CreativeCategory category) {
        return switch (category) {
            case CONSTRUCTION -> LAST_CONSTRUCTION_INDEX;
            case EQUIPMENT -> LAST_EQUIPMENTS_INDEX;
            case ITEMS -> LAST_ITEMS_INDEX;
            case NATURE -> LAST_NATURE_INDEX;
            default -> LAST_ITEMS_INDEX;
        };
    }

    void writeCache(DataOutputStream out) throws IOException {
        RegistryCache.writeCreativeGroups(out, GROUPS);
        out.writeInt(LAST_CONSTRUCTION_INDEX);
        out.writeInt(LAST_EQUIPMENTS_INDEX);
        out.writeInt(LAST_ITEMS_INDEX);
        out.writeInt(LAST_NATURE_INDEX);
        RegistryCache.writeCategoryGroupIndexMap(out, CATEGORY_GROUP_INDEX_MAP);

        List<CreativeItemEntryPayload> dataList = new ArrayList<>(ITEM_DATA);
        out.writeInt(MAP.size());
        int di = 0;
        for (var e : MAP.int2ObjectEntrySet()) {
            int index = e.getIntKey();
            Item item = e.getValue();
            int groupId = di < dataList.size() ? dataList.get(di).getGroupIndex() : -1;
            di++;

            out.writeInt(index);
            out.writeInt(groupId);

            if (item.isNull()) {
                out.writeUTF("");
            } else {
                out.writeUTF(item.getId());
                out.writeInt(item.getDamage());
                byte[] nbt = item.getNbtBytes();
                out.writeInt(nbt.length);
                if (nbt.length > 0) out.write(nbt);
                // hasBlock = true when the item had block_state data (not in INTERNAL_DIFF_ITEM)
                boolean hasBlock = !INTERNAL_DIFF_ITEM.containsKey(index) && !item.isNull();
                out.writeBoolean(hasBlock);
                if (hasBlock) {
                    out.writeInt(item.getBlockUnsafe().getBlockState().blockStateHash());
                }
            }
        }
    }

    void restoreCache(DataInputStream in) throws IOException {
        if (isLoad.getAndSet(true)) return;

        List<CreativeGroupInfoPayload> groups = RegistryCache.readCreativeGroups(in);
        GROUPS.addAll(groups);

        LAST_CONSTRUCTION_INDEX = in.readInt();
        LAST_EQUIPMENTS_INDEX = in.readInt();
        LAST_ITEMS_INDEX = in.readInt();
        LAST_NATURE_INDEX = in.readInt();

        CATEGORY_GROUP_INDEX_MAP.putAll(RegistryCache.readCategoryGroupIndexMap(in));

        int count = in.readInt();
        for (int j = 0; j < count; j++) {
            int index = in.readInt();
            int groupId = in.readInt();
            String id = in.readUTF();

            if (id.isEmpty()) {
                final CreativeItemEntryPayload entryPayload = new CreativeItemEntryPayload();
                entryPayload.setCreativeNetId(new CreativeItemNetId(index));
                entryPayload.setItemInstance(Item.AIR.toNetwork());
                entryPayload.setGroupIndex(groupId);

                ITEM_DATA.add(entryPayload);
                MAP.put(index, Item.AIR);
                continue;
            }

            int damage = in.readInt();
            int nbtLen = in.readInt();
            byte[] nbt = nbtLen > 0 ? new byte[nbtLen] : EmptyArrays.EMPTY_BYTES;
            if (nbtLen > 0) in.readFully(nbt);
            boolean hasBlock = in.readBoolean();

            Item item = Item.get(id, damage, 1, nbt);

            if (hasBlock) {
                int blockHash = in.readInt();
                BlockState block = Registries.BLOCKSTATE.get(blockHash);
                if (block == null) {
                    item = Item.AIR;
                } else {
                    item.setBlockUnsafe(block.toBlock());
                    Item updateDamage = block.toBlock().toItem();
                    if (updateDamage.getDamage() != 0) {
                        item.setDamage(updateDamage.getDamage());
                    }
                }
            } else {
                INTERNAL_DIFF_ITEM.put(index, item.clone());
                item.setBlockUnsafe(null);
            }

            final CreativeItemEntryPayload entryPayload = new CreativeItemEntryPayload();
            entryPayload.setCreativeNetId(new CreativeItemNetId(index));
            entryPayload.setItemInstance(item.toNetwork());
            entryPayload.setGroupIndex(groupId);

            ITEM_DATA.add(entryPayload);
            MAP.put(index, item);
        }
    }

    public int getGroupIndexByName(String groupName) {
        int index = 0;

        for (var group : this.getCreativeGroups()) {
            if (groupName.equals(group.getName())) {
                return index;
            }

            index++;
        }

        return -1;
    }
}
