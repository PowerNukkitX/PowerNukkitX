package org.powernukkitx.item.enchantment;

import org.powernukkitx.block.BlockID;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.utils.random.NukkitRandom;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Value;
import org.cloudburstmc.protocol.bedrock.data.inventory.EnchantmentInstance;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemEnchantOption;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemEnchants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * @author BlusteryS
 */
public final class EnchantmentHelper {
    private static final int MAX_BOOKSHELF_COUNT = 15;

    public static final int ENCH_RECIPEID = 100000;
    private static final AtomicInteger ENCH_RECIPE_NETID = new AtomicInteger(ENCH_RECIPEID);

    /**
     * @deprecated Enchantment offers are now scoped to each player. This compatibility map is no
     * longer populated or consulted; use {@link org.powernukkitx.Player#getEnchantOption(int)}.
     */
    @Deprecated
    public static final ConcurrentHashMap<Integer, ItemEnchantOptionWithEntry> RECIPE_MAP = new ConcurrentHashMap<>();

    public static List<ItemEnchantOption> getEnchantOptions(Position tablePos, Item input, int seed) {
        if (input == null || input.hasEnchantments()) {
            return Collections.emptyList();
        }

        NukkitRandom random = new NukkitRandom(seed);

        int bookshelfCount = countBookshelves(tablePos);
        int baseRequiredLevel = random.nextRange(1, 8) + (bookshelfCount >> 1) + random.nextRange(0, bookshelfCount);

        return List.of(
                createEnchantOption(random, input, (int) Math.floor(Math.max((baseRequiredLevel / 3d), 1)), 0),
                createEnchantOption(random, input, Math.max(1, (int) Math.floor((baseRequiredLevel * 2D) / 3d + 1)), 1),
                createEnchantOption(random, input, Math.max(1, Math.max(baseRequiredLevel, bookshelfCount * 2)), 2)
        );
    }

    private static int countBookshelves(Position tablePos) {
        int bookshelfCount = 0;
        Level world = tablePos.getLevel();

        for (int x = -2; x <= 2; x++) {
            outer:
            for (int z = -2; z <= 2; z++) {
                // We only check blocks at a distance of 2 blocks from the enchanting table
                if (Math.abs(x) != 2 && Math.abs(z) != 2) {
                    continue;
                }

                // Ensure the space between the bookshelf stack at this X/Z and the enchanting table is empty
                for (int y = 0; y <= 1; y++) {
                    // Calculate the coordinates of the space between the bookshelf and the enchanting table
                    if (world.getBlock(
                            tablePos.add(Math.max(Math.min(x, 1), -1), y, Math.max(Math.min(z, 1), -1))
                    ).getId() != BlockID.AIR) {
                        continue outer;
                    }
                }

                // Finally, check the number of bookshelves at the current position
                for (int y = 0; y <= 1; y++) {
                    if (world.getBlock(tablePos.add(x, y, z)).getId() == BlockID.BOOKSHELF) {
                        bookshelfCount++;
                        if (bookshelfCount == MAX_BOOKSHELF_COUNT) {
                            return bookshelfCount;
                        }
                    }
                }
            }
        }

        return bookshelfCount;
    }

    /**
     * Rolls the enchantments an item receives for a given enchanting cost, using the same algorithm as the
     * enchanting table. Only enchantments an enchanting table can give out are drawn.
     *
     * @param random the random source to roll with
     * @param item the item being enchanted
     * @param cost the enchanting cost, in experience levels
     * @return the rolled enchantments, cloned and already carrying their level, empty if the item takes none
     */
    public static List<Enchantment> selectEnchantments(NukkitRandom random, Item item, int cost) {
        return selectEnchantments(random, item, cost, Enchantment::isObtainableFromEnchantingTable);
    }

