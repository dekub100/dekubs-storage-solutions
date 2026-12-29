package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageHubMenuLogicTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static AggregatedEntry entry(ItemStack key, long count) {
		return new AggregatedEntry(key.copyWithCount(1), count);
	}

	private static String hoverName(AggregatedEntry entry) {
		return entry.key().getHoverName().getString();
	}

	@Test
	void queryMatchingIsCaseInsensitiveTrimmedAndMatchesNameAndId() {
		ItemStack stone = new ItemStack(Items.STONE);
		ItemStack named = new ItemStack(Items.DIRT);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special Compost"));
		assertTrue(StorageHubMenu.matchesQuery(stone, ""));
		assertTrue(StorageHubMenu.matchesQuery(stone, "   "));
		assertTrue(StorageHubMenu.matchesQuery(stone, "  STONE "));
		assertTrue(StorageHubMenu.matchesQuery(stone, "minecraft:stone"));
		assertTrue(StorageHubMenu.matchesQuery(named, "special"));
		assertTrue(StorageHubMenu.matchesQuery(named, "MINECRAFT:DIRT"));
		assertFalse(StorageHubMenu.matchesQuery(named, "stone"));
	}

	@Test
	void queryMatchingSupportsNamespacePrefix() {
		ItemStack modItem = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		assertTrue(StorageHubMenu.matchesQuery(modItem, "@dekubs"));
		assertTrue(StorageHubMenu.matchesQuery(modItem, "  @dekubs_storage "));
		assertTrue(StorageHubMenu.matchesQuery(modItem, "@DEKUB"));
		assertTrue(StorageHubMenu.matchesQuery(modItem, "@storage"));
		assertFalse(StorageHubMenu.matchesQuery(modItem, "@minecraft"));
		assertFalse(StorageHubMenu.matchesQuery(modItem, "@"));
		assertFalse(StorageHubMenu.matchesQuery(modItem, "@unknown"));
	}

	@Test
	void filteringAndSortingAreDeterministic() {
		ItemStack apple = new ItemStack(Items.APPLE);
		ItemStack namedA = new ItemStack(Items.DIRT);
		namedA.set(DataComponents.CUSTOM_NAME, Component.literal("Same"));
		namedA.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.literal("A"))));
		ItemStack namedB = new ItemStack(Items.DIRT);
		namedB.set(DataComponents.CUSTOM_NAME, Component.literal("Same"));
		namedB.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.literal("B"))));
		ItemStack stone = new ItemStack(Items.STONE);
		List<AggregatedEntry> entries = List.of(
			entry(stone, 5),
			entry(namedB, 20),
			entry(apple, 20),
			entry(namedA, 20)
		);

		List<String> first = StorageHubMenu.filterAndSort(entries, "", StorageSort.NAME_ASC).stream()
			.map(StorageHubMenuLogicTest::hoverName)
			.toList();
		assertEquals("Apple", first.get(0));
		assertEquals("Same", first.get(1));
		assertEquals("Same", first.get(2));
		assertEquals("Stone", first.get(3));
		List<AggregatedEntry> reversedInput = new ArrayList<>(entries);
		Collections.reverse(reversedInput);
		assertEquals(
			StorageHubMenu.filterAndSort(entries, "", StorageSort.NAME_ASC),
			StorageHubMenu.filterAndSort(reversedInput, "", StorageSort.NAME_ASC)
		);

		List<AggregatedEntry> byCount = StorageHubMenu.filterAndSort(entries, "", StorageSort.COUNT_DESC);
		assertEquals("Apple", hoverName(byCount.get(0)));
		assertEquals("Same", hoverName(byCount.get(1)));
		assertEquals("Same", hoverName(byCount.get(2)));
		assertEquals("Stone", hoverName(byCount.get(3)));
		assertEquals(5L, byCount.get(3).count());

		List<AggregatedEntry> byNameDesc = StorageHubMenu.filterAndSort(entries, "", StorageSort.NAME_DESC);
		assertEquals("Stone", hoverName(byNameDesc.get(0)));
		assertEquals("Same", hoverName(byNameDesc.get(1)));
		assertEquals("Same", hoverName(byNameDesc.get(2)));
		assertEquals("Apple", hoverName(byNameDesc.get(3)));

		List<AggregatedEntry> byCountAsc = StorageHubMenu.filterAndSort(entries, "", StorageSort.COUNT_ASC);
		assertEquals("Stone", hoverName(byCountAsc.get(0)));
		assertEquals(5L, byCountAsc.get(0).count());
		assertEquals("Apple", hoverName(byCountAsc.get(1)));
		assertEquals("Same", hoverName(byCountAsc.get(2)));
		assertEquals("Same", hoverName(byCountAsc.get(3)));

		List<AggregatedEntry> filtered = StorageHubMenu.filterAndSort(entries, " dirt ", StorageSort.NAME_ASC);
		assertEquals(2, filtered.size());
		assertTrue(filtered.stream().allMatch(entry -> entry.key().is(Items.DIRT)));

		assertEquals(StorageSort.NAME_DESC, StorageSort.NAME_ASC.next());
		assertEquals(StorageSort.COUNT_DESC, StorageSort.NAME_DESC.next());
		assertEquals(StorageSort.COUNT_ASC, StorageSort.COUNT_DESC.next());
		assertEquals(StorageSort.NAME_ASC, StorageSort.COUNT_ASC.next());
	}

	@Test
	void pageClampingHandlesEmptyAndOutOfRangePages() {
		int pageSize = StorageHubLimits.GRID_PAGE_SIZE;
		assertEquals(1, StorageHubMenu.totalPages(0, pageSize));
		assertEquals(1, StorageHubMenu.totalPages(pageSize, pageSize));
		assertEquals(2, StorageHubMenu.totalPages(pageSize + 1, pageSize));
		assertEquals(0, StorageHubMenu.clampPage(-5, 0, pageSize));
		assertEquals(0, StorageHubMenu.clampPage(4, 0, pageSize));
		assertEquals(2, StorageHubMenu.clampPage(99, pageSize * 2 + 1, pageSize));
		assertEquals(1, StorageHubMenu.clampPage(1, pageSize * 2, pageSize));

		assertEquals(1, StorageHubMenu.totalPages(18, StorageHubLimits.DISK_BAY_PAGE_SIZE));
		assertEquals(2, StorageHubMenu.totalPages(19, StorageHubLimits.DISK_BAY_PAGE_SIZE));
		assertEquals(1, StorageHubMenu.clampPage(1, 19, StorageHubLimits.DISK_BAY_PAGE_SIZE));
	}

	@Test
	void diskPagesKeepOneTrailingEmptyPageAndBoundInstallSlots() {
		assertEquals(1, StorageHubLimits.totalDiskPages(-1));
		assertEquals(2, StorageHubLimits.totalDiskPages(0));
		assertEquals(2, StorageHubLimits.totalDiskPages(17));
		assertEquals(3, StorageHubLimits.totalDiskPages(18));
		assertEquals(3, StorageHubLimits.totalDiskPages(35));
		assertEquals(18L, StorageHubLimits.allowedDiskSlotCount(-1));
		assertEquals(36L, StorageHubLimits.allowedDiskSlotCount(0));
		assertEquals(54L, StorageHubLimits.allowedDiskSlotCount(18));

		assertFalse(StorageHubLimits.isValidDiskSlot(-1, -1));
		assertTrue(StorageHubLimits.isValidDiskSlot(0, -1));
		assertTrue(StorageHubLimits.isValidDiskSlot(17, -1));
		assertFalse(StorageHubLimits.isValidDiskSlot(18, -1));
		assertTrue(StorageHubLimits.isValidDiskSlot(18, 0));
		assertTrue(StorageHubLimits.isValidDiskSlot(35, 0));
		assertFalse(StorageHubLimits.isValidDiskSlot(36, 0));
		assertTrue(StorageHubLimits.isValidDiskSlot(53, 18));
		assertFalse(StorageHubLimits.isValidDiskSlot(54, 18));
	}

	@Test
	void takeAmountClampingRespectsBoundsStackSizeAndStoredCount() {
		assertTrue(StorageHubMenu.isValidTakeAmount(1));
		assertTrue(StorageHubMenu.isValidTakeAmount(99));
		assertFalse(StorageHubMenu.isValidTakeAmount(0));
		assertFalse(StorageHubMenu.isValidTakeAmount(-1));
		assertFalse(StorageHubMenu.isValidTakeAmount(100));

		assertEquals(64, StorageHubMenu.clampTakeAmount(64, 64, 1_000));
		assertEquals(16, StorageHubMenu.clampTakeAmount(64, 16, 1_000));
		assertEquals(1, StorageHubMenu.clampTakeAmount(64, 64, 1));
		assertEquals(99, StorageHubMenu.clampTakeAmount(99, 99, 5_000));
		assertEquals(5, StorageHubMenu.clampTakeAmount(64, 64, 5));
		assertEquals(0, StorageHubMenu.clampTakeAmount(0, 64, 100));
		assertEquals(0, StorageHubMenu.clampTakeAmount(100, 99, 100_000));
		assertEquals(0, StorageHubMenu.clampTakeAmount(1, 64, 0));
	}

	@Test
	void cursorTakeCapacityChecksStackSizeAndMatchingCarriedItem() {
		ItemStack stone = new ItemStack(Items.STONE);
		ItemStack snowball = new ItemStack(Items.SNOWBALL);
		assertEquals(64, StorageHubMenu.cursorTakeCapacity(ItemStack.EMPTY, stone));
		assertEquals(16, StorageHubMenu.cursorTakeCapacity(ItemStack.EMPTY, snowball));
		assertEquals(40, StorageHubMenu.cursorTakeCapacity(new ItemStack(Items.STONE, 24), stone));
		assertEquals(0, StorageHubMenu.cursorTakeCapacity(new ItemStack(Items.STONE, 64), stone));
		assertEquals(0, StorageHubMenu.cursorTakeCapacity(new ItemStack(Items.DIRT, 1), stone));
		assertEquals(16, StorageHubMenu.cursorTakeCapacity(null, snowball));
	}

	@Test
	void sameCursorKeyMatchesOnlySameItemAndComponents() {
		ItemStack stone = new ItemStack(Items.STONE, 2);
		ItemStack stoneKey = new ItemStack(Items.STONE, 1);
		ItemStack namedStone = new ItemStack(Items.STONE);
		namedStone.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
		assertTrue(StorageHubMenu.isSameCursorKey(stone, stoneKey));
		assertFalse(StorageHubMenu.isSameCursorKey(stone, new ItemStack(Items.DIRT)));
		assertFalse(StorageHubMenu.isSameCursorKey(stone, namedStone));
		assertFalse(StorageHubMenu.isSameCursorKey(ItemStack.EMPTY, stoneKey));
		assertFalse(StorageHubMenu.isSameCursorKey(stone, ItemStack.EMPTY));
		assertFalse(StorageHubMenu.isSameCursorKey(null, stoneKey));
	}

	@Test
	void keyNormalizationRejectsEmptyAndIgnoresClientCount() {
		ItemStack client = new ItemStack(Items.STONE, 37);
		client.set(DataComponents.CUSTOM_NAME, Component.literal("Key"));
		ItemStack normalized = StorageHubMenu.normalizeKey(client);
		assertEquals(1, normalized.getCount());
		assertEquals(client.get(DataComponents.CUSTOM_NAME), normalized.get(DataComponents.CUSTOM_NAME));
		assertEquals(37, client.getCount());
		assertThrows(IllegalArgumentException.class, () -> StorageHubMenu.normalizeKey(ItemStack.EMPTY));
		assertThrows(IllegalArgumentException.class, () -> StorageHubMenu.normalizeKey(null));
	}

	@Test
	void inventoryCapacityMatchesPlacementRulesForStackableAndDiskItems() {
		ItemStack stone = new ItemStack(Items.STONE, 64);
		List<ItemStack> empty = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			empty.add(ItemStack.EMPTY);
		}
		assertEquals(36 * 64, StorageHubMenu.inventoryCapacityFor(stone, empty, ItemStack.EMPTY));

		List<ItemStack> full = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			full.add(new ItemStack(Items.DIRT, 64));
		}
		assertEquals(0, StorageHubMenu.inventoryCapacityFor(stone, full, ItemStack.EMPTY));
		assertEquals(0, StorageHubMenu.inventoryCapacityFor(stone, full, new ItemStack(Items.DIRT, 1)));
		assertEquals(34, StorageHubMenu.inventoryCapacityFor(stone, full, new ItemStack(Items.STONE, 30)));
		full.set(10, new ItemStack(Items.STONE, 60));
		assertEquals(4, StorageHubMenu.inventoryCapacityFor(stone, full, ItemStack.EMPTY));
		full.set(11, ItemStack.EMPTY);
		assertEquals(68, StorageHubMenu.inventoryCapacityFor(stone, full, ItemStack.EMPTY));

		ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		List<ItemStack> diskFull = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			diskFull.add(new ItemStack(Items.DIRT, 64));
		}
		assertEquals(0, StorageHubMenu.inventoryCapacityFor(disk, diskFull, ItemStack.EMPTY));
		diskFull.set(0, ItemStack.EMPTY);
		assertEquals(1, StorageHubMenu.inventoryCapacityFor(disk, diskFull, ItemStack.EMPTY));
		assertEquals(0, StorageHubMenu.inventoryCapacityFor(ItemStack.EMPTY, empty, ItemStack.EMPTY));
	}

	@Test
	void hubMenuValidityAndManagementFollowOwnerSharedAndBindingRules() {
		DiskStore store = new DiskStore();
		java.util.UUID owner = java.util.UUID.randomUUID();
		java.util.UUID friend = java.util.UUID.randomUUID();
		java.util.UUID stranger = java.util.UUID.randomUUID();
		java.util.UUID firstNetwork = java.util.UUID.randomUUID();
		java.util.UUID secondNetwork = java.util.UUID.randomUUID();
		java.util.UUID hubId = java.util.UUID.randomUUID();
		store.getOrCreateNetwork(firstNetwork, owner);
		store.getOrCreateNetwork(secondNetwork, owner);
		store.ensureHub(hubId);

		assertTrue(StorageHubMenu.isValidState(store, hubId, null, stranger));
		assertTrue(StorageHubMenu.canManageHub(store, hubId, stranger));

		store.bindHub(hubId, firstNetwork);
		assertTrue(StorageHubMenu.isValidState(store, hubId, firstNetwork, owner));
		assertFalse(StorageHubMenu.isValidState(store, hubId, null, owner));
		assertFalse(StorageHubMenu.isValidState(store, hubId, secondNetwork, owner));
		assertFalse(StorageHubMenu.isValidState(store, hubId, firstNetwork, friend));
		assertTrue(StorageHubMenu.canManageHub(store, hubId, owner));
		assertFalse(StorageHubMenu.canManageHub(store, hubId, friend));
		assertTrue(store.grantNetworkAccess(firstNetwork, friend, com.dekubs.dekubsstorage.storage.NetworkRole.FULL));
		assertTrue(StorageHubMenu.isValidState(store, hubId, firstNetwork, friend));
		assertFalse(StorageHubMenu.canManageHub(store, hubId, friend));

		store.revokeNetworkAccess(firstNetwork, friend);
		assertFalse(StorageHubMenu.isValidState(store, hubId, firstNetwork, friend));
		assertTrue(StorageHubMenu.isValidState(store, hubId, firstNetwork, owner));

		store.bindHub(hubId, secondNetwork);
		assertFalse(StorageHubMenu.isValidState(store, hubId, firstNetwork, owner));
		assertTrue(StorageHubMenu.isValidState(store, hubId, secondNetwork, owner));

		store.removeNetwork(secondNetwork);
		assertFalse(StorageHubMenu.isValidState(store, hubId, secondNetwork, owner));
		assertTrue(StorageHubMenu.isValidState(store, hubId, null, stranger));
		assertTrue(StorageHubMenu.canManageHub(store, hubId, stranger));
		assertFalse(StorageHubMenu.isValidState(store, java.util.UUID.randomUUID(), null, owner));
	}

	@Test
	void queryLengthAndInstallValidationHelpers() {
		assertTrue(StorageHubMenu.isValidQuery("a".repeat(StorageHubLimits.MAX_QUERY_LENGTH)));
		assertFalse(StorageHubMenu.isValidQuery("a".repeat(StorageHubLimits.MAX_QUERY_LENGTH + 1)));
		assertFalse(StorageHubMenu.isValidQuery(null));

		ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		assertFalse(StorageHubMenu.isInvalidDiskCount(disk));
		assertTrue(StorageHubMenu.isInvalidDiskCount(disk.copyWithCount(2)));
		assertFalse(StorageHubMenu.isInvalidDiskCount(new ItemStack(Items.STONE)));

		assertSame(StorageError.NONE, StorageHubMenu.mapInstallError(DiskStore.InstallResult.SUCCESS));
		assertSame(StorageError.INVALID_DISK, StorageHubMenu.mapInstallError(DiskStore.InstallResult.INVALID_DISK));
		assertSame(StorageError.ALREADY_INSTALLED, StorageHubMenu.mapInstallError(DiskStore.InstallResult.ALREADY_INSTALLED));
		assertSame(StorageError.INVALID_REQUEST, StorageHubMenu.mapInstallError(DiskStore.InstallResult.SLOT_OCCUPIED));
		assertSame(StorageError.INVALID_REQUEST, StorageHubMenu.mapInstallError(DiskStore.InstallResult.SLOT_EMPTY));
		assertSame(StorageError.INVALID_REQUEST, StorageHubMenu.mapInstallError(DiskStore.InstallResult.INVALID_SLOT));
		assertSame(StorageError.INVALID_REQUEST, StorageHubMenu.mapInstallError(DiskStore.InstallResult.HUB_MISSING));
		assertSame(StorageError.INVALID_REQUEST, StorageHubMenu.mapInstallError(DiskStore.InstallResult.NETWORK_MISSING));
		assertEquals("gui.dekubs_storage.error.no_disks", StorageError.NO_DISKS.translationKey());
		assertEquals("gui.dekubs_storage.error.recipe_not_found", StorageError.RECIPE_NOT_FOUND.translationKey());
		assertEquals("gui.dekubs_storage.error.missing_ingredients", StorageError.MISSING_INGREDIENTS.translationKey());
	}
}
