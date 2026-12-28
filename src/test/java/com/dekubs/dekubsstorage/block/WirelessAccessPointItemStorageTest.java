package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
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
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static DiskStore networkWithSlotTier(String tierId) {
		DiskStore store = new DiskStore();
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, UUID.randomUUID());
		assertEquals(
			DiskStore.InstallResult.SUCCESS,
			store.installDisk(networkId, 0, new ItemStack(DiskTiers.byId(tierId).item()))
		);
		return store;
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
		DiskStore store = networkWithSlotTier("disk_tier_1");
		UUID networkId = store.getNetworks().keySet().iterator().next();
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(() -> store, () -> networkId);
		assertTrue(storage.supportsInsertion());
		assertFalse(storage.supportsExtraction());

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(0L, storage.extract(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(64L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(0L, storedCount(store, networkId, new ItemStack(Items.STONE)));
			transaction.commit();
		}
		assertEquals(64L, storedCount(store, networkId, new ItemStack(Items.STONE)));
		assertFalse(storage.iterator().hasNext());
	}

	@Test
	void insertsRespectCapacityAndPendingAmountsWithinTransaction() {
		DiskStore store = networkWithSlotTier("disk_tier_1");
		UUID networkId = store.getNetworks().keySet().iterator().next();
		assertEquals(990, store.deposit(networkId, new ItemStack(Items.DIRT), 990));
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(() -> store, () -> networkId);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(10L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(0L, storage.insert(ItemVariant.of(Items.DIRT), 1L, transaction));
			transaction.commit();
		}
		assertEquals(1_000L, store.summary(networkId).stored());
		assertEquals(10L, storedCount(store, networkId, new ItemStack(Items.STONE)));
		assertEquals(990L, storedCount(store, networkId, new ItemStack(Items.DIRT)));

		DiskStore secondStore = networkWithSlotTier("disk_tier_3");
		UUID secondNetwork = secondStore.getNetworks().keySet().iterator().next();
		WirelessAccessPointItemStorage secondStorage = new WirelessAccessPointItemStorage(() -> secondStore, () -> secondNetwork);
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(1_000L, secondStorage.insert(ItemVariant.of(Items.STONE), 1_000L, transaction));
			assertEquals(24_000L, secondStorage.insert(ItemVariant.of(Items.DIRT), 30_000L, transaction));
			assertEquals(0L, secondStorage.insert(ItemVariant.of(Items.IRON_INGOT), 1L, transaction));
			transaction.commit();
		}
		assertEquals(25_000L, secondStore.summary(secondNetwork).stored());
	}

	@Test
	void abortedTransactionLeavesNetworkUnchanged() {
		DiskStore store = networkWithSlotTier("disk_tier_1");
		UUID networkId = store.getNetworks().keySet().iterator().next();
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(() -> store, () -> networkId);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(64L, storage.insert(ItemVariant.of(Items.STONE), 64L, transaction));
			assertEquals(64L, storage.insert(ItemVariant.of(Items.DIRT), 64L, transaction));
			transaction.abort();
		}
		assertEquals(0L, store.summary(networkId).stored());
		assertEquals(0L, storedCount(store, networkId, new ItemStack(Items.STONE)));
	}

	@Test
	void rejectsMissingNetworkAndNetworkWithoutDisks() {
		DiskStore store = new DiskStore();
		UUID noDisks = UUID.randomUUID();
		store.getOrCreateNetwork(noDisks, UUID.randomUUID());
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> noDisks)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> UUID.randomUUID())
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> store, () -> null)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			assertEquals(
				0L,
				new WirelessAccessPointItemStorage(() -> null, () -> noDisks)
					.insert(ItemVariant.of(Items.STONE), 64L, transaction)
			);
			transaction.commit();
		}
		assertEquals(0L, store.summary(noDisks).stored());
	}

	@Test
	void preservesItemComponentsOnDeposit() {
		DiskStore store = networkWithSlotTier("disk_tier_1");
		UUID networkId = store.getNetworks().keySet().iterator().next();
		WirelessAccessPointItemStorage storage = new WirelessAccessPointItemStorage(() -> store, () -> networkId);
		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special Rock"));
		ItemVariant variant = ItemVariant.of(named);

		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(3L, storage.insert(variant, 3L, transaction));
			transaction.commit();
		}
		assertEquals(3L, storedCount(store, networkId, named));
		assertEquals(0L, storedCount(store, networkId, new ItemStack(Items.STONE)));
	}
}
