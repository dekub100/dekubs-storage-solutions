package com.dekubs.dekubsstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageModelTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack item(Item item, int count) {
		return new ItemStack(item, count);
	}

	private static ItemStack disk(String tierId) {
		DiskTier tier = DiskTiers.byId(tierId);
		assertNotNull(tier, "Missing tier " + tierId);
		return new ItemStack(tier.item());
	}

	private static UUID install(DiskStore store, UUID networkId, List<ItemStack> disks, String tierId) {
		ItemStack disk = disk(tierId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(networkId, disk));
		disks.add(disk);
		return disk.get(ModComponents.DISK_ID);
	}

	@Test
	void diskRecordDepositTakeAndCapacity() {
		DiskRecord record = new DiskRecord(100);
		assertTrue(record.isEmpty());
		assertEquals(0, record.storedCount());
		assertEquals(0, record.typeCount());
		assertEquals(100, record.remainingCapacity());

		assertEquals(64, record.deposit(item(Items.STONE, 64), 64));
		assertEquals(64, record.storedCount());
		assertEquals(1, record.typeCount());
		assertEquals(64, record.countOf(item(Items.STONE, 1)));
		assertEquals(36, record.remainingCapacity());

		assertEquals(36, record.deposit(item(Items.STONE, 64), 64));
		assertEquals(100, record.storedCount());
		assertEquals(0, record.remainingCapacity());
		assertEquals(0, record.deposit(item(Items.STONE, 1), 1));

		assertEquals(40, record.take(item(Items.STONE, 1), 40));
		assertEquals(60, record.storedCount());
		assertEquals(60, record.countOf(item(Items.STONE, 64)));
		assertEquals(0, record.take(item(Items.DIRT, 1), 1));
	}

	@Test
	void installAssignsIdAndValidatesDuplicates() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		UUID otherNetwork = UUID.randomUUID();
		ItemStack disk = disk("disk_tier_1");

		assertFalse(disk.has(ModComponents.DISK_ID));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(network, disk));
		assertTrue(disk.has(ModComponents.DISK_ID));
		UUID diskId = disk.get(ModComponents.DISK_ID);
		assertNotNull(diskId);
		assertTrue(store.isInstalled(diskId));
		assertEquals(network, store.getInstalledNetwork(diskId));
		assertEquals(1, store.getInstalledDisks(network).size());
		DiskRecord record = store.getRecord(diskId);
		assertNotNull(record);
		assertEquals(1_000, record.capacity());
		assertEquals(new DiskSummary(1_000, 0), disk.get(ModComponents.DISK_SUMMARY));

		assertEquals(DiskStore.InstallResult.ALREADY_INSTALLED, store.installDisk(network, disk.copy()));
		assertEquals(DiskStore.InstallResult.ALREADY_INSTALLED, store.installDisk(otherNetwork, disk.copy()));
		assertTrue(store.getInstalledDisks(otherNetwork).isEmpty());
		assertEquals(1, store.getInstalledDisks(network).size());

		assertEquals(DiskStore.InstallResult.INVALID_DISK, store.installDisk(network, item(Items.STONE, 1)));
		assertEquals(DiskStore.InstallResult.INVALID_DISK, store.installDisk(network, disk.copyWithCount(2)));

		ItemStack second = disk("disk_tier_2");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(network, second));
		UUID secondId = second.get(ModComponents.DISK_ID);
		assertNotNull(secondId);
		assertFalse(secondId.equals(diskId));
		assertEquals(5_000, store.getRecord(secondId).capacity());

		store.removeDisk(network, diskId);
		assertFalse(store.isInstalled(diskId));
		assertNull(store.getRecord(diskId));
		assertEquals(1, store.getInstalledDisks(network).size());
		store.removeDisk(network, secondId);
		assertNull(store.getRecord(secondId));
		assertTrue(store.getInstalledDisks(network).isEmpty());
		assertEquals(0, store.networkCount());
		assertEquals(0, store.recordCount());
	}

	@Test
	void networkDepositTakeOrderAndAggregation() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		UUID first = install(store, network, disks, "disk_tier_1");
		UUID second = install(store, network, disks, "disk_tier_1");

		assertEquals(600, store.deposit(network, disks, item(Items.STONE, 64), 600));
		assertEquals(100, store.deposit(network, disks, item(Items.DIRT, 64), 100));
		assertEquals(700, store.getRecord(first).storedCount());
		assertEquals(0, store.getRecord(second).storedCount());
		assertEquals(new DiskSummary(1_000, 700), disks.get(0).get(ModComponents.DISK_SUMMARY));
		assertEquals(new DiskSummary(1_000, 0), disks.get(1).get(ModComponents.DISK_SUMMARY));

		assertEquals(600, store.deposit(network, disks, item(Items.STONE, 64), 600));
		assertEquals(900, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(300, store.getRecord(second).countOf(item(Items.STONE, 1)));
		assertEquals(new NetworkSummary(2_000, 1_300), store.summary(network, disks));

		List<AggregatedEntry> aggregate = store.aggregate(network, disks);
		assertEquals(2, aggregate.size());
		assertTrue(ItemStack.isSameItemSameComponents(item(Items.STONE, 1), aggregate.get(0).key()));
		assertEquals(1_200, aggregate.get(0).count());
		assertTrue(ItemStack.isSameItemSameComponents(item(Items.DIRT, 1), aggregate.get(1).key()));
		assertEquals(100, aggregate.get(1).count());

		assertEquals(350, store.take(network, disks, item(Items.STONE, 1), 350));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(300, store.getRecord(second).countOf(item(Items.STONE, 1)));
		assertEquals(new DiskSummary(1_000, 650), disks.get(0).get(ModComponents.DISK_SUMMARY));
		assertEquals(new DiskSummary(1_000, 300), disks.get(1).get(ModComponents.DISK_SUMMARY));

		store.removeDisk(network, first);
		List<ItemStack> remaining = List.of(disks.get(1));
		List<AggregatedEntry> afterRemoval = store.aggregate(network, remaining);
		assertEquals(1, afterRemoval.size());
		assertEquals(300, afterRemoval.get(0).count());
		assertEquals(new NetworkSummary(1_000, 300), store.summary(network, remaining));

		assertNotNull(store.getRecord(first));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(100, store.getRecord(first).countOf(item(Items.DIRT, 1)));

		UUID otherNetwork = UUID.randomUUID();
		ItemStack moved = disk("disk_tier_1");
		moved.set(ModComponents.DISK_ID, first);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(otherNetwork, moved));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(new DiskSummary(1_000, 650), moved.get(ModComponents.DISK_SUMMARY));

		assertEquals(300, store.take(network, remaining, item(Items.STONE, 1), 1_000));
		assertEquals(0, store.getRecord(second).storedCount());
		store.removeDisk(network, second);
		assertNull(store.getRecord(second));
		assertFalse(store.isInstalled(second));
	}

	@Test
	void itemIdentityUsesComponents() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		UUID diskId = install(store, network, disks, "disk_tier_2");

		ItemStack plain = item(Items.STONE, 64);
		ItemStack named = item(Items.STONE, 64);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special"));

		assertEquals(10, store.deposit(network, disks, plain, 10));
		assertEquals(5, store.deposit(network, disks, named, 5));
		assertEquals(7, store.deposit(network, disks, plain, 7));
		DiskRecord record = store.getRecord(diskId);
		assertEquals(17, record.countOf(plain));
		assertEquals(5, record.countOf(named));
		assertEquals(2, record.typeCount());
		assertEquals(new DiskSummary(5_000, 22), disks.get(0).get(ModComponents.DISK_SUMMARY));

		List<AggregatedEntry> aggregate = store.aggregate(network, disks);
		assertEquals(2, aggregate.size());
		assertEquals(17, aggregate.get(0).count());
		assertEquals(5, aggregate.get(1).count());
		assertTrue(aggregate.get(1).key().has(DataComponents.CUSTOM_NAME));

		assertEquals(5, store.take(network, disks, named, 10));
		assertEquals(0, record.countOf(named));
		assertEquals(17, record.countOf(plain));
		assertEquals(1, record.typeCount());
	}

	@Test
	void diskRecordWithCapacityPreservesItemsAndRejectsShrink() {
		DiskRecord record = new DiskRecord(1_000);
		record.deposit(item(Items.STONE, 64), 700);
		DiskRecord upgraded = record.withCapacity(5_000);
		assertEquals(5_000, upgraded.capacity());
		assertEquals(700, upgraded.storedCount());
		assertEquals(700, upgraded.countOf(item(Items.STONE, 1)));
		assertEquals(1_000, record.capacity());
		assertEquals(700, record.storedCount());
		assertTrue(record.withCapacity(1_000).capacity() == 1_000);
		assertThrows(IllegalArgumentException.class, () -> record.withCapacity(699));
		assertThrows(IllegalArgumentException.class, () -> record.withCapacity(0));
	}

	@Test
	void craftCapacityRaiseUpdatesRecordAndSummaryIdempotently() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		UUID diskId = install(store, network, disks, "disk_tier_1");
		assertEquals(700, store.deposit(network, disks, item(Items.STONE, 64), 700));

		assertTrue(store.raiseCapacityForCraft(diskId, 5_000));
		assertEquals(5_000, store.getRecord(diskId).capacity());
		assertEquals(700, store.getRecord(diskId).storedCount());
		assertFalse(store.raiseCapacityForCraft(diskId, 5_000));
		assertFalse(store.raiseCapacityForCraft(diskId, 1_000));
		assertFalse(store.raiseCapacityForCraft(UUID.randomUUID(), 5_000));
		assertFalse(store.raiseCapacityForCraft(null, 5_000));
		assertTrue(store.raiseCapacityForCraft(diskId, 25_000));
		store.refreshSummary(disks.get(0));
		assertEquals(new DiskSummary(25_000, 700), disks.get(0).get(ModComponents.DISK_SUMMARY));

		DiskStore decoded = DiskStore.CODEC.parse(
			JsonOps.INSTANCE,
			DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()
		).getOrThrow();
		assertEquals(25_000, decoded.getRecord(diskId).capacity());
		assertEquals(700, decoded.getRecord(diskId).storedCount());
	}

	@Test
	void uninstalledRecordsCanBeListedSortedAndDeleted() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		UUID orphanOne = install(store, network, disks, "disk_tier_1");
		assertEquals(120, store.deposit(network, disks, item(Items.STONE, 64), 120));
		store.removeDisk(network, orphanOne);
		disks.clear();
		UUID orphanTwo = install(store, network, disks, "disk_tier_2");
		assertEquals(60, store.deposit(network, disks, item(Items.DIRT, 64), 60));
		store.removeDisk(network, orphanTwo);
		disks.clear();
		UUID installed = install(store, network, disks, "disk_tier_3");
		assertEquals(30, store.deposit(network, disks, item(Items.IRON_INGOT, 64), 30));

		SortedMap<UUID, DiskRecord> uninstalled = store.getUninstalledRecords();
		assertEquals(2, uninstalled.size());
		List<UUID> sorted = new ArrayList<>(uninstalled.keySet());
		List<UUID> expected = new ArrayList<>(List.of(orphanOne, orphanTwo));
		expected.sort(UUID::compareTo);
		assertEquals(expected, sorted);
		assertEquals(120, uninstalled.get(orphanOne).storedCount());
		assertEquals(60, uninstalled.get(orphanTwo).storedCount());
		assertFalse(uninstalled.containsKey(installed));

		assertFalse(store.deleteUninstalledRecord(installed));
		assertFalse(store.deleteUninstalledRecord(UUID.randomUUID()));
		assertTrue(store.deleteUninstalledRecord(orphanOne));
		assertNull(store.getRecord(orphanOne));
		assertEquals(1, store.getUninstalledRecords().size());
		assertTrue(store.isInstalled(installed));
	}

	@Test
	void tierLimitsAndLargeCounts() {
		assertEquals(
			List.of("disk_tier_1", "disk_tier_2", "disk_tier_3", "disk_tier_4", "disk_tier_5"),
			DiskTiers.all().stream().map(DiskTier::id).toList()
		);
		assertEquals(1_000, DiskTiers.byId("disk_tier_1").capacity());
		assertEquals(5_000, DiskTiers.byId("disk_tier_2").capacity());
		assertEquals(25_000, DiskTiers.byId("disk_tier_3").capacity());
		assertEquals(100_000, DiskTiers.byId("disk_tier_4").capacity());
		assertEquals(250_000, DiskTiers.byId("disk_tier_5").capacity());
		assertSame(DiskTiers.byId("disk_tier_5").item().getClass(), DiskTiers.byId("disk_tier_1").item().getClass());
		assertNotNull(com.dekubs.dekubsstorage.registry.ModItems.STORAGE_CHIP);
		assertNull(DiskTiers.forItem(com.dekubs.dekubsstorage.registry.ModItems.STORAGE_CHIP));

		for (DiskTier tier : DiskTiers.all()) {
			DiskStore store = new DiskStore();
			UUID network = UUID.randomUUID();
			List<ItemStack> disks = new ArrayList<>();
			ItemStack disk = disk(tier.id());
			assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(network, disk));
			disks.add(disk);
			UUID diskId = disk.get(ModComponents.DISK_ID);

			int capacity = tier.capacity();
			assertEquals(capacity, store.deposit(network, disks, item(Items.COBBLESTONE, 64), capacity + 500));
			assertEquals(capacity, store.getRecord(diskId).storedCount());
			assertEquals(0, store.deposit(network, disks, item(Items.COBBLESTONE, 1), 1));
			assertEquals(new DiskSummary(capacity, capacity), disk.get(ModComponents.DISK_SUMMARY));

			assertEquals(capacity, store.take(network, disks, item(Items.COBBLESTONE, 1), capacity));
			assertEquals(0, store.getRecord(diskId).storedCount());
			assertTrue(store.getRecord(diskId).isEmpty());
			assertNotNull(store.getRecord(diskId), "Record stays while disk is installed");
		}
	}

	@Test
	void manyDisksAggregateAndDrainInOrder() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		List<UUID> diskIds = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			diskIds.add(install(store, network, disks, "disk_tier_1"));
		}

		int amount = 123_456;
		assertEquals(amount, store.deposit(network, disks, item(Items.IRON_INGOT, 64), amount));
		assertEquals(new NetworkSummary(200_000, amount), store.summary(network, disks));
		List<AggregatedEntry> aggregate = store.aggregate(network, disks);
		assertEquals(1, aggregate.size());
		assertEquals(amount, aggregate.get(0).count());

		for (int i = 0; i < 123; i++) {
			assertEquals(1_000, store.getRecord(diskIds.get(i)).storedCount());
			assertEquals(new DiskSummary(1_000, 1_000), disks.get(i).get(ModComponents.DISK_SUMMARY));
		}
		assertEquals(456, store.getRecord(diskIds.get(123)).storedCount());
		assertEquals(new DiskSummary(1_000, 456), disks.get(123).get(ModComponents.DISK_SUMMARY));
		assertEquals(0, store.getRecord(diskIds.get(124)).storedCount());
		assertEquals(new DiskSummary(1_000, 0), disks.get(124).get(ModComponents.DISK_SUMMARY));

		assertEquals(amount, store.take(network, disks, item(Items.IRON_INGOT, 1), amount + 10));
		assertEquals(0, store.getRecord(diskIds.get(0)).storedCount());
		assertTrue(store.aggregate(network, disks).isEmpty());
		assertEquals(new NetworkSummary(200_000, 0), store.summary(network, disks));

		store.removeDisk(network, diskIds.get(0));
		assertNull(store.getRecord(diskIds.get(0)));
		assertEquals(199, store.recordCount());
		assertEquals(199, store.getInstalledDisks(network).size());
	}

	@Test
	void summaryTooltipListsCapacityAndStoredOnly() {
		List<Component> lines = new ArrayList<>();
		DiskSummary summary = new DiskSummary(100_000, 5_432);
		summary.addToTooltip(null, lines::add, null, null);
		assertEquals(2, lines.size());
		assertTrue(lines.get(0).getContents() instanceof TranslatableContents);
		TranslatableContents capacity = (TranslatableContents) lines.get(0).getContents();
		TranslatableContents stored = (TranslatableContents) lines.get(1).getContents();
		assertEquals("tooltip.dekubs_storage.disk.capacity", capacity.getKey());
		assertEquals("tooltip.dekubs_storage.disk.stored", stored.getKey());
		assertEquals("100,000", capacity.getArgs()[0]);
		assertEquals("5,432", stored.getArgs()[0]);
	}

	@Test
	void hubDiskSlotsKeepFixedPositionsAndOrder() {
		StorageHubBlockEntity hub = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		ItemStack first = disk("disk_tier_1");
		ItemStack second = disk("disk_tier_2");
		ItemStack third = disk("disk_tier_3");

		assertTrue(hub.installDiskAt(2, first));
		assertFalse(hub.installDiskAt(2, third));
		assertTrue(hub.installDiskAt(5, second));
		assertEquals(5, hub.highestInstalledSlot());
		assertEquals(0, hub.firstFreeSlot());
		assertDiskOrder(hub, first, second);
		assertEquals(List.of(2, 5), List.copyOf(hub.getInstalledDiskSlots().keySet()));

		assertTrue(hub.installDiskAt(0, third));
		assertEquals(1, hub.firstFreeSlot());
		assertDiskOrder(hub, third, first, second);

		ItemStack removed = hub.removeInstalledDiskAt(2);
		assertTrue(ItemStack.matches(first, removed));
		assertNull(hub.getInstalledDiskAt(2));
		assertDiskOrder(hub, third, second);
		assertEquals(5, hub.highestInstalledSlot());
		assertEquals(1, hub.firstFreeSlot());

		assertTrue(hub.installDiskAt(2, first));
		assertDiskOrder(hub, third, first, second);
		ItemStack highest = hub.removeHighestInstalledDisk();
		assertTrue(ItemStack.matches(second, highest));
		assertNull(hub.getInstalledDiskAt(5));
		assertEquals(2, hub.highestInstalledSlot());
		assertDiskOrder(hub, third, first);
	}

	private static void assertDiskOrder(StorageHubBlockEntity hub, ItemStack... expected) {
		List<ItemStack> installed = hub.getInstalledDisks();
		assertEquals(expected.length, installed.size());
		for (int index = 0; index < expected.length; index++) {
			assertTrue(ItemStack.matches(expected[index], installed.get(index)));
		}
	}
}
