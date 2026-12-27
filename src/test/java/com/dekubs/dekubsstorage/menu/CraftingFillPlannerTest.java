package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CraftingFillPlannerTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static Recipe<?> shapedRecipe(ItemStackTemplate result, Map<Character, Ingredient> ingredients, String... pattern) {
		ShapedRecipePattern shapedPattern = ShapedRecipePattern.of(ingredients, pattern);
		return new ShapedRecipe(
			new Recipe.CommonInfo(true),
			new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
			shapedPattern,
			result
		);
	}

	private static Recipe<?> stickRecipe() {
		return shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS), 'B', Ingredient.of(Items.STICK)),
			"AB"
		);
	}

	private static Recipe<?> goldBlockRecipe() {
		return shapedRecipe(
			new ItemStackTemplate(Items.GOLD_BLOCK),
			Map.of('G', Ingredient.of(Items.GOLD_INGOT)),
			"GGG",
			"GGG",
			"GGG"
		);
	}

	private static List<ItemStack> emptyInventory() {
		List<ItemStack> items = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			items.add(ItemStack.EMPTY);
		}
		return items;
	}

	private static AggregatedEntry entry(ItemStack stack, long count) {
		return new AggregatedEntry(stack.copyWithCount(1), count);
	}

	@Test
	void networkIsUsedBeforePlayerInventory() {
		Recipe<?> recipe = stickRecipe();
		List<AggregatedEntry> network = List.of(
			entry(new ItemStack(Items.OAK_PLANKS), 1),
			entry(new ItemStack(Items.STICK), 1)
		);
		List<ItemStack> player = emptyInventory();
		player.set(4, new ItemStack(Items.OAK_PLANKS, 10));
		player.set(7, new ItemStack(Items.STICK, 10));

		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, player, false);
		assertNotNull(plan);
		assertEquals(2, plan.pulls().size());
		assertTrue(plan.pulls().stream().allMatch(CraftingFillPlanner.SourcePull::fromNetwork));
		assertEquals(1, plan.pulls().stream().filter(pull -> pull.stack().is(Items.OAK_PLANKS)).count());
		assertEquals(1, plan.pulls().stream().filter(pull -> pull.stack().is(Items.STICK)).count());
		assertEquals(2, plan.gridStacks().stream().filter(stack -> !stack.isEmpty()).count());
	}

	@Test
	void playerInventoryIsFallbackAndCountsAreSharedAcrossSlots() {
		Recipe<?> recipe = stickRecipe();
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.OAK_PLANKS), 1));
		List<ItemStack> player = emptyInventory();
		player.set(2, new ItemStack(Items.OAK_PLANKS, 5));
		player.set(9, new ItemStack(Items.STICK, 1));

		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, player, false);
		assertNotNull(plan);
		assertEquals(2, plan.pulls().size());
		assertTrue(plan.pulls().stream().anyMatch(pull -> pull.fromNetwork() && pull.stack().is(Items.OAK_PLANKS)));
		assertTrue(plan.pulls().stream().anyMatch(pull -> !pull.fromNetwork() && pull.inventorySlot() == 9 && pull.stack().is(Items.STICK)));
	}

	@Test
	void repeatedIngredientNeedsEnoughTotalCount() {
		Recipe<?> recipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS)),
			"A",
			"A"
		);
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.OAK_PLANKS), 1));
		List<ItemStack> player = emptyInventory();
		player.set(1, new ItemStack(Items.OAK_PLANKS, 1));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, player, false);
		assertNotNull(plan);
		assertEquals(1, plan.pulls().stream().filter(CraftingFillPlanner.SourcePull::fromNetwork).count());
		assertEquals(1, plan.pulls().stream().filter(pull -> !pull.fromNetwork() && pull.inventorySlot() == 1).count());

		player.set(1, ItemStack.EMPTY);
		assertNull(CraftingFillPlanner.plan(recipe, network, player, false));
	}

	@Test
	void missingIngredientsAndUnusableStacksReturnNoPlan() {
		Recipe<?> recipe = stickRecipe();
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.OAK_PLANKS), 1));
		List<ItemStack> player = emptyInventory();
		player.set(0, new ItemStack(Items.STICK, 40));

		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, player, false);
		assertNotNull(plan);
		assertTrue(plan.pulls().stream().anyMatch(pull -> !pull.fromNetwork() && pull.inventorySlot() == 0));

		ItemStack namedStick = new ItemStack(Items.STICK, 40);
		namedStick.set(DataComponents.CUSTOM_NAME, Component.literal("Special Stick"));
		player.set(0, namedStick);
		assertNull(CraftingFillPlanner.plan(recipe, network, player, false));
	}

	@Test
	void zeroCountAggregateEntriesAreIgnored() {
		Recipe<?> recipe = stickRecipe();
		List<AggregatedEntry> network = List.of(
			entry(new ItemStack(Items.OAK_PLANKS), 1),
			entry(new ItemStack(Items.STICK), 0)
		);
		assertNull(CraftingFillPlanner.plan(recipe, network, emptyInventory(), false));
	}

	@Test
	void planIsImmutableAndCarriesCountOneStacksForSingleFill() {
		Recipe<?> recipe = stickRecipe();
		List<AggregatedEntry> network = List.of(
			entry(new ItemStack(Items.OAK_PLANKS), 1),
			entry(new ItemStack(Items.STICK), 1)
		);
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), false);
		assertNotNull(plan);
		for (CraftingFillPlanner.SourcePull pull : plan.pulls()) {
			assertEquals(1, pull.amount());
			assertEquals(1, pull.stack().getCount());
			assertFalse(pull.stack().isEmpty());
		}
		assertEquals(2, plan.gridStacks().stream().filter(stack -> !stack.isEmpty()).count());
	}

	@Test
	void maxFillPlansThreeGoldBlocksFromTwentySevenIngotsInNetwork() {
		Recipe<?> recipe = goldBlockRecipe();
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.GOLD_INGOT), 27));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), true);
		assertNotNull(plan);
		assertEquals(1, plan.pulls().size());
		assertEquals(27, plan.pulls().get(0).amount());
		assertTrue(plan.pulls().get(0).fromNetwork());
		assertEquals(9, plan.gridStacks().size());
		assertTrue(plan.gridStacks().stream().allMatch(stack -> stack.is(Items.GOLD_INGOT) && stack.getCount() == 3));
	}

	@Test
	void maxFillSplitsAcrossNetworkAndPlayerAndKeepsRemainder() {
		Recipe<?> recipe = goldBlockRecipe();
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.GOLD_INGOT), 18));
		List<ItemStack> player = emptyInventory();
		player.set(5, new ItemStack(Items.GOLD_INGOT, 10));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, player, true);
		assertNotNull(plan);
		assertTrue(plan.pulls().stream().anyMatch(pull -> pull.fromNetwork() && pull.amount() == 18));
		assertTrue(plan.pulls().stream().anyMatch(pull -> !pull.fromNetwork() && pull.inventorySlot() == 5 && pull.amount() == 9));
		assertTrue(plan.gridStacks().stream().allMatch(stack -> stack.is(Items.GOLD_INGOT) && stack.getCount() == 3));
	}

	@Test
	void maxFillStopsAtStackLimitOrUnstackableItem() {
		Recipe<?> goldRecipe = goldBlockRecipe();
		List<AggregatedEntry> lotsOfGold = List.of(entry(new ItemStack(Items.GOLD_INGOT), 900));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(goldRecipe, lotsOfGold, emptyInventory(), true);
		assertNotNull(plan);
		assertTrue(plan.gridStacks().stream().allMatch(stack -> stack.getCount() == 64));

		Recipe<?> snowballRecipe = shapedRecipe(
			new ItemStackTemplate(Items.SNOWBALL),
			Map.of('A', Ingredient.of(Items.SNOWBALL)),
			"A",
			"A"
		);
		List<AggregatedEntry> snowballs = List.of(entry(new ItemStack(Items.SNOWBALL), 900));
		CraftingFillPlanner.Plan snowballPlan = CraftingFillPlanner.plan(snowballRecipe, snowballs, emptyInventory(), true);
		assertNotNull(snowballPlan);
		assertTrue(snowballPlan.gridStacks().stream()
			.filter(stack -> !stack.isEmpty())
			.allMatch(stack -> stack.getCount() == 16));
	}
}
