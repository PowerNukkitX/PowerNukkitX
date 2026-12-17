package org.powernukkitx.item.enchantment;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.powernukkitx.GameMockExtension;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.ItemCustomBookEnchanted;
import org.powernukkitx.utils.Identifier;

/**
 * Verifies a custom enchantment with an enchanted book defines and registers a book item per level.
 */
@ExtendWith(GameMockExtension.class)
public class CustomEnchantmentBookTest {

    @Test
    void registeringWithBookDefinesNamedBookClass() {
        Enchantment enchantment = new Enchantment(new Identifier("pnxtest", "review_book"), "Review",
                Enchantment.Rarity.COMMON, EnchantmentType.ALL) {
            @Override
            public int getMaxLevel() {
                return 2;
            }
        };

        var result = Enchantment.register(enchantment, true);

        Assertions.assertTrue(result.ok(), () -> String.valueOf(result.error()));
        for (int level = 1; level <= 2; level++) {
            Item book = Item.get("pnxtest:review_book" + level);
            Assertions.assertInstanceOf(ItemCustomBookEnchanted.class, book);
            Assertions.assertFalse(book.getClass().isHidden());
            Assertions.assertEquals(ItemCustomBookEnchanted.class.getPackageName(), book.getClass().getPackageName());
        }
    }
}
