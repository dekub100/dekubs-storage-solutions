package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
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
	void commitDepositsIntoBoundNetworkAndExtractionIsDisabled() {
		Fixture fixture = networkWithSlots("disk_tier_1");
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(
			() -> fixture.store(),
			fixture::networkId,
			fixture::owner
		);
		assertTrue(storage.supportsInsertion());
		assertFalse(storage.supportsExtraction());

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
}
