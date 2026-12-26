package com.dekubs.dekubsstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DiskStoreCodecTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack disk(String tierId) {
		return new ItemStack(DiskTiers.byId(tierId).item());
	}

	private static <T> T roundTrip(Codec<T> codec, T value) {
		var encoded = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
		return codec.parse(NbtOps.INSTANCE, encoded).getOrThrow();
	}

	@Test
	void diskRecordCodecRoundTripKeepsComponentsAndCounts() {
		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special"));
		DiskRecord original = new DiskRecord(10_000, List.of(
			new StoredItem(new ItemStack(Items.STONE), 5_432),
			new StoredItem(named, 7),
			new StoredItem(new ItemStack(Items.DIRT), 64)
		));

		DiskRecord decoded = roundTrip(DiskRecord.CODEC, original);
		assertEquals(10_000, decoded.capacity());
		assertEquals(5_503, decoded.storedCount());
		assertEquals(3, decoded.typeCount());
		assertEquals(5_432, decoded.countOf(new ItemStack(Items.STONE)));
		assertEquals(7, decoded.countOf(named));
		assertEquals(64, decoded.countOf(new ItemStack(Items.DIRT)));
		assertEquals(original.items(), decoded.items());
	}

	@Test
	void diskSummaryCodecRoundTrip() {
		DiskSummary original = new DiskSummary(100_000, 5_432, 17);
		DiskSummary decoded = roundTrip(DiskSummary.CODEC, original);
		assertEquals(original, decoded);
	}

	@Test
	void diskStoreCodecRoundTripKeepsNetworksAndContents() {
		DiskStore store = new DiskStore();
		UUID firstNetwork = UUID.randomUUID();
		UUID secondNetwork = UUID.randomUUID();
		List<ItemStack> firstDisks = List.of(disk("disk_tier_1"), disk("disk_tier_2"));
		for (ItemStack disk : firstDisks) {
			assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(firstNetwork, disk));
		}
		ItemStack secondDisk = disk("disk_tier_3");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(secondNetwork, secondDisk));

		store.deposit(firstNetwork, firstDisks, new ItemStack(Items.STONE), 1_250);
		store.deposit(firstNetwork, firstDisks, new ItemStack(Items.DIRT), 64);
		store.deposit(secondNetwork, List.of(secondDisk), new ItemStack(Items.IRON_INGOT), 30_000);

		DiskStore decoded = roundTrip(DiskStore.CODEC, store);
		assertEquals(3, decoded.recordCount());
		assertEquals(2, decoded.networkCount());
		assertEquals(2, decoded.getInstalledDisks(firstNetwork).size());
		assertEquals(1, decoded.getInstalledDisks(secondNetwork).size());
		assertTrue(decoded.isInstalled(firstDisks.get(0).get(ModComponents.DISK_ID)));
		assertTrue(decoded.isInstalled(secondDisk.get(ModComponents.DISK_ID)));
		assertTrue(decoded.getInstalledNetwork(secondDisk.get(ModComponents.DISK_ID)).equals(secondNetwork));

		assertEquals(1_000, decoded.getRecord(firstDisks.get(0).get(ModComponents.DISK_ID)).storedCount());
		assertEquals(250, decoded.getRecord(firstDisks.get(1).get(ModComponents.DISK_ID)).countOf(new ItemStack(Items.STONE)));
		assertEquals(64, decoded.getRecord(firstDisks.get(1).get(ModComponents.DISK_ID)).countOf(new ItemStack(Items.DIRT)));
		assertEquals(25_000, decoded.getRecord(secondDisk.get(ModComponents.DISK_ID)).capacity());
		assertEquals(25_000, decoded.getRecord(secondDisk.get(ModComponents.DISK_ID)).storedCount());

		List<AggregatedEntry> aggregate = decoded.aggregate(firstNetwork, firstDisks);
		assertEquals(2, aggregate.size());
		assertEquals(1_250, aggregate.get(0).count());
		assertEquals(64, aggregate.get(1).count());
		assertEquals(new NetworkSummary(6_000, 1_314, 2), decoded.summary(firstNetwork, firstDisks));
	}

	@Test
	void missingFieldsDecodeToEmptyStore() {
		DiskStore decoded = DiskStore.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
		assertEquals(0, decoded.recordCount());
		assertEquals(0, decoded.networkCount());
	}

	@Test
	void corruptedAndStaleEntriesAreSanitized() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		UUID otherNetwork = UUID.randomUUID();
		List<ItemStack> disks = new ArrayList<>();
		ItemStack firstDisk = disk("disk_tier_1");
		ItemStack secondDisk = disk("disk_tier_1");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(network, firstDisk));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(network, secondDisk));
		disks.add(firstDisk);
		disks.add(secondDisk);
		UUID firstId = firstDisk.get(ModComponents.DISK_ID);
		UUID secondId = secondDisk.get(ModComponents.DISK_ID);
		store.deposit(network, disks, new ItemStack(Items.STONE), 800);
		store.deposit(network, disks, new ItemStack(Items.DIRT), 300);

		JsonElement encoded = DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow();
		JsonObject root = encoded.getAsJsonObject();
		JsonArray diskEntries = root.getAsJsonArray("disks");
		JsonArray networkEntries = root.getAsJsonArray("networks");

		// A duplicate disk entry with the same UUID and a different capacity. First wins.
		JsonObject duplicateDisk = diskEntries.get(0).deepCopy().getAsJsonObject();
		JsonObject duplicateRecord = duplicateDisk.getAsJsonObject("record");
		duplicateRecord.addProperty("capacity", 999);
		diskEntries.add(duplicateDisk);

		// A malformed disk entry is skipped without dropping the valid entries.
		JsonObject malformedDisk = new JsonObject();
		malformedDisk.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		JsonObject malformedRecord = new JsonObject();
		malformedRecord.addProperty("capacity", -5);
		malformedDisk.add("record", malformedRecord);
		diskEntries.add(malformedDisk);

		// A stale installed marker for a missing disk record and a duplicate marker under a second network.
		JsonObject staleNetwork = new JsonObject();
		staleNetwork.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		JsonArray staleDisks = new JsonArray();
		staleDisks.add(UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		staleNetwork.add("disks", staleDisks);
		networkEntries.add(staleNetwork);

		JsonObject duplicateNetwork = new JsonObject();
		duplicateNetwork.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, otherNetwork).getOrThrow());
		JsonArray duplicateDisks = new JsonArray();
		duplicateDisks.add(UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, firstId).getOrThrow());
		duplicateDisks.add(UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, secondId).getOrThrow());
		duplicateNetwork.add("disks", duplicateDisks);
		networkEntries.add(duplicateNetwork);

		// Duplicate entries inside the original network list are harmless.
		JsonObject originalNetwork = networkEntries.get(0).deepCopy().getAsJsonObject();
		originalNetwork.getAsJsonArray("disks").add(UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, firstId).getOrThrow());
		networkEntries.add(originalNetwork);

		DataResult<DiskStore> result = DiskStore.CODEC.parse(JsonOps.INSTANCE, root);
		List<String> errors = new ArrayList<>();
		DiskStore decoded = result.resultOrPartial(errors::add)
			.orElseThrow(() -> new AssertionError("Store should decode partially: " + errors));
		assertFalse(errors.isEmpty(), "Malformed disk entry should be reported");

		assertEquals(2, decoded.recordCount());
		assertEquals(1_000, decoded.getRecord(firstId).capacity());
		assertEquals(1_000, decoded.getRecord(firstId).storedCount());
		assertEquals(100, decoded.getRecord(secondId).storedCount());
		assertEquals(1, decoded.networkCount());
		assertEquals(network, decoded.getInstalledNetwork(firstId));
		assertEquals(network, decoded.getInstalledNetwork(secondId));
		assertEquals(2, decoded.getInstalledDisks(network).size());
		assertTrue(decoded.getInstalledDisks(otherNetwork).isEmpty());
		assertNull(decoded.getRecord(UUID.randomUUID()));
	}

	@Test
	void overCapacityRecordIsTrimmedOnDecode() {
		DiskRecord decoded = new DiskRecord(100, List.of(
			new StoredItem(new ItemStack(Items.STONE), 80),
			new StoredItem(new ItemStack(Items.DIRT), 50),
			new StoredItem(new ItemStack(Items.IRON_INGOT), 10)
		));
		assertEquals(100, decoded.storedCount());
		assertEquals(80, decoded.countOf(new ItemStack(Items.STONE)));
		assertEquals(20, decoded.countOf(new ItemStack(Items.DIRT)));
		assertEquals(0, decoded.countOf(new ItemStack(Items.IRON_INGOT)));
		assertEquals(2, decoded.typeCount());
		assertEquals(0, decoded.remainingCapacity());
	}

	@Test
	void duplicateStoredItemsMergeAndNormalizeCount() {
		DiskRecord original = new DiskRecord(5_000, List.of(
			new StoredItem(new ItemStack(Items.STONE, 2), 3)
		));
		JsonElement encoded = DiskRecord.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
		JsonObject root = encoded.getAsJsonObject();
		JsonObject duplicate = root.getAsJsonArray("items").get(0).deepCopy().getAsJsonObject();
		duplicate.addProperty("count", 4);
		root.getAsJsonArray("items").add(duplicate);
		// A zero count entry is rejected by the codec and skipped.
		JsonObject invalid = duplicate.deepCopy();
		invalid.addProperty("count", 0);
		root.getAsJsonArray("items").add(invalid);

		List<String> errors = new ArrayList<>();
		DiskRecord decoded = DiskRecord.CODEC.parse(JsonOps.INSTANCE, root)
			.resultOrPartial(errors::add)
			.orElseThrow(() -> new AssertionError("Record should decode partially: " + errors));
		assertEquals(7, decoded.countOf(new ItemStack(Items.STONE)));
		assertEquals(1, decoded.typeCount());
		assertEquals(7, decoded.storedCount());
		assertNotNull(decoded.items().get(0).key());
	}
}
