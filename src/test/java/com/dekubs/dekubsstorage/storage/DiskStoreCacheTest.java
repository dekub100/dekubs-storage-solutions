package com.dekubs.dekubsstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DiskStoreCacheTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack disk(String tierId) {
		return new ItemStack(DiskTiers.byId(tierId).item());
	}

	private static UUID install(DiskStore store, UUID hubId, int slot, String tierId) {
		ItemStack stack = disk(tierId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, slot, stack));
		return stack.get(ModComponents.DISK_ID);
	}

	private static UUID hub(DiskStore store, UUID networkId) {
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		if (networkId != null) {
			store.bindHub(hubId, networkId);
		}
		return hubId;
	}

	private static long stoneCount(List<AggregatedEntry> entries) {
		long total = 0L;
		for (AggregatedEntry entry : entries) {
			if (entry.key().is(Items.STONE)) {
				total += entry.count();
			}
		}
		return total;
	}

	@Test
	void aggregateIsCachedImmutableAndInvalidatedPerNetwork() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID firstNetwork = store.createNetwork(owner).id();
		UUID secondNetwork = store.createNetwork(owner).id();
		UUID firstHub = hub(store, firstNetwork);
		UUID secondHub = hub(store, secondNetwork);
		install(store, firstHub, 0, "disk_tier_3");
		install(store, secondHub, 0, "disk_tier_3");
		assertEquals(10, store.deposit(firstNetwork, new ItemStack(Items.STONE), 10));
		assertEquals(5, store.deposit(secondNetwork, new ItemStack(Items.DIRT), 5));

		List<AggregatedEntry> firstCached = store.aggregate(firstNetwork);
		List<AggregatedEntry> secondCached = store.aggregate(secondNetwork);
		assertSame(firstCached, store.aggregate(firstNetwork));
		assertSame(secondCached, store.aggregate(secondNetwork));
		assertThrows(UnsupportedOperationException.class, () -> firstCached.clear());
		long firstVersion = store.networkContentVersion(firstNetwork);
		long secondVersion = store.networkContentVersion(secondNetwork);

		long dataVersion = store.version();
		store.setDirty(false);
		assertEquals(dataVersion, store.version());
		assertSame(firstCached, store.aggregate(firstNetwork));
		store.setDirty(true);
		assertNotEquals(dataVersion, store.version());
		assertSame(firstCached, store.aggregate(firstNetwork));

		assertEquals(0, store.take(firstNetwork, new ItemStack(Items.DIRT), 1));
		assertEquals(0, store.deposit(firstNetwork, new ItemStack(Items.STONE), 0));
		assertEquals(firstVersion, store.networkContentVersion(firstNetwork));
		assertSame(firstCached, store.aggregate(firstNetwork));

		assertEquals(5, store.deposit(firstNetwork, new ItemStack(Items.STONE), 5));
		List<AggregatedEntry> firstUpdated = store.aggregate(firstNetwork);
		assertNotSame(firstCached, firstUpdated);
		assertEquals(15, stoneCount(firstUpdated));
		assertNotEquals(firstVersion, store.networkContentVersion(firstNetwork));
		assertSame(secondCached, store.aggregate(secondNetwork));
		assertEquals(secondVersion, store.networkContentVersion(secondNetwork));

		assertEquals(4, store.take(firstNetwork, new ItemStack(Items.STONE), 4));
		List<AggregatedEntry> firstTaken = store.aggregate(firstNetwork);
		assertNotSame(firstUpdated, firstTaken);
		assertEquals(11, stoneCount(firstTaken));
		assertNotEquals(store.networkContentVersion(secondNetwork), store.networkContentVersion(firstNetwork));
		assertSame(secondCached, store.aggregate(secondNetwork));
	}

	@Test
	void bindUnbindRemoveHubAndRemoveNetworkInvalidateAffectedNetworks() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID oldNetwork = store.createNetwork(owner).id();
		UUID newNetwork = store.createNetwork(owner).id();
		UUID hubId = hub(store, oldNetwork);
		UUID diskId = install(store, hubId, 0, "disk_tier_3");
		assertEquals(12, store.deposit(oldNetwork, new ItemStack(Items.STONE), 12));
		List<AggregatedEntry> oldCached = store.aggregate(oldNetwork);
		List<AggregatedEntry> newCached = store.aggregate(newNetwork);
		long oldVersion = store.networkContentVersion(oldNetwork);
		long newVersion = store.networkContentVersion(newNetwork);

		assertTrue(store.bindHub(hubId, newNetwork));
		assertEquals(12, stoneCount(store.aggregate(newNetwork)));
		assertTrue(store.aggregate(oldNetwork).isEmpty());
		assertNotSame(oldCached, store.aggregate(oldNetwork));
		assertNotSame(newCached, store.aggregate(newNetwork));
		assertNotEquals(oldVersion, store.networkContentVersion(oldNetwork));
		assertNotEquals(newVersion, store.networkContentVersion(newNetwork));
		long movedVersion = store.networkContentVersion(newNetwork);

		assertTrue(store.unbindHub(hubId));
		assertTrue(store.aggregate(newNetwork).isEmpty());
		assertNotEquals(movedVersion, store.networkContentVersion(newNetwork));
		assertTrue(store.aggregate(oldNetwork).isEmpty());

		assertTrue(store.bindHub(hubId, oldNetwork));
		assertEquals(12, stoneCount(store.aggregate(oldNetwork)));
		long reboundVersion = store.networkContentVersion(oldNetwork);
		assertEquals(1, store.removeHub(hubId).size());
		assertTrue(store.aggregate(oldNetwork).isEmpty());
		assertNotEquals(reboundVersion, store.networkContentVersion(oldNetwork));
		assertNotNull(store.getRecord(diskId));
		assertFalse(store.isInstalled(diskId));

		UUID secondHub = hub(store, oldNetwork);
		install(store, secondHub, 1, "disk_tier_3");
		assertEquals(7, store.deposit(oldNetwork, new ItemStack(Items.STONE), 7));
		List<AggregatedEntry> beforeDelete = store.aggregate(oldNetwork);
		long beforeDeleteVersion = store.networkContentVersion(oldNetwork);
		assertEquals(List.of(secondHub), store.removeNetwork(oldNetwork));
		assertTrue(store.aggregate(oldNetwork).isEmpty());
		long deletedVersion = store.networkContentVersion(oldNetwork);
		assertNotEquals(beforeDeleteVersion, deletedVersion);

		store.getOrCreateNetwork(oldNetwork, owner);
		assertEquals(deletedVersion, store.networkContentVersion(oldNetwork));
		assertTrue(store.aggregate(oldNetwork).isEmpty());
		assertTrue(store.bindHub(secondHub, oldNetwork));
		assertEquals(7, stoneCount(store.aggregate(oldNetwork)));
		assertNotSame(beforeDelete, store.aggregate(oldNetwork));
		assertNotEquals(deletedVersion, store.networkContentVersion(oldNetwork));
	}

	@Test
	void diskMutationsAndCapacityRaisesInvalidateAggregate() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = store.createNetwork(owner).id();
		UUID hubId = hub(store, network);
		UUID diskId = install(store, hubId, 0, "disk_tier_2");
		assertEquals(20, store.deposit(network, new ItemStack(Items.STONE), 20));
		List<AggregatedEntry> cached = store.aggregate(network);
		long version = store.networkContentVersion(network);

		assertTrue(store.raiseCapacityForCraft(diskId, 25_000));
		List<AggregatedEntry> raisedCached = store.aggregate(network);
		assertNotSame(cached, raisedCached);
		assertEquals(20, stoneCount(raisedCached));
		assertNotEquals(version, store.networkContentVersion(network));
		long raisedVersion = store.networkContentVersion(network);
		assertFalse(store.raiseCapacityForCraft(diskId, 25_000));
		assertSame(raisedCached, store.aggregate(network));
		assertEquals(raisedVersion, store.networkContentVersion(network));

		ItemStack replacement = disk("disk_tier_3");
		assertEquals(DiskStore.InstallResult.SLOT_EMPTY, store.swapDisk(hubId, 9, replacement).result());
		assertEquals(raisedVersion, store.networkContentVersion(network));
		assertSame(raisedCached, store.aggregate(network));

		DiskStore.SwapResult swap = store.swapDisk(hubId, 0, replacement);
		assertTrue(swap.isSuccess());
		assertTrue(store.aggregate(network).isEmpty());
		assertNotEquals(raisedVersion, store.networkContentVersion(network));
		long swappedVersion = store.networkContentVersion(network);

		ItemStack removed = swap.removedDisk();
		assertNotNull(removed);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, 1, removed));
		assertEquals(20, stoneCount(store.aggregate(network)));
		assertNotEquals(swappedVersion, store.networkContentVersion(network));
		long installedVersion = store.networkContentVersion(network);

		assertEquals(DiskStore.InstallResult.SLOT_OCCUPIED, store.installDisk(hubId, 1, disk("disk_tier_1")));
		assertEquals(installedVersion, store.networkContentVersion(network));
		assertNotNull(store.removeDisk(hubId, 1));
		assertTrue(store.aggregate(network).isEmpty());
		assertNotEquals(installedVersion, store.networkContentVersion(network));
	}

	@Test
	void codecReloadStartsEmptyCacheAndRemainsInvalidatable() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = store.createNetwork(owner).id();
		UUID hubId = hub(store, network);
		install(store, hubId, 0, "disk_tier_3");
		assertEquals(30, store.deposit(network, new ItemStack(Items.STONE), 30));
		List<AggregatedEntry> sourceAggregate = store.aggregate(network);

		DiskStore decoded = DiskStore.CODEC.parse(
			JsonOps.INSTANCE,
			DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()
		).getOrThrow();
		assertEquals(sourceAggregate, decoded.aggregate(network));
		assertEquals(0L, decoded.networkContentVersion(network));
		List<AggregatedEntry> decodedCached = decoded.aggregate(network);
		assertSame(decodedCached, decoded.aggregate(network));

		assertEquals(5, decoded.deposit(network, new ItemStack(Items.STONE), 5));
		assertEquals(35, stoneCount(decoded.aggregate(network)));
		assertNotSame(decodedCached, decoded.aggregate(network));
		assertNotEquals(0L, decoded.networkContentVersion(network));
		assertEquals(30, stoneCount(store.aggregate(network)));
	}
}