    /**
     * Rolls the enchantments an item receives for a given enchanting cost, using the same algorithm as the
     * enchanting table.
     *
     * @param random the random source to roll with
     * @param item the item being enchanted
     * @param cost the enchanting cost, in experience levels
     * @param pool decides which enchantments the roll may draw from, so that loot sources such as fishing can
     *             offer treasure enchantments the enchanting table never gives out
     * @return the rolled enchantments, cloned and already carrying their level, empty if the item takes none
     */
    public static List<Enchantment> selectEnchantments(NukkitRandom random, Item item, int cost, Predicate<Enchantment> pool) {
        int enchantingPower = cost;
        int enchantability = item.getEnchantAbility();
        enchantingPower += random.nextInt(enchantability >> 2) + random.nextInt(enchantability >> 2) + 1;

        // Random bonus for enchanting power between 0.85 and 1.15
        double bonus = 1 + (random.nextFloat() + random.nextFloat() - 1) * 0.15;
        enchantingPower = (int) Math.round(enchantingPower * bonus);
        if (enchantingPower < 1) enchantingPower = 1;

        List<Enchantment> resultEnchantments = new ArrayList<>();
        List<Enchantment> availableEnchantments = getAvailableEnchantments(enchantingPower, item, pool);
        if (!availableEnchantments.isEmpty()) {
            final AtomicReference<Enchantment> lastEnchantment = new AtomicReference<>(getRandomWeightedEnchantment(random, availableEnchantments));
            if (lastEnchantment.get() != null) {
                resultEnchantments.add(lastEnchantment.get());
            }

            while (random.nextInt(1, 50) <= enchantingPower) {
                if (!resultEnchantments.isEmpty()) {
                    availableEnchantments = availableEnchantments.stream()
                            .filter(e -> e.getId() != lastEnchantment.get().getId() && e.isCompatibleWith(lastEnchantment.get()))
                            .collect(Collectors.toList());
                }
                if (availableEnchantments.isEmpty()) {
                    break;
                }
                Enchantment enchantment = getRandomWeightedEnchantment(random, availableEnchantments);
                if (enchantment != null) {
                    resultEnchantments.add(enchantment);
                    lastEnchantment.set(enchantment);
                }
                enchantingPower /= 2;
            }
        }
        if (item.getId().equals(ItemID.BOOK) || item.getId().equals(ItemID.ENCHANTED_BOOK)) {
            if (resultEnchantments.size() > 1) {
                resultEnchantments.remove(random.nextInt(resultEnchantments.size() - 1));
            }
        }
        return resultEnchantments;
    }

    private static ItemEnchantOption createEnchantOption(NukkitRandom random, Item inputItem, int requiredXpLevel, int entry) {
        final List<Enchantment> resultEnchantments = selectEnchantments(random, inputItem, requiredXpLevel);
        final List<EnchantmentInstance> instances = new ObjectArrayList<>();
        for (Enchantment enchantment : resultEnchantments) {
            instances.add(new EnchantmentInstance(enchantment.getId(), enchantment.getLevel()));
        }
        final ItemEnchants itemEnchants = new ItemEnchants(
                0,
                instances,
                Collections.emptyList(),
                Collections.emptyList()
        );
        final int enchantNetId = ENCH_RECIPE_NETID.getAndIncrement();
        final ItemEnchantOption option = new ItemEnchantOption(
                requiredXpLevel,
                itemEnchants,
                getRandomOptionName(random),
                enchantNetId
        );
        return option;
    }

    private static List<Enchantment> getAvailableEnchantments(int enchantingPower, Item item, Predicate<Enchantment> pool) {
        List<Enchantment> list = new ArrayList<>();
        for (Enchantment enchantment : getPrimaryEnchantmentsForItem(item)) {
            if (!pool.test(enchantment)) {
                continue;
            }

            for (int lvl = enchantment.getMaxLevel(); lvl > 0; lvl--) {
                if (enchantingPower >= enchantment.getMinEnchantAbility(lvl) && enchantingPower <= enchantment.getMaxEnchantAbility(lvl)) {
                    list.add(enchantment.clone().setLevel(lvl));
                    break;
                }
            }
        }
        return list;
    }

    private static Enchantment getRandomWeightedEnchantment(NukkitRandom random, List<Enchantment> enchantments) {
        if (enchantments.isEmpty()) {
            return null;
        }

        int totalWeight = 0;
        for (Enchantment enchantment : enchantments) {
            totalWeight += enchantment.getRarity().getWeight();
        }

        Enchantment result = null;
        int randomWeight = random.nextInt(totalWeight);

        for (Enchantment enchantment : enchantments) {
            randomWeight -= enchantment.getRarity().getWeight();
            if (randomWeight < 0) {
                result = enchantment;
                break;
            }
        }
        return result;
    }

    private static String getRandomOptionName(NukkitRandom random) {
        StringBuilder name = new StringBuilder();
        for (int i = random.nextBoundedInt(15 - 5 + 1) + 5; i > 0; i--) {
            name.append((char) (random.nextBoundedInt('z' - 'a' + 1) + 'a'));
        }
        return name.toString();
    }

    private static List<Enchantment> getPrimaryEnchantmentsForItem(Item item) {
        final List<Enchantment> list = new ArrayList<>();

        for (final Enchantment ench : Enchantment.getEnchantments()) {
            if (ench.getIdentifier() == null && ench.canEnchant(item)) {
                list.add(ench);
            }
        }

        return list;
    }

    @Value
    public static class ItemEnchantOptionWithEntry {
        ItemEnchantOption option;
        int entry;
    }
}
