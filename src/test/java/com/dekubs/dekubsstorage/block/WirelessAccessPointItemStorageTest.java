package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WirelessAccessPointItemStorageTest {
	private record Fixture(DiskStore store, UUID networkId, UUID owner, UUID hubId) {
	}

	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static Fixture networkWithSlots(String... tierIds) {
		DiskStore store = new DiskStore();
		UUID networkId = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, owner);
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		store.bindHub(hubId, networkId);
		for (int index = 0; index < tierIds.length; index++) {
			assertEquals(
				DiskStore.InstallResult.SUCCESS,
				store.installDisk(hubId, index, new ItemStack(DiskTiers.byId(tierIds[index]).item()))
			);
		}
		return new Fixture(store, networkId, owner, hubId);
	}

	private static long storedCount(DiskStore store, UUID networkId, ItemStack key) {
		List<AggregatedEntry> aggregate = store.aggregate(networkId);
		for (AggregatedEntry entry : aggregate) {
			if (ItemStack.isSameItemSameComponents(entry.key(), key.copyWithCount(1))) {
				return entry.count();
			}
		}
		return 0L;
	}

	@Test
	void commitDepositsIntoBoundNetworkAndExtractionNeedsFilter() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			() -> fixture.store(),
			fixture::networkId,
			fixture::owner
		);
		assertTrue(storage.supportsInsertion());
		assertTrue(storage.supportsExtraction());

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(64L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
			transaction.commit();
		}
		assertEquals(64L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
		assertFalse(storage.iterator().hasNext());
	}

	@Test
	void insertsRespectCapacityAndPendingAmountsWithinTransaction() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(990, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.DIRT), 990));
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner
		);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(10L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(0L, storage.insert(ItemVariant.of(Items.DIRT), 1L, transaction));
			transaction.commit();
		}
		assertEquals(1_000L, fixture.store().summary(fixture.networkId()).stored());
		assertEquals(10L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
		assertEquals(990L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.DIRT)));

		Fixture second = networkWithSlots("disk_tier_3");
		WirelessAccessPointItemStorage secondStorage = new WirelessAccessPointItemStorage(
			second::store,
			second::networkId,
			second::owner
		);
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(1_000L, secondStorage.insert(ItemVariant.of(Items.STONE), 1_000L, transaction));
			assertEquals(24_000L, secondStorage.insert(ItemVariant.of(Items.DIRT), 30_000L, transaction));
			assertEquals(0L, secondStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1L, transaction));
			transaction.commit();
		}
		assertEquals(25_000L, second.store().summary(second.networkId()).stored());
	}

	@Test
	void abortedTransactionLeavesNetworkUnchanged() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner
		);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(64L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(64L, storage.insert(ItemVariant.of(Items.DIRT), 64L, transaction));
			transaction.abort();
		}
		assertEquals(0L, fixture.store().summary(fixture.networkId()).stored());
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void rejectsMissingNetworkNoDisksAndMissingBinderAccess() {
		DiskStore store = new DiskStore();
		UUID noDisks = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		store.getOrCreateNetwork(noDisks, owner);
		UUID hub = UUID.randomUUID();
		store.ensureHub(hub);
		store.bindHub(hub, noDisks);
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> noDisks, () -> owner)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> UUID.randomUUID(), () -> owner)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> noDisks, () -> null)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> noDisks, () -> UUID.randomUUID())
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> null, () -> noDisks, () -> owner)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			transaction.commit();
		}
		assertEquals(0L, store.summary(noDisks).stored());
	}

	@Test
	void revokingBinderAccessStopsInsertionAndCancelsPendingCommit() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		UUID binder = UUID.randomUUID();
		assertTrue(fixture.store().grantNetworkAccess(fixture.networkId(), binder, NetworkRole.FULL));
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			() -> binder
		);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(32L, storage.insert(ItemVariant.of(Items.STONE), 32L, transaction));
			assertTrue(fixture.store().revokeNetworkAccess(fixture.networkId(), binder));
			transaction.commit();
		}
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.insert(ItemVariant.of(Items.STONE), 32L, transaction));
			transaction.commit();
		}
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void preservesItemComponentsOnDeposit() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner
		);
		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special Rock"));
		ItemVariant variant = ItemVariant.of(named);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(3L, storage.insert(variant, 3L, transaction));
			transaction.commit();
		}
		assertEquals(3L, storedCount(fixture.store(), fixture.networkId(), named));
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	private static WirelessAccessPointItemStorage filtered(Fixture fixture, ItemStack filter) {
		return new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner,
			() -> WirelessAccessPointBlockEntity.normalizeFilter(filter),
			() -> 0L
		);
	}

	@Test
	void extractsMatchingFilteredItemAndMarksNetworkChanged() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(64, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 64));
		assertEquals(32, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.DIRT), 32));
		fixture.store().drainChangedNetworks();
		WirelessAccessPointItemStorage storage = filtered(fixture, new ItemStack(Items.STONE));
		ItemVariant stone = ItemVariant.of(Items.STONE);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(ItemVariant.of(Items.DIRT), 64L, transaction));
			assertEquals(64L, storage.extract(stone, 64L, transaction));
			transaction.commit();
		}
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
		assertEquals(32L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.DIRT)));
		Set<UUID> changed = fixture.store().drainChangedNetworks();
		assertTrue(changed.contains(fixture.networkId()));
		assertFalse(storage.iterator().hasNext());
	}

	@Test
	void filterMatchesItemComponentsExactly() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special Rock"));
		assertEquals(10, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 10));
		assertEquals(5, fixture.store().deposit(fixture.networkId(), named, 5));
		WirelessAccessPointItemStorage storage = filtered(fixture, named);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(ItemVariant.of(Items.STONE), 10L, transaction));
			assertEquals(5L, storage.extract(ItemVariant.of(named), 10L, transaction));
			transaction.commit();
		}
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), named));
		assertEquals(10L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void emptyFilterExposesNoViewAndExtractsNothing() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(10, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 10));
		WirelessAccessPointItemStorage storage = filtered(fixture, ItemStack.EMPTY);

		assertFalse(storage.iterator().hasNext());
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(ItemVariant.of(Items.STONE), 10L, transaction));
			transaction.commit();
		}
		assertEquals(10L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void reservationsLimitFurtherExtractionAndAbortRestoresThem() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(20, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 20));
		fixture.store().drainChangedNetworks();
		WirelessAccessPointItemStorage storage = filtered(fixture, new ItemStack(Items.STONE));
		ItemVariant stone = ItemVariant.of(Items.STONE);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(15L, storage.extract(stone, 15L, transaction));
			assertEquals(5L, storage.extract(stone, 10L, transaction));
			assertEquals(0L, storage.extract(stone, 1L, transaction));
			StorageView<ItemVariant> view = storage.iterator().next();
			assertEquals(0L, view.getAmount());
			transaction.abort();
		}
		assertEquals(20L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
		assertTrue(fixture.store().drainChangedNetworks().isEmpty());
		StorageView<ItemVariant> view = storage.iterator().next();
		assertEquals(stone, view.getResource());
		assertEquals(20L, view.getAmount());
		assertEquals(20L, view.getCapacity());

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(15L, storage.extract(stone, 15L, transaction));
			assertEquals(5L, storage.extract(stone, 10L, transaction));
			transaction.commit();
		}
		assertEquals(0L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
		assertTrue(fixture.store().drainChangedNetworks().contains(fixture.networkId()));
	}

	@Test
	void pendingDepositsAreNotExtractableInSameTransaction() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(10, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 10));
		WirelessAccessPointItemStorage storage = filtered(fixture, new ItemStack(Items.STONE));
		ItemVariant stone = ItemVariant.of(Items.STONE);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(5L, storage.insert(stone, 5L, transaction));
			assertEquals(10L, storage.extract(stone, 100L, transaction));
			assertEquals(0L, storage.extract(stone, 1L, transaction));
			transaction.commit();
		}
		assertEquals(5L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void viewExtractionDelegatesAndRejectsOtherVariants() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(10, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 10));
		WirelessAccessPointItemStorage storage = filtered(fixture, new ItemStack(Items.STONE));
		StorageView<ItemVariant> view = storage.iterator().next();
		assertEquals(ItemVariant.of(Items.STONE), view.getResource());
		assertFalse(view.isResourceBlank());

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, view.extract(ItemVariant.of(Items.DIRT), 5L, transaction));
			assertEquals(4L, view.extract(ItemVariant.of(Items.STONE), 4L, transaction));
			transaction.commit();
		}
		assertEquals(6L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));
	}

	@Test
	void extractionRequiresNetworkFilterBinderAccessAndStoredItems() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		assertEquals(10, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 10));
		ItemVariant stone = ItemVariant.of(Items.STONE);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, new WirelessAccessPointItemStorage(
				fixture::store,
				fixture::networkId,
				() -> UUID.randomUUID(),
				() -> new ItemStack(Items.STONE),
				() -> 0L
			).extract(stone, 10L, transaction));
			assertEquals(0L, new WirelessAccessPointItemStorage(
				fixture::store,
				() -> UUID.randomUUID(),
				fixture::owner,
				() -> new ItemStack(Items.STONE),
				() -> 0L
			).extract(stone, 10L, transaction));
			assertEquals(0L, new WirelessAccessPointItemStorage(
				fixture::store,
				fixture::networkId,
				() -> null,
				() -> new ItemStack(Items.STONE),
				() -> 0L
			).extract(stone, 10L, transaction));
			assertEquals(0L, new WirelessAccessPointItemStorage(
				() -> null,
				fixture::networkId,
				fixture::owner,
				() -> new ItemStack(Items.STONE),
				() -> 0L
			).extract(stone, 10L, transaction));
			transaction.commit();
		}
		assertFalse(new WirelessAccessPointItemStorage(
			fixture::store,
			() -> UUID.randomUUID(),
			fixture::owner,
			() -> new ItemStack(Items.STONE),
			() -> 0L
		).iterator().hasNext());
		assertFalse(new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			() -> UUID.randomUUID(),
			() -> new ItemStack(Items.STONE),
			() -> 0L
		).iterator().hasNext());
		assertFalse(new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner,
			() -> new ItemStack(Items.DIRT),
			() -> 0L
		).iterator().hasNext());

		DiskStore emptyStore = new DiskStore();
		UUID emptyNetwork = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		emptyStore.getOrCreateNetwork(emptyNetwork, owner);
		UUID hub = UUID.randomUUID();
		emptyStore.ensureHub(hub);
		emptyStore.bindHub(hub, emptyNetwork);
		assertFalse(new WirelessAccessPointItemStorage(
			() -> emptyStore,
			() -> emptyNetwork,
			() -> owner,
			() -> new ItemStack(Items.STONE),
			() -> 0L
		).iterator().hasNext());
	}

	@Test
	void revokingBinderAccessStopsExtractionAndCancelsPendingCommit() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		UUID binder = UUID.randomUUID();
		assertTrue(fixture.store().grantNetworkAccess(fixture.networkId(), binder, NetworkRole.FULL));
		assertEquals(40, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 40));
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			() -> binder,
			() -> new ItemStack(Items.STONE),
			() -> 0L
		);
		ItemVariant stone = ItemVariant.of(Items.STONE);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(30L, storage.extract(stone, 30L, transaction));
			assertTrue(fixture.store().revokeNetworkAccess(fixture.networkId(), binder));
			transaction.commit();
		}
		assertEquals(40L, storedCount(fixture.store(), fixture.networkId(), new ItemStack(Items.STONE)));

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(stone, 10L, transaction));
			transaction.commit();
		}
		assertFalse(storage.iterator().hasNext());
	}

	@Test
	void iteratorAndVersionTrackFilterBindingAndStorageChanges() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		ItemStack[] filter = {ItemStack.EMPTY};
		long[] revision = {0L};
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			fixture::store,
			fixture::networkId,
			fixture::owner,
			() -> filter[0],
			() -> revision[0]
		);
		assertTrue(storage.getVersion() >= 0L);
		long initialVersion = storage.getVersion();
		assertFalse(storage.iterator().hasNext());

		filter[0] = new ItemStack(Items.STONE);
		revision[0]++;
		long filteredVersion = storage.getVersion();
		assertNotEquals(initialVersion, filteredVersion);
		assertFalse(storage.iterator().hasNext());

		assertEquals(5, fixture.store().deposit(fixture.networkId(), new ItemStack(Items.STONE), 5));
		long storedVersion = storage.getVersion();
		assertNotEquals(filteredVersion, storedVersion);
		assertTrue(storage.iterator().hasNext());

		revision[0]++;
		assertNotEquals(storedVersion, storage.getVersion());
		assertThrows(IllegalStateException.class, () -> {
			try (Transaction transaction = Transaction.openOuter()) {
				storage.getVersion();
			}
		});
	}
}
