package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.recipebook.PlaceRecipeHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import org.jspecify.annotations.Nullable;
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

	@Test
	void sharedCandidatesUseFirstAvailableAndRespectChangedIngredientOrder() {
		Recipe<?> recipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS, Items.STICK), 'B', Ingredient.of(Items.STICK, Items.OAK_PLANKS)),
			"AB"
		);
		List<AggregatedEntry> network = List.of(
			entry(new ItemStack(Items.OAK_PLANKS), 1),
			entry(new ItemStack(Items.STICK), 1)
		);
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), false);
		assertNotNull(plan);
		List<ItemStack> placed = nonEmpty(plan.gridStacks());
		assertEquals(2, placed.size());
		assertTrue(placed.get(0).is(Items.OAK_PLANKS));
		assertTrue(placed.get(1).is(Items.STICK));
		assertEquals(2, plan.pulls().size());
		assertTrue(plan.pulls().stream().allMatch(CraftingFillPlanner.SourcePull::fromNetwork));

		Recipe<?> reversedRecipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS, Items.STICK), 'B', Ingredient.of(Items.STICK, Items.OAK_PLANKS)),
			"BA"
		);
		List<AggregatedEntry> reversedNetwork = List.of(
			entry(new ItemStack(Items.STICK), 1),
			entry(new ItemStack(Items.OAK_PLANKS), 1)
		);
		CraftingFillPlanner.Plan reversedPlan = CraftingFillPlanner.plan(
			reversedRecipe,
			reversedNetwork,
			emptyInventory(),
			false
		);
		assertNotNull(reversedPlan);
		List<ItemStack> reversedPlaced = nonEmpty(reversedPlan.gridStacks());
		assertEquals(2, reversedPlaced.size());
		assertTrue(reversedPlaced.get(0).is(Items.STICK));
		assertTrue(reversedPlaced.get(1).is(Items.OAK_PLANKS));
	}

	@Test
	void repeatedRequirementsShareRemainingNetworkCounts() {
		Recipe<?> recipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS)),
			"A",
			"A"
		);
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.OAK_PLANKS), 5));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), true);
		assertNotNull(plan);
		assertEquals(1, plan.pulls().size());
		assertEquals(4, plan.pulls().get(0).amount());
		List<ItemStack> placed = nonEmpty(plan.gridStacks());
		assertEquals(2, placed.size());
		assertTrue(placed.stream().allMatch(stack -> stack.getCount() == 2));
	}

	@Test
	void nonStackableRepeatedCandidateStopsAtOneCraft() {
		Recipe<?> recipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.STONE_PICKAXE)),
			"A",
			"A"
		);
		List<AggregatedEntry> network = List.of(entry(new ItemStack(Items.STONE_PICKAXE), 5));
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), true);
		assertNotNull(plan);
		assertEquals(1, plan.pulls().size());
		assertEquals(2, plan.pulls().get(0).amount());
		List<ItemStack> placed = nonEmpty(plan.gridStacks());
		assertEquals(2, placed.size());
		assertTrue(placed.stream().allMatch(stack -> stack.getCount() == 1));
	}

	@Test
	void failedLaterCraftKeepsEarlierCraftsAndRollsBackPartialChoices() {
		Recipe<?> recipe = shapedRecipe(
			new ItemStackTemplate(Items.STICK),
			Map.of('A', Ingredient.of(Items.OAK_PLANKS), 'B', Ingredient.of(Items.STICK)),
			"AB"
		);
		List<AggregatedEntry> network = List.of(
			entry(new ItemStack(Items.OAK_PLANKS), 2),
			entry(new ItemStack(Items.STICK), 1)
		);
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, network, emptyInventory(), true);
		assertNotNull(plan);
		assertEquals(2, plan.pulls().size());
		assertTrue(plan.pulls().stream().allMatch(pull -> pull.amount() == 1));
		List<ItemStack> placed = nonEmpty(plan.gridStacks());
		assertEquals(2, placed.size());
		assertTrue(placed.stream().allMatch(stack -> stack.getCount() == 1));
	}

	private static List<ItemStack> nonEmpty(List<ItemStack> stacks) {
		return stacks.stream().filter(stack -> !stack.isEmpty()).toList();
	}

	@Test
	void generatedCasesMatchNaiveReferencePlanner() {
		Random random = new Random(20261230L);
		List<Recipe<?>> recipes = List.of(
			stickRecipe(),
			goldBlockRecipe(),
			shapedRecipe(
				new ItemStackTemplate(Items.STICK),
				Map.of('A', Ingredient.of(Items.OAK_PLANKS, Items.STICK), 'B', Ingredient.of(Items.STICK, Items.OAK_PLANKS)),
				"AB"
			),
			shapedRecipe(
				new ItemStackTemplate(Items.STICK),
				Map.of('A', Ingredient.of(Items.OAK_PLANKS)),
				"A",
				"A"
			),
			shapedRecipe(
				new ItemStackTemplate(Items.STICK),
				Map.of('A', Ingredient.of(Items.STONE_PICKAXE)),
				"A",
				"A"
			));
		List<ItemStack> pool = List.of(
			new ItemStack(Items.OAK_PLANKS),
			new ItemStack(Items.STICK),
			new ItemStack(Items.GOLD_INGOT),
			new ItemStack(Items.SNOWBALL),
			new ItemStack(Items.STONE_PICKAXE),
			namedStack(new ItemStack(Items.OAK_PLANKS), "Special Planks"),
			namedStack(new ItemStack(Items.STICK), "Special Stick")
		);
		for (int caseIndex = 0; caseIndex < 60; caseIndex++) {
			Recipe<?> recipe = recipes.get(random.nextInt(recipes.size()));
			List<ItemStack> networkPool = new ArrayList<>(pool);
			Collections.shuffle(networkPool, random);
			List<AggregatedEntry> network = new ArrayList<>();
			int networkTypes = 1 + random.nextInt(5);
			for (int index = 0; index < networkTypes && index < networkPool.size(); index++) {
				network.add(entry(networkPool.get(index), random.nextInt(12)));
			}
			List<ItemStack> player = emptyInventory();
			int playerStacks = random.nextInt(5);
			for (int index = 0; index < playerStacks; index++) {
				ItemStack stack = pool.get(random.nextInt(pool.size())).copyWithCount(1 + random.nextInt(5));
				player.set(random.nextInt(player.size()), stack);
			}
			boolean maxCraft = random.nextBoolean();
			assertPlanMatches(
				naivePlan(recipe, network, player, maxCraft),
				CraftingFillPlanner.plan(recipe, network, player, maxCraft),
				"Case " + caseIndex
			);
		}
	}

	private static void assertPlanMatches(
		CraftingFillPlanner.@Nullable Plan expected,
		CraftingFillPlanner.@Nullable Plan actual,
		String message
	) {
		if (expected == null) {
			assertNull(actual, message);
			return;
		}
		assertNotNull(actual, message);
		assertEquals(expected.pulls().size(), actual.pulls().size(), message);
		for (int index = 0; index < expected.pulls().size(); index++) {
			CraftingFillPlanner.SourcePull expectedPull = expected.pulls().get(index);
			CraftingFillPlanner.SourcePull actualPull = actual.pulls().get(index);
			assertEquals(expectedPull.fromNetwork(), actualPull.fromNetwork(), message);
			assertEquals(expectedPull.inventorySlot(), actualPull.inventorySlot(), message);
			assertEquals(expectedPull.amount(), actualPull.amount(), message);
			assertTrue(
				ItemStack.isSameItemSameComponents(expectedPull.stack(), actualPull.stack()),
				message
			);
			assertEquals(expectedPull.stack().getCount(), actualPull.stack().getCount(), message);
		}
		assertEquals(expected.gridStacks().size(), actual.gridStacks().size(), message);
		for (int index = 0; index < expected.gridStacks().size(); index++) {
			assertTrue(ItemStack.matches(expected.gridStacks().get(index), actual.gridStacks().get(index)), message);
		}
	}

	private static ItemStack namedStack(ItemStack stack, String name) {
		ItemStack named = stack.copyWithCount(1);
		named.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return named;
	}

	private record NaiveRequirement(int gridIndex, Ingredient ingredient) {
	}

	private record NaiveNetworkSlot(ItemStack key, long remaining) {
	}

	private record NaiveChosen(boolean fromNetwork, int networkIndex, int gridIndex, ItemStack stack, int inventorySlot) {
	}

	private static CraftingFillPlanner.@Nullable Plan naivePlan(
		Recipe<?> recipe,
		List<AggregatedEntry> networkEntries,
		List<ItemStack> playerItems,
		boolean maxCraft
	) {
		if (recipe == null || networkEntries == null || playerItems == null) {
			return null;
		}
		PlacementInfo placement = recipe.placementInfo();
		if (placement.isImpossibleToPlace()) {
			return null;
		}
		List<Ingredient> ingredients = placement.ingredients();
		List<NaiveRequirement> requirements = new ArrayList<>();
		PlaceRecipeHelper.placeRecipe(
			CraftingFillPlanner.GRID_WIDTH,
			CraftingFillPlanner.GRID_HEIGHT,
			recipe,
			placement.slotsToIngredientIndex(),
			(ingredientIndex, gridIndex, gridXPos, gridYPos) -> {
				if (ingredientIndex < 0 || ingredientIndex >= ingredients.size()) {
					return;
				}
				if (gridIndex < 0 || gridIndex >= CraftingFillPlanner.GRID_WIDTH * CraftingFillPlanner.GRID_HEIGHT) {
					return;
				}
				requirements.add(new NaiveRequirement(gridIndex, ingredients.get(ingredientIndex)));
			}
		);
		if (requirements.isEmpty()) {
			return null;
		}
		List<NaiveNetworkSlot> network = new ArrayList<>(networkEntries.size());
		for (AggregatedEntry entry : networkEntries) {
			if (entry == null || entry.key() == null || entry.key().isEmpty() || entry.count() <= 0) {
				continue;
			}
			if (!Inventory.isUsableForCrafting(entry.key())) {
				continue;
			}
			network.add(new NaiveNetworkSlot(entry.key().copyWithCount(1), entry.count()));
		}
		int[] playerRemaining = new int[playerItems.size()];
		for (int index = 0; index < playerItems.size(); index++) {
			ItemStack stack = playerItems.get(index);
			playerRemaining[index] = stack == null || stack.isEmpty() ? 0 : stack.getCount();
		}
		ItemStack[] gridStacks = new ItemStack[CraftingFillPlanner.GRID_WIDTH * CraftingFillPlanner.GRID_HEIGHT];
		for (int index = 0; index < gridStacks.length; index++) {
			gridStacks[index] = ItemStack.EMPTY;
		}
		List<CraftingFillPlanner.SourcePull> pulls = new ArrayList<>();
		int craftLimit = maxCraft ? 64 : 1;
		int craftsDone = 0;
		while (craftsDone < craftLimit) {
			long[] tentativeNetwork = new long[network.size()];
			for (int index = 0; index < network.size(); index++) {
				tentativeNetwork[index] = network.get(index).remaining();
			}
			int[] tentativePlayer = playerRemaining.clone();
			List<NaiveChosen> chosen = new ArrayList<>(requirements.size());
			boolean success = true;
			for (NaiveRequirement requirement : requirements) {
				NaiveChosen source = naiveFindSource(
					requirement,
					gridStacks,
					network,
					tentativeNetwork,
					playerItems,
					tentativePlayer
				);
				if (source == null) {
					success = false;
					break;
				}
				chosen.add(source);
				if (source.fromNetwork()) {
					tentativeNetwork[source.networkIndex()]--;
				} else {
					tentativePlayer[source.inventorySlot()]--;
				}
			}
			if (!success) {
				break;
			}
			for (NaiveChosen source : chosen) {
				ItemStack existing = gridStacks[source.gridIndex()];
				gridStacks[source.gridIndex()] = existing.isEmpty()
					? source.stack().copyWithCount(1)
					: existing.copyWithCount(existing.getCount() + 1);
				naiveAddPull(pulls, source);
			}
			for (int index = 0; index < network.size(); index++) {
				long used = network.get(index).remaining() - tentativeNetwork[index];
				if (used > 0) {
					NaiveNetworkSlot slot = network.get(index);
					network.set(index, new NaiveNetworkSlot(slot.key(), slot.remaining() - used));
				}
			}
			System.arraycopy(tentativePlayer, 0, playerRemaining, 0, playerRemaining.length);
			craftsDone++;
		}
		if (craftsDone == 0) {
			return null;
		}
		List<ItemStack> resultGrid = new ArrayList<>(gridStacks.length);
		for (ItemStack stack : gridStacks) {
			resultGrid.add(stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return new CraftingFillPlanner.Plan(pulls, resultGrid);
	}

	private static @Nullable NaiveChosen naiveFindSource(
		NaiveRequirement requirement,
		ItemStack[] gridStacks,
		List<NaiveNetworkSlot> network,
		long[] networkRemaining,
		List<ItemStack> playerItems,
		int[] playerRemaining
	) {
		ItemStack existing = gridStacks[requirement.gridIndex()];
		for (int index = 0; index < network.size(); index++) {
			if (networkRemaining[index] <= 0) {
				continue;
			}
			ItemStack key = network.get(index).key();
			if (!requirement.ingredient().test(key) || !naiveCanMerge(existing, key)) {
				continue;
			}
			return new NaiveChosen(true, index, requirement.gridIndex(), key.copyWithCount(1), -1);
		}
		for (int index = 0; index < playerItems.size(); index++) {
			if (playerRemaining[index] <= 0) {
				continue;
			}
			ItemStack stack = playerItems.get(index);
			if (stack == null || stack.isEmpty() || !Inventory.isUsableForCrafting(stack)) {
				continue;
			}
			if (!requirement.ingredient().test(stack) || !naiveCanMerge(existing, stack)) {
				continue;
			}
			return new NaiveChosen(false, -1, requirement.gridIndex(), stack.copyWithCount(1), index);
		}
		return null;
	}

	private static boolean naiveCanMerge(ItemStack existing, ItemStack candidate) {
		if (existing == null || existing.isEmpty()) {
			return true;
		}
		if (!ItemStack.isSameItemSameComponents(existing, candidate)) {
			return false;
		}
		return existing.getCount() < candidate.getMaxStackSize();
	}

	private static void naiveAddPull(List<CraftingFillPlanner.SourcePull> pulls, NaiveChosen source) {
		for (int index = 0; index < pulls.size(); index++) {
			CraftingFillPlanner.SourcePull existing = pulls.get(index);
			if (existing.fromNetwork() == source.fromNetwork()
				&& existing.inventorySlot() == source.inventorySlot()
				&& ItemStack.isSameItemSameComponents(existing.stack(), source.stack())) {
				pulls.set(index, new CraftingFillPlanner.SourcePull(
					existing.fromNetwork(),
					existing.stack(),
					existing.inventorySlot(),
					existing.amount() + 1
				));
				return;
			}
		}
		pulls.add(new CraftingFillPlanner.SourcePull(source.fromNetwork(), source.stack(), source.inventorySlot(), 1));
	}
}
