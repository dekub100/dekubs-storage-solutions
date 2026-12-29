package com.dekubs.dekubsstorage.compat.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NetworkOverlayDataTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack disk(String tierId) {
		return new ItemStack(DiskTiers.byId(tierId).item());
	}

	private static UUID network(DiskStore store, @Nullable String name, NetworkColor color) {
		UUID networkId = store.createNetwork(UUID.randomUUID()).id();
		if (name != null) {
			store.renameNetwork(networkId, name);
		}
		store.setNetworkColor(networkId, color);
		return networkId;
	}

	private static UUID hub(DiskStore store, @Nullable UUID networkId) {
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		if (networkId != null) {
			store.bindHub(hubId, networkId);
		}
		return hubId;
	}

	@Test
	void boundHubCapturesNameColorAndCapacity() {
		DiskStore store = new DiskStore();
		UUID networkId = network(store, "Base", NetworkColor.CYAN);
		UUID hubId = hub(store, networkId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, 0, disk("disk_tier_1")));
		assertEquals(12, store.deposit(networkId, new ItemStack(Items.STONE), 12));

		NetworkOverlayData data = NetworkOverlayData.fromHub(store, hubId);
		assertTrue(data.connected());
		assertEquals("Base", data.name());
		assertEquals(NetworkColor.CYAN, data.color());
		assertEquals(12L, data.stored());
		assertEquals(1_000L, data.capacity());
		assertEquals("Base", data.displayName().getString());

		CompoundTag tag = new CompoundTag();
		data.write(tag);
		assertEquals(data, NetworkOverlayData.read(tag));
	}

	@Test
	void unboundAndMissingHubsAreUnconnected() {
		DiskStore store = new DiskStore();
		UUID unbound = hub(store, null);
		NetworkOverlayData unboundData = NetworkOverlayData.fromHub(store, unbound);
		assertFalse(unboundData.connected());
		assertNull(unboundData.name());
		assertEquals(0L, unboundData.stored());
		assertEquals(0L, unboundData.capacity());

		assertFalse(NetworkOverlayData.fromHub(store, null).connected());
		assertFalse(NetworkOverlayData.fromHub(store, UUID.randomUUID()).connected());
	}

	@Test
	void hubSummaryAggregatesAcrossHubs() {
		DiskStore store = new DiskStore();
		UUID networkId = network(store, null, NetworkColor.RED);
		UUID first = hub(store, networkId);
		UUID second = hub(store, networkId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(first, 0, disk("disk_tier_1")));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(second, 1, disk("disk_tier_2")));
		assertEquals(5, store.deposit(networkId, new ItemStack(Items.STONE), 5));

		NetworkOverlayData data = NetworkOverlayData.fromHub(store, first);
		assertTrue(data.connected());
		assertNull(data.name());
		assertEquals(NetworkColor.RED, data.color());
		assertEquals(5L, data.stored());
		assertEquals(6_000L, data.capacity());
		assertTrue(data.displayName().getContents() instanceof TranslatableContents);
		TranslatableContents defaultName = (TranslatableContents) data.displayName().getContents();
		assertEquals(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY, defaultName.getKey());
	}

	@Test
	void accessPointCapturesOnlyNetworkIdentity() {
		DiskStore store = new DiskStore();
		UUID networkId = network(store, "Outpost", NetworkColor.LIME);
		UUID hubId = hub(store, networkId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, 0, disk("disk_tier_1")));
		assertEquals(20, store.deposit(networkId, new ItemStack(Items.DIRT), 20));

		NetworkOverlayData bound = NetworkOverlayData.fromAccessPoint(store, networkId);
		assertTrue(bound.connected());
		assertEquals("Outpost", bound.name());
		assertEquals(NetworkColor.LIME, bound.color());
		assertEquals(0L, bound.stored());
		assertEquals(0L, bound.capacity());

		assertFalse(NetworkOverlayData.fromAccessPoint(store, null).connected());
		assertFalse(NetworkOverlayData.fromAccessPoint(store, UUID.randomUUID()).connected());
	}

	@Test
	void tagCodecHandlesAbsentUnconnectedAndInvalidValues() {
		assertNull(NetworkOverlayData.read(new CompoundTag()));

		NetworkOverlayData disconnected = NetworkOverlayData.unconnected();
		CompoundTag disconnectedTag = new CompoundTag();
		disconnected.write(disconnectedTag);
		assertEquals(disconnected, NetworkOverlayData.read(disconnectedTag));

		CompoundTag invalidTag = new CompoundTag();
		invalidTag.putBoolean(NetworkOverlayData.KEY_CONNECTED, true);
		invalidTag.putInt(NetworkOverlayData.KEY_COLOR, 999);
		invalidTag.putLong(NetworkOverlayData.KEY_STORED, -5L);
		invalidTag.putLong(NetworkOverlayData.KEY_CAPACITY, -10L);
		NetworkOverlayData invalid = NetworkOverlayData.read(invalidTag);
		assertNotNull(invalid);
		assertTrue(invalid.connected());
		assertNull(invalid.name());
		assertEquals(NetworkColor.DEFAULT, invalid.color());
		assertEquals(0L, invalid.stored());
		assertEquals(0L, invalid.capacity());
	}

	@Test
	void captureDoesNotMutateStore() {
		DiskStore store = new DiskStore();
		UUID networkId = network(store, "Read Only", NetworkColor.BLUE);
		UUID hubId = hub(store, networkId);
		UUID missingHub = UUID.randomUUID();
		UUID missingNetwork = UUID.randomUUID();

		int hubs = store.hubCount();
		int networks = store.networkCount();
		int records = store.recordCount();
		long version = store.version();

		NetworkOverlayData.fromHub(store, hubId);
		NetworkOverlayData.fromHub(store, missingHub);
		NetworkOverlayData.fromAccessPoint(store, networkId);
		NetworkOverlayData.fromAccessPoint(store, missingNetwork);

		assertEquals(hubs, store.hubCount());
		assertEquals(networks, store.networkCount());
		assertEquals(records, store.recordCount());
		assertEquals(version, store.version());
		assertNull(store.getHub(missingHub));
		assertNull(store.getNetwork(missingNetwork));
		assertEquals(networkId, store.getHub(hubId).boundNetwork());
	}

	@Test
	void displayHelpersFormatSharedStrings() {
		assertEquals("1,234,567", NetworkOverlayData.formatLong(1_234_567L));
		assertTrue(NetworkOverlayData.unconnectedLine().getContents() instanceof TranslatableContents);
		assertEquals(
			"gui.dekubs_storage.not_connected",
			((TranslatableContents) NetworkOverlayData.unconnectedLine().getContents()).getKey()
		);
		NetworkOverlayData data = new NetworkOverlayData(true, "Base", NetworkColor.PURPLE, 12L, 1_000L);
		Component capacity = data.capacityLine();
		assertTrue(capacity.getContents() instanceof TranslatableContents);
		TranslatableContents contents = (TranslatableContents) capacity.getContents();
		assertEquals("gui.dekubs_storage.capacity", contents.getKey());
		assertEquals("12", contents.getArgs()[0]);
		assertEquals("1,000", contents.getArgs()[1]);
	}
}
