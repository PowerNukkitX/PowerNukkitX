package org.powernukkitx.block;

import org.powernukkitx.block.definition.BlockDefinition;

import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.item.ItemTool;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.Level;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.concurrent.ThreadLocalRandom;

public class BlockRedstoneOre extends BlockOre {
    public static final BlockProperties PROPERTIES = new BlockProperties(REDSTONE_ORE);
    public static final BlockDefinition DEFINITION = BlockOre.DEFINITION.toBuilder()
            .toolTier(ItemTool.TIER_IRON)
            .build();

    @Override
    @NotNull public BlockProperties getProperties() {
        return PROPERTIES;
    }

    public BlockRedstoneOre() {
        this(PROPERTIES.getDefaultState());
    }

    public BlockRedstoneOre(BlockState blockstate) {
        super(blockstate, DEFINITION);
    }

    public BlockRedstoneOre(BlockState blockstate, BlockDefinition definition) {
        super(blockstate, definition);
    }

    
    @Override
    public String getName() {
        return "Redstone Ore";
    }

    @Override
    public Item[] getDrops(Item item) {
        if (item.isPickaxe() && item.getTier() >= getToolTier()) {
            int count = ThreadLocalRandom.current().nextInt(2) + 4;

            Enchantment fortune = item.getEnchantment(Enchantment.ID_FORTUNE_DIGGING);
            if (fortune != null && fortune.getLevel() >= 1) {
                count += ThreadLocalRandom.current().nextInt(fortune.getLevel() + 1);
            }

            return new Item[]{
                    Item.get(Item.REDSTONE, 0, count)
            };
        } else {
            return Item.EMPTY_ARRAY;
        }
    }

    @Override
    public int onUpdate(int type) {
        if (type == Level.BLOCK_UPDATE_TOUCH) { //type == Level.BLOCK_UPDATE_NORMAL ||
            this.getLevel().setBlock(this, getLitBlock(), true, true);
            return Level.BLOCK_UPDATE_WEAK;
        }

        return 0;
    }

    @Override
    protected @Nullable String getRawMaterial() {
        return ItemID.REDSTONE;
    }

    public Block getLitBlock() {
        return new BlockLitRedstoneOre();
    }

    public Block getUnlitBlock() {
        return new BlockRedstoneOre();
    }

    @Override
    public int getDropExp() {
        return ThreadLocalRandom.current().nextInt(1, 6);
    }
}