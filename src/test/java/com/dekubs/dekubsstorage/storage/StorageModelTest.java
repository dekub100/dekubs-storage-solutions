package com.dekubs.dekubsstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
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

	private static UUID newNetwork(DiskStore store, UUID owner) {
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, owner);
		return networkId;
	}

	private static UUID newHub(DiskStore store, @Nullable UUID networkId) {
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		if (networkId != null) {
			store.bindHub(hubId, networkId);
		}
		return hubId;
	}

	private static UUID newHub(DiskStore store, UUID hubId, @Nullable UUID networkId) {
		store.ensureHub(hubId);
		if (networkId != null) {
			store.bindHub(hubId, networkId);
		}
		return hubId;
	}

	private static UUID install(DiskStore store, UUID hubId, int slot, String tierId) {
		ItemStack disk = disk(tierId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, slot, disk));
		return disk.get(ModComponents.DISK_ID);
	}

	private static DiskSummary installedSummary(DiskStore store, UUID hubId, int slot) {
		ItemStack disk = store.installedDiskAt(hubId, slot);
		assertNotNull(disk, "Missing installed disk at slot " + slot);
		return disk.get(ModComponents.DISK_SUMMARY);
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
	void installAssignsIdAndValidatesDuplicatesAcrossHubs() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = newNetwork(store, owner);
		UUID otherNetwork = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		UUID otherHub = newHub(store, otherNetwork);
		ItemStack disk = disk("disk_tier_1");

		assertFalse(disk.has(ModComponents.DISK_ID));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, disk));
		assertTrue(disk.has(ModComponents.DISK_ID));
		UUID diskId = disk.get(ModComponents.DISK_ID);
		assertNotNull(diskId);
		assertTrue(store.isInstalled(diskId));
		assertEquals(hub, store.getInstalledHub(diskId));
		assertEquals(network, store.getInstalledNetwork(diskId));
		assertEquals(1, store.installedDisks(network).size());
		assertEquals(1, store.hubInstalledDisks(hub).size());
		DiskRecord record = store.getRecord(diskId);
		assertNotNull(record);
		assertEquals(1_000, record.capacity());
		assertEquals(new DiskSummary(1_000, 0), disk.get(ModComponents.DISK_SUMMARY));

		assertEquals(DiskStore.InstallResult.ALREADY_INSTALLED, store.installDisk(hub, 1, disk.copy()));
		assertEquals(DiskStore.InstallResult.ALREADY_INSTALLED, store.installDisk(otherHub, 0, disk.copy()));
		assertEquals(DiskStore.InstallResult.SLOT_OCCUPIED, store.installDisk(hub, 0, disk("disk_tier_2")));
		assertTrue(store.installedDisks(otherNetwork).isEmpty());
		assertEquals(1, store.installedDisks(network).size());

		assertEquals(DiskStore.InstallResult.INVALID_DISK, store.installDisk(hub, 1, item(Items.STONE, 1)));
		assertEquals(DiskStore.InstallResult.INVALID_DISK, store.installDisk(hub, 1, disk.copyWithCount(2)));
		assertEquals(DiskStore.InstallResult.INVALID_SLOT, store.installDisk(hub, -1, disk("disk_tier_1")));
		assertEquals(DiskStore.InstallResult.HUB_MISSING, store.installDisk(UUID.randomUUID(), 0, disk("disk_tier_1")));

		ItemStack second = disk("disk_tier_2");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 1, second));
		UUID secondId = second.get(ModComponents.DISK_ID);
		assertNotNull(secondId);
		assertFalse(secondId.equals(diskId));
		assertEquals(5_000, store.getRecord(secondId).capacity());

		store.removeDisk(hub, 0);
		assertFalse(store.isInstalled(diskId));
		assertNull(store.getRecord(diskId));
		assertEquals(1, store.installedDisks(network).size());
		store.removeDisk(hub, secondId);
		assertNull(store.getRecord(secondId));
		assertTrue(store.installedDisks(network).isEmpty());
		assertEquals(2, store.networkCount());
		assertEquals(2, store.hubCount());
		assertEquals(0, store.recordCount());
	}

	@Test
	void networkDepositTakeOrderAndAggregation() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = newNetwork(store, owner);
		UUID hub = newHub(store, network);
		UUID otherNetwork = newNetwork(store, UUID.randomUUID());
		UUID otherHub = newHub(store, otherNetwork);
		UUID first = install(store, hub, 0, "disk_tier_1");
		UUID second = install(store, hub, 1, "disk_tier_1");

		assertEquals(600, store.deposit(network, item(Items.STONE, 64), 600));
		assertEquals(100, store.deposit(network, item(Items.DIRT, 64), 100));
		assertEquals(700, store.getRecord(first).storedCount());
		assertEquals(0, store.getRecord(second).storedCount());
		assertEquals(new DiskSummary(1_000, 700), installedSummary(store, hub, 0));
		assertEquals(new DiskSummary(1_000, 0), installedSummary(store, hub, 1));

		assertEquals(600, store.deposit(network, item(Items.STONE, 64), 600));
		assertEquals(900, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(300, store.getRecord(second).countOf(item(Items.STONE, 1)));
		assertEquals(new NetworkSummary(2_000, 1_300), store.summary(network));

		List<AggregatedEntry> aggregate = store.aggregate(network);
		assertEquals(2, aggregate.size());
		assertTrue(ItemStack.isSameItemSameComponents(item(Items.STONE, 1), aggregate.get(0).key()));
		assertEquals(1_200, aggregate.get(0).count());
		assertTrue(ItemStack.isSameItemSameComponents(item(Items.DIRT, 1), aggregate.get(1).key()));
		assertEquals(100, aggregate.get(1).count());

		assertEquals(350, store.take(network, item(Items.STONE, 1), 350));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(300, store.getRecord(second).countOf(item(Items.STONE, 1)));
		assertEquals(new DiskSummary(1_000, 650), installedSummary(store, hub, 0));
		assertEquals(new DiskSummary(1_000, 300), installedSummary(store, hub, 1));

		store.removeDisk(hub, 0);
		List<AggregatedEntry> afterRemoval = store.aggregate(network);
		assertEquals(1, afterRemoval.size());
		assertEquals(300, afterRemoval.get(0).count());
		assertEquals(new NetworkSummary(1_000, 300), store.summary(network));

		assertNotNull(store.getRecord(first));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(100, store.getRecord(first).countOf(item(Items.DIRT, 1)));

		ItemStack moved = disk("disk_tier_1");
		moved.set(ModComponents.DISK_ID, first);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(otherHub, 0, moved));
		assertEquals(550, store.getRecord(first).countOf(item(Items.STONE, 1)));
		assertEquals(new DiskSummary(1_000, 650), moved.get(ModComponents.DISK_SUMMARY));

		assertEquals(300, store.take(network, item(Items.STONE, 1), 1_000));
		assertEquals(0, store.getRecord(second).storedCount());
		store.removeDisk(hub, 1);
		assertNull(store.getRecord(second));
		assertFalse(store.isInstalled(second));
	}

	@Test
	void itemIdentityUsesComponents() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		UUID diskId = install(store, hub, 0, "disk_tier_2");

		ItemStack plain = item(Items.STONE, 64);
		ItemStack named = item(Items.STONE, 64);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special"));

		assertEquals(10, store.deposit(network, plain, 10));
		assertEquals(5, store.deposit(network, named, 5));
		assertEquals(7, store.deposit(network, plain, 7));
		DiskRecord record = store.getRecord(diskId);
		assertEquals(17, record.countOf(plain));
		assertEquals(5, record.countOf(named));
		assertEquals(2, record.typeCount());
		assertEquals(new DiskSummary(5_000, 22), installedSummary(store, hub, 0));

		List<AggregatedEntry> aggregate = store.aggregate(network);
		assertEquals(2, aggregate.size());
		assertEquals(17, aggregate.get(0).count());
		assertEquals(5, aggregate.get(1).count());
		assertTrue(aggregate.get(1).key().has(DataComponents.CUSTOM_NAME));

		assertEquals(5, store.take(network, named, 10));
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
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		ItemStack diskStack = disk("disk_tier_1");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, diskStack));
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		assertEquals(700, store.deposit(network, item(Items.STONE, 64), 700));

		assertTrue(store.raiseCapacityForCraft(diskId, 5_000));
		assertEquals(5_000, store.getRecord(diskId).capacity());
		assertEquals(700, store.getRecord(diskId).storedCount());
		assertFalse(store.raiseCapacityForCraft(diskId, 5_000));
		assertFalse(store.raiseCapacityForCraft(diskId, 1_000));
		assertFalse(store.raiseCapacityForCraft(UUID.randomUUID(), 5_000));
		assertFalse(store.raiseCapacityForCraft(null, 5_000));
		assertTrue(store.raiseCapacityForCraft(diskId, 25_000));
		store.refreshSummary(diskStack);
		assertEquals(new DiskSummary(25_000, 700), diskStack.get(ModComponents.DISK_SUMMARY));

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
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		UUID orphanOne = install(store, hub, 0, "disk_tier_1");
		assertEquals(120, store.deposit(network, item(Items.STONE, 64), 120));
		store.removeDisk(hub, 0);
		UUID orphanTwo = install(store, hub, 1, "disk_tier_2");
		assertEquals(60, store.deposit(network, item(Items.DIRT, 64), 60));
		store.removeDisk(hub, 1);
		UUID installed = install(store, hub, 2, "disk_tier_3");
		assertEquals(30, store.deposit(network, item(Items.IRON_INGOT, 64), 30));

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
			UUID network = newNetwork(store, null);
			UUID hub = newHub(store, network);
			ItemStack disk = disk(tier.id());
			assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, disk));
			UUID diskId = disk.get(ModComponents.DISK_ID);

			int capacity = tier.capacity();
			assertEquals(capacity, store.deposit(network, item(Items.COBBLESTONE, 64), capacity + 500));
			assertEquals(capacity, store.getRecord(diskId).storedCount());
			assertEquals(0, store.deposit(network, item(Items.COBBLESTONE, 1), 1));
			assertEquals(new DiskSummary(capacity, capacity), installedSummary(store, hub, 0));

			assertEquals(capacity, store.take(network, item(Items.COBBLESTONE, 1), capacity));
			assertEquals(0, store.getRecord(diskId).storedCount());
			assertTrue(store.getRecord(diskId).isEmpty());
			assertNotNull(store.getRecord(diskId), "Record stays while disk is installed");
		}
	}

	@Test
	void manyDisksAggregateAndDrainInOrder() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		List<UUID> diskIds = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			diskIds.add(install(store, hub, i, "disk_tier_1"));
		}

		int amount = 123_456;
		assertEquals(amount, store.deposit(network, item(Items.IRON_INGOT, 64), amount));
		assertEquals(new NetworkSummary(200_000, amount), store.summary(network));
		assertEquals(amount, store.aggregate(network).get(0).count());

		for (int i = 0; i < 123; i++) {
			assertEquals(1_000, store.getRecord(diskIds.get(i)).storedCount());
			assertEquals(new DiskSummary(1_000, 1_000), installedSummary(store, hub, i));
		}
		assertEquals(456, store.getRecord(diskIds.get(123)).storedCount());
		assertEquals(new DiskSummary(1_000, 456), installedSummary(store, hub, 123));
		assertEquals(0, store.getRecord(diskIds.get(124)).storedCount());
		assertEquals(new DiskSummary(1_000, 0), installedSummary(store, hub, 124));

		assertEquals(amount, store.take(network, item(Items.IRON_INGOT, 1), amount + 10));
		assertEquals(0, store.getRecord(diskIds.get(0)).storedCount());
		assertTrue(store.aggregate(network).isEmpty());
		assertEquals(new NetworkSummary(200_000, 0), store.summary(network));

		store.removeDisk(hub, 0);
		assertNull(store.getRecord(diskIds.get(0)));
		assertEquals(199, store.recordCount());
		assertEquals(199, store.installedDisks(network).size());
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
	void sharingAccessMapGrantsFullRoleAndSurvivesCodec() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID friend = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		UUID network = newNetwork(store, owner);
		assertFalse(store.canAccess(network, friend));
		assertTrue(store.grantNetworkAccess(network, friend, NetworkRole.FULL));
		assertFalse(store.grantNetworkAccess(network, friend, NetworkRole.FULL));
		assertFalse(store.grantNetworkAccess(network, owner, NetworkRole.FULL));
		assertTrue(store.canAccess(network, owner));
		assertTrue(store.canAccess(network, friend));
		assertFalse(store.canAccess(network, other));
		assertFalse(store.canAccess(network, null));
		assertFalse(store.canAccess(UUID.randomUUID(), friend));
		assertTrue(store.isOwnedBy(network, owner));
		assertFalse(store.isOwnedBy(network, friend));
		NetworkRecord record = store.getNetwork(network);
		assertNotNull(record);
		assertEquals(NetworkRole.FULL, record.access().get(friend));
		assertEquals(List.of(record), store.accessibleNetworks(friend));
		assertFalse(store.accessibleNetworks(other).contains(record));

		DiskStore decoded = DiskStore.CODEC.parse(
			JsonOps.INSTANCE,
			DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()
		).getOrThrow();
		NetworkRecord decodedRecord = decoded.getNetwork(network);
		assertNotNull(decodedRecord);
		assertEquals(NetworkRole.FULL, decodedRecord.access().get(friend));
		assertTrue(decoded.canAccess(network, friend));
		assertTrue(decoded.revokeNetworkAccess(network, friend));
		assertFalse(decoded.canAccess(network, friend));
		assertTrue(decoded.getNetwork(network).access().isEmpty());
	}

	@Test
	void networkLifecycleKeepsEmptyRecordsAndUnbindsHubsOnRemoval() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = UUID.randomUUID();
		NetworkRecord created = store.getOrCreateNetwork(network, owner);
		assertEquals(network, created.id());
		assertTrue(created.isOwnedBy(owner));
		assertFalse(created.isOwnedBy(UUID.randomUUID()));
		assertFalse(created.isOwnedBy(null));
		assertEquals(owner, created.owner());
		assertNull(created.name());
		assertTrue(created.access().isEmpty());
		assertTrue(created.displayName().getContents() instanceof TranslatableContents);
		TranslatableContents defaultName = (TranslatableContents) created.displayName().getContents();
		assertEquals(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY, defaultName.getKey());

		assertSame(created, store.getOrCreateNetwork(network, UUID.randomUUID()));
		assertEquals(owner, store.getNetwork(network).owner());
		assertTrue(store.isOwnedBy(network, owner));
		assertFalse(store.isOwnedBy(network, UUID.randomUUID()));
		assertFalse(store.isOwnedBy(UUID.randomUUID(), owner));
		assertFalse(store.isOwnedBy(network, null));

		NetworkRecord commandNetwork = store.getOrCreateNetwork(UUID.randomUUID(), null);
		assertNotNull(commandNetwork);
		assertFalse(store.isOwnedBy(commandNetwork.id(), owner));
		assertEquals(2, store.getNetworks().size());
		List<UUID> listedNetworks = new ArrayList<>(store.getNetworks().keySet());
		List<UUID> sortedNetworks = new ArrayList<>(List.of(network, commandNetwork.id()));
		sortedNetworks.sort(UUID::compareTo);
		assertEquals(sortedNetworks, listedNetworks);
		assertThrows(UnsupportedOperationException.class, () -> store.getNetworks().remove(network));

		UUID hub = newHub(store, network);
		UUID diskId = install(store, hub, 3, "disk_tier_1");
		assertNotNull(store.removeDisk(hub, diskId));
		assertTrue(store.installedDisks(network).isEmpty());
		assertNotNull(store.getNetwork(network));
		assertEquals(2, store.networkCount());
		assertEquals(0, store.recordCount());
		assertTrue(store.renameNetwork(network, " Base Ops "));
		assertEquals("Base Ops", created.name());
		assertFalse(created.displayName().getContents() instanceof TranslatableContents);
		assertEquals("Base Ops", created.displayName().getString());
		NetworkRecord saved = DiskStore.CODEC.parse(
			JsonOps.INSTANCE,
			DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()
		).getOrThrow().getNetwork(network);
		assertNotNull(saved);
		assertEquals("Base Ops", saved.name());
		assertTrue(store.renameNetwork(network, "   "));
		assertNull(created.name());
		assertTrue(created.displayName().getContents() instanceof TranslatableContents);
		assertFalse(store.renameNetwork(UUID.randomUUID(), "Missing"));
		assertTrue(store.removeNetwork(network).contains(hub));
		assertNull(store.getNetwork(network));
		assertFalse(store.getNetworks().containsKey(network));
		assertNull(store.getHub(hub).boundNetwork());

		UUID second = UUID.randomUUID();
		store.getOrCreateNetwork(second, owner);
		UUID secondHub = newHub(store, second);
		UUID filledId = install(store, secondHub, 1, "disk_tier_1");
		UUID emptyId = install(store, secondHub, 4, "disk_tier_2");
		assertEquals(120, store.deposit(second, item(Items.STONE, 64), 120));
		assertEquals(List.of(secondHub), store.removeNetwork(second));
		assertNull(store.getNetwork(second));
		assertNull(store.getHub(secondHub).boundNetwork());
		assertTrue(store.isInstalled(filledId));
		assertTrue(store.isInstalled(emptyId));
		assertEquals(120, store.getRecord(filledId).storedCount());
		assertNotNull(store.getRecord(emptyId));
		assertNotNull(store.getHub(secondHub));
		assertEquals(2, store.hubInstalledDisks(secondHub).size());
		assertTrue(store.installedDisks(second).isEmpty());
		assertTrue(store.deposit(second, item(Items.STONE, 1), 1) == 0);
	}

	@Test
	void swapDiskKeepsRecordsAndFailureIsAtomic() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		UUID oldId = install(store, hub, 2, "disk_tier_1");
		assertEquals(300, store.deposit(network, item(Items.STONE, 64), 300));
		ItemStack incoming = disk("disk_tier_2");

		DiskStore.SwapResult swapped = store.swapDisk(hub, 2, incoming);
		assertTrue(swapped.isSuccess());
		assertEquals(DiskStore.InstallResult.SUCCESS, swapped.result());
		assertNotNull(swapped.removedDisk());
		assertEquals(oldId, swapped.removedDisk().get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(1_000, 300), swapped.removedDisk().get(ModComponents.DISK_SUMMARY));
		UUID newId = incoming.get(ModComponents.DISK_ID);
		assertNotNull(newId);
		assertFalse(newId.equals(oldId));
		assertTrue(store.isInstalled(newId));
		assertEquals(hub, store.getInstalledHub(newId));
		assertEquals(network, store.getInstalledNetwork(newId));
		assertFalse(store.isInstalled(oldId));
		assertEquals(300, store.getRecord(oldId).storedCount());
		assertEquals(5_000, store.getRecord(newId).capacity());
		assertEquals(newId, store.installedDiskAt(hub, 2).get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(5_000, 0), installedSummary(store, hub, 2));

		ItemStack emptyReplacement = disk("disk_tier_3");
		assertEquals(DiskStore.InstallResult.SLOT_EMPTY, store.swapDisk(hub, 7, emptyReplacement).result());
		assertEquals(DiskStore.InstallResult.INVALID_DISK, store.swapDisk(hub, 2, item(Items.STONE, 1)).result());
		assertEquals(DiskStore.InstallResult.INVALID_SLOT, store.swapDisk(hub, -1, emptyReplacement).result());
		assertEquals(DiskStore.InstallResult.HUB_MISSING, store.swapDisk(UUID.randomUUID(), 2, emptyReplacement).result());
		ItemStack installedCopy = store.installedDiskAt(hub, 2);
		assertEquals(DiskStore.InstallResult.ALREADY_INSTALLED, store.swapDisk(hub, 2, installedCopy).result());
		assertFalse(emptyReplacement.has(ModComponents.DISK_ID));
		assertEquals(newId, store.installedDiskAt(hub, 2).get(ModComponents.DISK_ID));

		UUID emptyOldId = install(store, hub, 5, "disk_tier_1");
		ItemStack replacement = disk("disk_tier_1");
		DiskStore.SwapResult secondSwap = store.swapDisk(hub, 5, replacement);
		assertTrue(secondSwap.isSuccess());
		assertNotNull(secondSwap.removedDisk());
		assertEquals(emptyOldId, secondSwap.removedDisk().get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(1_000, 0), secondSwap.removedDisk().get(ModComponents.DISK_SUMMARY));
		assertNull(store.getRecord(emptyOldId));
		assertNotNull(store.getRecord(replacement.get(ModComponents.DISK_ID)));
	}

	@Test
	void networkFixedSlotsKeepPositionsAndOrder() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		ItemStack first = disk("disk_tier_1");
		ItemStack second = disk("disk_tier_2");
		ItemStack third = disk("disk_tier_3");

		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 2, first));
		assertEquals(DiskStore.InstallResult.SLOT_OCCUPIED, store.installDisk(hub, 2, third));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 5, second));
		assertEquals(5, store.highestInstalledSlot(hub));
		assertEquals(0, store.firstFreeSlot(hub));
		assertDiskOrder(store, network, first, second);
		assertEquals(List.of(2, 5), List.copyOf(store.installedDiskSlots(hub).keySet()));

		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, third));
		assertEquals(1, store.firstFreeSlot(hub));
		assertDiskOrder(store, network, third, first, second);

		ItemStack removed = store.removeDisk(hub, 2);
		assertTrue(ItemStack.matches(first, removed));
		assertNull(store.installedDiskAt(hub, 2));
		assertDiskOrder(store, network, third, second);
		assertEquals(5, store.highestInstalledSlot(hub));
		assertEquals(1, store.firstFreeSlot(hub));

		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 2, first));
		assertDiskOrder(store, network, third, first, second);
		ItemStack highest = store.removeHighestDisk(hub);
		assertTrue(ItemStack.matches(second, highest));
		assertNull(store.installedDiskAt(hub, 5));
		assertEquals(2, store.highestInstalledSlot(hub));
		assertDiskOrder(store, network, third, first);
	}

	private static void assertDiskOrder(DiskStore store, UUID networkId, ItemStack... expected) {
		List<ItemStack> installed = store.installedDisks(networkId);
		assertEquals(expected.length, installed.size());
		for (int index = 0; index < expected.length; index++) {
			assertTrue(ItemStack.matches(expected[index], installed.get(index)));
		}
	}

	@Test
	void mutationsMarkNetworksForLiveRefreshAndDrainOnce() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID hub = newHub(store, network);
		store.drainChangedNetworks();
		assertTrue(store.drainChangedNetworks().isEmpty());

		ItemStack disk = disk("disk_tier_1");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, disk));
		assertTrue(store.drainChangedNetworks().contains(network));
		assertTrue(store.drainChangedNetworks().isEmpty());

		assertEquals(20, store.deposit(network, item(Items.STONE, 20), 20));
		assertTrue(store.drainChangedNetworks().contains(network));
		assertTrue(store.drainChangedNetworks().isEmpty());

		assertEquals(5, store.take(network, item(Items.STONE, 1), 5));
		assertTrue(store.drainChangedNetworks().contains(network));
		assertTrue(store.drainChangedNetworks().isEmpty());

		store.requeueChangedNetwork(network);
		assertTrue(store.drainChangedNetworks().contains(network));
		assertTrue(store.drainChangedNetworks().isEmpty());
	}

	@Test
	void multipleHubsAggregateAndUseDeterministicOrder() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID firstHub = UUID.fromString("00000000-0000-0000-0000-000000000001");
		UUID secondHub = UUID.fromString("00000000-0000-0000-0000-000000000002");
		newHub(store, firstHub, network);
		newHub(store, secondHub, network);
		UUID firstDisk = install(store, firstHub, 0, "disk_tier_1");
		UUID secondDisk = install(store, secondHub, 0, "disk_tier_1");

		assertEquals(new NetworkSummary(2_000, 0), store.summary(network));
		assertEquals(1_500, store.deposit(network, item(Items.STONE, 64), 1_500));
		assertEquals(1_000, store.getRecord(firstDisk).storedCount());
		assertEquals(500, store.getRecord(secondDisk).storedCount());
		assertEquals(List.of(firstHub, secondHub), store.boundHubIds(network));

		assertEquals(1_200, store.take(network, item(Items.STONE, 1), 1_200));
		assertEquals(0, store.getRecord(firstDisk).storedCount());
		assertEquals(300, store.getRecord(secondDisk).storedCount());
		assertEquals(300, store.aggregate(network).get(0).count());
		assertEquals(300, store.take(network, item(Items.STONE, 1), 500));
		assertEquals(0, store.getRecord(secondDisk).storedCount());
		assertEquals(new NetworkSummary(2_000, 0), store.summary(network));
	}

	@Test
	void movingHubMovesItsDisksAndRefreshesOldAndNewNetworks() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID oldNetwork = newNetwork(store, owner);
		UUID newNetwork = newNetwork(store, owner);
		UUID oldHub = newHub(store, UUID.fromString("00000000-0000-0000-0000-000000000021"), oldNetwork);
		UUID movingHub = newHub(store, UUID.fromString("00000000-0000-0000-0000-000000000022"), oldNetwork);
		UUID oldDisk = install(store, oldHub, 0, "disk_tier_1");
		UUID movingDisk = install(store, movingHub, 2, "disk_tier_2");
		assertEquals(200, store.deposit(oldNetwork, item(Items.STONE, 64), 200));
		assertTrue(store.drainChangedNetworks().containsAll(List.of(oldNetwork)));

		assertTrue(store.bindHub(movingHub, newNetwork));
		assertEquals(newNetwork, store.getInstalledNetwork(movingDisk));
		assertEquals(newNetwork, store.getHub(movingHub).boundNetwork());
		assertEquals(5_000L, store.summary(newNetwork).capacity());
		assertEquals(0L, store.summary(newNetwork).stored());
		assertEquals(1_000L, store.summary(oldNetwork).capacity());
		assertEquals(200L, store.summary(oldNetwork).stored());
		assertEquals(oldNetwork, store.getInstalledNetwork(oldDisk));
		assertTrue(store.installedDisks(newNetwork).size() == 1);
		assertTrue(store.installedDisks(oldNetwork).size() == 1);
		assertTrue(store.hubInstalledDisks(movingHub).size() == 1);
		var changed = store.drainChangedNetworks();
		assertTrue(changed.contains(oldNetwork));
		assertTrue(changed.contains(newNetwork));

		assertEquals(5_000, store.deposit(newNetwork, item(Items.DIRT, 64), 5_000));
		assertEquals(5_000, store.getRecord(movingDisk).storedCount());
		assertEquals(800, store.deposit(oldNetwork, item(Items.DIRT, 64), 5_000));
		assertEquals(0, store.deposit(oldNetwork, item(Items.DIRT, 64), 2_000));
		assertEquals(1_000, store.getRecord(oldDisk).storedCount());
	}

	@Test
	void removingOneHubLeavesOtherHubAndNetworkIntact() {
		DiskStore store = new DiskStore();
		UUID network = newNetwork(store, UUID.randomUUID());
		UUID firstHub = UUID.fromString("00000000-0000-0000-0000-000000000011");
		UUID secondHub = UUID.fromString("00000000-0000-0000-0000-000000000012");
		newHub(store, firstHub, network);
		newHub(store, secondHub, network);
		UUID firstDisk = install(store, firstHub, 0, "disk_tier_1");
		UUID secondDisk = install(store, secondHub, 0, "disk_tier_2");
		assertEquals(1_200, store.deposit(network, item(Items.STONE, 64), 1_200));
		assertEquals(1_000, store.getRecord(firstDisk).storedCount());
		assertEquals(200, store.getRecord(secondDisk).storedCount());
		store.drainChangedNetworks();

		List<ItemStack> dropped = store.removeHub(firstHub);
		assertEquals(1, dropped.size());
		assertEquals(firstDisk, dropped.get(0).get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(1_000, 1_000), dropped.get(0).get(ModComponents.DISK_SUMMARY));
		assertNull(store.getHub(firstHub));
		assertNotNull(store.getHub(secondHub));
		assertTrue(store.isInstalled(secondDisk));
		assertFalse(store.isInstalled(firstDisk));
		assertEquals(200L, store.summary(network).stored());
		assertEquals(5_000L, store.summary(network).capacity());
		assertEquals(1, store.installedDisks(network).size());
		assertTrue(store.drainChangedNetworks().contains(network));
		assertFalse(store.getUninstalledRecords().containsKey(secondDisk));
		assertTrue(store.getUninstalledRecords().containsKey(firstDisk));
	}

	@Test
	void lazyHubRecordCreationAndHubDiskIsolation() {
		DiskStore store = new DiskStore();
		UUID hubId = UUID.randomUUID();
		HubRecord created = store.ensureHub(hubId);
		assertSame(created, store.ensureHub(hubId));
		assertNull(created.boundNetwork());
		assertTrue(created.installedDisks().isEmpty());
		assertEquals(1, store.hubCount());

		UUID firstDisk = install(store, hubId, 0, "disk_tier_1");
		UUID otherHub = newHub(store, null);
		UUID secondDisk = install(store, otherHub, 0, "disk_tier_2");
		store.removeDisk(hubId, firstDisk);
		assertTrue(store.hubInstalledDisks(hubId).isEmpty());
		assertTrue(store.isInstalled(secondDisk));
		assertEquals(1, store.hubInstalledDisks(otherHub).size());
	}
}
