package org.powernukkitx.inventory.request;

import org.cloudburstmc.protocol.bedrock.data.inventory.ItemEnchantOption;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemEnchants;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.CraftRecipeAction;
import org.cloudburstmc.protocol.bedrock.data.payload.crafting.RecipeNetId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.Player;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.entity.passive.EntityVillagerV2;
import org.powernukkitx.inventory.CreativeOutputInventory;
import org.powernukkitx.inventory.EnchantInventory;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.inventory.TradeInventory;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemID;
import org.powernukkitx.item.enchantment.EnchantmentHelper;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.utils.TradeRecipeBuildUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnchantTradeActionProcessorTest {

    private final List<Integer> recipeIds = new ArrayList<>();
    private final CraftRecipeActionProcessor processor = new CraftRecipeActionProcessor();
    private Player player;
    private ItemStackRequestContext context;
    private CreativeOutputInventory output;

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
    }

    @BeforeEach
    void setUp() {
        player = mock(Player.class);
        context = new ItemStackRequestContext(null);
        output = new CreativeOutputInventory(player);
        doReturn(output).when(player).getCreativeOutputInventory();
    }

    @AfterEach
    void removeRecipes() {
        recipeIds.forEach(TradeRecipeBuildUtils.RECIPE_MAP::remove);
    }

    @Test
    void rejectsEnchantmentsNotOfferedToThePlayer() {
        EnchantInventory inventory = open(mock(EnchantInventory.class));

        assertFalse(processor.handle(action(100001, 1), player, context).ok());
        assertFalse(context.hasServerConsumed());
        verify(inventory, never()).getItem(anyInt());
    }

    @Test
    void rejectsEnchantmentsBelowTheDisplayedLevelRequirement() {
        EnchantInventory inventory = open(mock(EnchantInventory.class));
        offer(30, 2);
        doReturn(29).when(player).getExperienceLevel();

        assertFalse(processor.handle(action(100001, 1), player, context).ok());
        assertFalse(context.hasServerConsumed());
        verify(inventory, never()).decreaseCount(anyInt(), anyInt());
    }

    @Test
    void acceptsEnchantmentsAtTheDisplayedLevelAndChargesTheSelectedRow() {
        EnchantInventory inventory = open(mock(EnchantInventory.class));
        offer(15, 1);
        doReturn(15).when(player).getExperienceLevel();
        doReturn(Item.get(ItemID.DIAMOND_SWORD)).when(inventory).getItem(0);
        doReturn(Item.get(ItemID.LAPIS_LAZULI, 0, 3)).when(inventory).getItem(1);

        assertNull(processor.handle(action(100001, 1), player, context));
        assertEquals(ItemID.DIAMOND_SWORD, output.getItem(0).getId());
        verify(player).setExperience(0, 13);
        verify(inventory).decreaseCount(1, 2);
        verify(player).clearEnchantOptions();
        verify(player).regenerateEnchantmentSeed();
    }

    @Test
    void rejectsRecipesBelongingToAnotherVillager() {
        CompoundTag recipe = recipe(1);
        TradeInventory inventory = open(mock(TradeInventory.class));
        EntityVillagerV2 villager = mock(EntityVillagerV2.class);
        doReturn(villager).when(inventory).getHolder();
        doReturn(List.of()).when(villager).getTradeNetIds();

        assertFalse(processor.handle(action(recipe.getInt("netId"), 1), player, context).ok());
        assertFalse(context.hasServerConsumed());
        verify(inventory, never()).getUnclonedItem(anyInt());
    }

    @Test
    void rejectsOffersAboveTheVillagersCurrentTier() {
        CompoundTag recipe = recipe(2);
        TradeInventory inventory = trading(recipe, 0);

        assertFalse(processor.handle(action(recipe.getInt("netId"), 1), player, context).ok());
        assertFalse(context.hasServerConsumed());
        verify(inventory, never()).getUnclonedItem(anyInt());
    }

    @Test
    void acceptsCurrentTierTradesAndConsumesTheRequestedQuantity() {
        CompoundTag recipe = recipe(1);
        TradeInventory inventory = trading(recipe, 0);
        doReturn(Item.get(ItemID.EMERALD, 0, 5)).when(inventory).getUnclonedItem(0);
        doReturn(Item.AIR).when(inventory).getUnclonedItem(1);

        assertNull(processor.handle(action(recipe.getInt("netId"), 2), player, context));
        assertEquals(ItemID.BREAD, output.getItem(0).getId());
        assertEquals(2, output.getItem(0).getCount());
        assertEquals(2, recipe.getInt("uses"));
        verify(inventory).decreaseCount(0, 4);
    }

    @Test
    void listsVillagerRecipesInTheOfferedOrder() {
        CompoundTag first = recipe(1);
        CompoundTag second = recipe(1);
        EntityVillagerV2 villager = mock(EntityVillagerV2.class);
        doReturn(List.of(second.getInt("netId"), first.getInt("netId"))).when(villager).getTradeNetIds();
        doCallRealMethod().when(villager).getRecipes();

        assertEquals(List.of(second, first), villager.getRecipes());
    }

    private void offer(int requiredLevel, int entry) {
        ItemEnchants enchants = new ItemEnchants(0, List.of(), List.of(), List.of());
        ItemEnchantOption option = new ItemEnchantOption(requiredLevel, enchants, "test", 100001);
        doReturn(new EnchantmentHelper.ItemEnchantOptionWithEntry(option, entry))
                .when(player).getEnchantOption(100001);
    }

    private CompoundTag recipe(int tier) {
        CompoundTag recipe = TradeRecipeBuildUtils.of(
                        Item.get(ItemID.EMERALD, 0, 2), Item.get(ItemID.BREAD))
                .setTier(tier).setMaxUses(16).build();
        recipeIds.add(recipe.getInt("netId"));
        return recipe;
    }

    private TradeInventory trading(CompoundTag recipe, int tier) {
        TradeInventory inventory = open(mock(TradeInventory.class));
        EntityVillagerV2 villager = mock(EntityVillagerV2.class);
        doReturn(villager).when(inventory).getHolder();
        doReturn(List.of(recipe.getInt("netId"))).when(villager).getTradeNetIds();
        doReturn(tier).when(villager).getTradeTier();
        return inventory;
    }

    private <T extends Inventory> T open(T inventory) {
        doReturn(Optional.of(inventory)).when(player).getTopWindow();
        return inventory;
    }

    private CraftRecipeAction action(int recipeId, int count) {
        CraftRecipeAction action = mock(CraftRecipeAction.class);
        doReturn(new RecipeNetId(recipeId)).when(action).getRecipeNetId();
        doReturn(count).when(action).getNumberOfRequestedCrafts();
        return action;
    }
}
