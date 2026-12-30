package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StoragePerformanceBenchmarkTest {
	private record Fixture(DiskStore store, UUID networkId) {
	}

	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static Fixture componentHeavyStore(int itemTypes) {
		DiskStore store = new DiskStore();
		UUID leader = UUID.randomUUID();
		UUID networkId = store.createNetwork(leader).id();
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		store.bindHub(hubId, networkId);
		ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_5").item());
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, 0, disk));
		for (int index = 0; index < itemTypes; index++) {
			ItemStack stack = new ItemStack(Items.STONE);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal("Component Item " + String.format("%05d", index)));
			stack.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("Lore line " + index),
				Component.literal("Extra " + (index * 7))
			)));
			assertEquals(1, store.deposit(networkId, stack, 1));
		}
		return new Fixture(store, networkId);
	}

	private static Recipe<?> goldBlockRecipe() {
		return new ShapedRecipe(
			new Recipe.CommonInfo(true),
			new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
			ShapedRecipePattern.of(Map.of('G', Ingredient.of(Items.GOLD_INGOT)), "GGG", "GGG", "GGG"),
			new ItemStackTemplate(Items.GOLD_BLOCK)
		);
	}

	@Test
	void measureAggregateAndSortAtOneThousandAndFiveThousandTypes() {
		int[] sizes = {1_000, 5_000};
		for (int size : sizes) {
			Fixture fixture = componentHeavyStore(size);
			DiskStore store = fixture.store();
			UUID networkId = fixture.networkId();

			long coldStart = System.nanoTime();
			List<AggregatedEntry> cold = store.aggregate(networkId);
			long coldNanos = System.nanoTime() - coldStart;
			assertEquals(size, cold.size());

			long warmStart = System.nanoTime();
			for (int iteration = 0; iteration < 1_000; iteration++) {
				assertSame(cold, store.aggregate(networkId));
			}
			long warmNanos = System.nanoTime() - warmStart;

			long sortStart = System.nanoTime();
			List<AggregatedEntry> sorted = null;
			for (int iteration = 0; iteration < 5; iteration++) {
				sorted = StorageHubMenu.filterAndSort(cold, "", StorageSort.NAME_ASC);
			}
			long sortNanos = System.nanoTime() - sortStart;
			assertNotNull(sorted);
			assertEquals(size, sorted.size());

			long queryStart = System.nanoTime();
			List<AggregatedEntry> filtered = null;
			for (int iteration = 0; iteration < 5; iteration++) {
				filtered = StorageHubMenu.filterAndSort(cold, "component item 049", StorageSort.NAME_DESC);
			}
			long queryNanos = System.nanoTime() - queryStart;
			assertNotNull(filtered);
			assertTrue(filtered.size() <= 100);

			System.out.printf(
				"storage performance: types=%d coldAggregate=%.2fms cachedAggregate=%.4fms sort=%.2fms querySort=%.2fms%n",
				size,
				coldNanos / 1_000_000.0,
				warmNanos / 1_000_000.0 / 1_000.0,
				sortNanos / 1_000_000.0 / 5.0,
				queryNanos / 1_000_000.0 / 5.0
			);
		}
	}

	@Test
	void measureMaxCraftPlannerAtFiveThousandEntries() {
		List<AggregatedEntry> entries = new ArrayList<>(5_000);
		for (int index = 0; index < 4_999; index++) {
			ItemStack stack = new ItemStack(Items.STONE);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal("Planner filler " + index));
			entries.add(new AggregatedEntry(stack, 64));
		}
		entries.add(new AggregatedEntry(new ItemStack(Items.GOLD_INGOT), 576));
		Recipe<?> recipe = goldBlockRecipe();
		List<ItemStack> player = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			player.add(ItemStack.EMPTY);
		}

		CraftingFillPlanner.@org.jspecify.annotations.Nullable Plan plan = null;
		long start = System.nanoTime();
		for (int iteration = 0; iteration < 10; iteration++) {
			plan = CraftingFillPlanner.plan(recipe, entries, player, true);
		}
		long elapsed = System.nanoTime() - start;
		assertNotNull(plan);
		assertEquals(1, plan.pulls().size());
		assertEquals(576, plan.pulls().get(0).amount());
		assertTrue(plan.gridStacks().stream().allMatch(stack -> stack.getCount() == 64));
		System.out.printf(
			"storage performance: plannerEntries=5000 maxCraft=%.2fms%n",
			elapsed / 1_000_000.0 / 10.0
		);
	}
}
