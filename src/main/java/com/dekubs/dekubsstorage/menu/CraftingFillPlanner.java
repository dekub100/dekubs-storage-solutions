package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.recipebook.PlaceRecipeHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

public final class CraftingFillPlanner {
	public static final int GRID_WIDTH = 3;
	public static final int GRID_HEIGHT = 3;
	private static final int MAX_CRAFT_COUNT = 64;

	public record SourcePull(boolean fromNetwork, ItemStack stack, int inventorySlot, int amount) {
	}

	public record Plan(List<SourcePull> pulls, List<ItemStack> gridStacks) {
		public Plan {
			pulls = List.copyOf(pulls);
			gridStacks = List.copyOf(gridStacks);
		}
	}

	private record Requirement(int gridIndex, Ingredient ingredient) {
	}

	private record NetworkSlot(ItemStack key, long remaining) {
	}

	private record ChosenSource(boolean fromNetwork, int networkIndex, int gridIndex, ItemStack stack, int inventorySlot) {
	}

	private CraftingFillPlanner() {
	}

	public static @Nullable Plan plan(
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
		List<Requirement> requirements = new ArrayList<>();
		PlaceRecipeHelper.placeRecipe(
			GRID_WIDTH,
			GRID_HEIGHT,
			recipe,
			placement.slotsToIngredientIndex(),
			(ingredientIndex, gridIndex, gridXPos, gridYPos) -> {
				if (ingredientIndex < 0 || ingredientIndex >= ingredients.size()) {
					return;
				}
				if (gridIndex < 0 || gridIndex >= GRID_WIDTH * GRID_HEIGHT) {
					return;
				}
				requirements.add(new Requirement(gridIndex, ingredients.get(ingredientIndex)));
			}
		);
		if (requirements.isEmpty()) {
			return null;
		}
		List<NetworkSlot> network = new ArrayList<>(networkEntries.size());
		for (AggregatedEntry entry : networkEntries) {
			if (entry == null || entry.key() == null || entry.key().isEmpty() || entry.count() <= 0) {
				continue;
			}
			if (!Inventory.isUsableForCrafting(entry.key())) {
				continue;
			}
			network.add(new NetworkSlot(entry.key().copyWithCount(1), entry.count()));
		}
		int[] playerRemaining = new int[playerItems.size()];
		for (int index = 0; index < playerItems.size(); index++) {
			ItemStack stack = playerItems.get(index);
			playerRemaining[index] = stack == null || stack.isEmpty() ? 0 : stack.getCount();
		}
		ItemStack[] gridStacks = new ItemStack[GRID_WIDTH * GRID_HEIGHT];
		for (int index = 0; index < gridStacks.length; index++) {
			gridStacks[index] = ItemStack.EMPTY;
		}
		List<SourcePull> pulls = new ArrayList<>();
		int craftLimit = maxCraft ? MAX_CRAFT_COUNT : 1;
		int craftsDone = 0;
		while (craftsDone < craftLimit) {
			long[] tentativeNetwork = new long[network.size()];
			for (int index = 0; index < network.size(); index++) {
				tentativeNetwork[index] = network.get(index).remaining();
			}
			int[] tentativePlayer = playerRemaining.clone();
			List<ChosenSource> chosen = new ArrayList<>(requirements.size());
			boolean success = true;
			for (Requirement requirement : requirements) {
				ChosenSource source = findSource(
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
			for (ChosenSource source : chosen) {
				ItemStack existing = gridStacks[source.gridIndex()];
				gridStacks[source.gridIndex()] = existing.isEmpty()
					? source.stack().copyWithCount(1)
					: existing.copyWithCount(existing.getCount() + 1);
				addPull(pulls, source);
			}
			for (int index = 0; index < network.size(); index++) {
				long used = network.get(index).remaining() - tentativeNetwork[index];
				if (used > 0) {
					NetworkSlot slot = network.get(index);
					network.set(index, new NetworkSlot(slot.key(), slot.remaining() - used));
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
		return new Plan(pulls, resultGrid);
	}

	private static @Nullable ChosenSource findSource(
		Requirement requirement,
		ItemStack[] gridStacks,
		List<NetworkSlot> network,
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
			if (!requirement.ingredient().test(key) || !canMerge(existing, key)) {
				continue;
			}
			return new ChosenSource(true, index, requirement.gridIndex(), key.copyWithCount(1), -1);
		}
		for (int index = 0; index < playerItems.size(); index++) {
			if (playerRemaining[index] <= 0) {
				continue;
			}
			ItemStack stack = playerItems.get(index);
			if (stack == null || stack.isEmpty() || !Inventory.isUsableForCrafting(stack)) {
				continue;
			}
			if (!requirement.ingredient().test(stack) || !canMerge(existing, stack)) {
				continue;
			}
			return new ChosenSource(false, -1, requirement.gridIndex(), stack.copyWithCount(1), index);
		}
		return null;
	}

	private static boolean canMerge(ItemStack existing, ItemStack candidate) {
		if (existing == null || existing.isEmpty()) {
			return true;
		}
		if (!ItemStack.isSameItemSameComponents(existing, candidate)) {
			return false;
		}
		return existing.getCount() < candidate.getMaxStackSize();
	}

	private static void addPull(List<SourcePull> pulls, ChosenSource source) {
		for (int index = 0; index < pulls.size(); index++) {
			SourcePull existing = pulls.get(index);
			if (existing.fromNetwork() == source.fromNetwork()
				&& existing.inventorySlot() == source.inventorySlot()
				&& ItemStack.isSameItemSameComponents(existing.stack(), source.stack())) {
				pulls.set(index, new SourcePull(
					existing.fromNetwork(),
					existing.stack(),
					existing.inventorySlot(),
					existing.amount() + 1
				));
				return;
			}
		}
		pulls.add(new SourcePull(source.fromNetwork(), source.stack(), source.inventorySlot(), 1));
	}
}
