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
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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

	private static JsonObject diskEntry(int slot, ItemStack stack) {
		JsonObject entry = new JsonObject();
		entry.addProperty("slot", slot);
		entry.add("disk", ItemStack.CODEC.encodeStart(JsonOps.INSTANCE, stack).getOrThrow());
		return entry;
	}

	private static JsonObject findNetwork(JsonArray networks, JsonElement id) {
		for (JsonElement element : networks) {
			JsonObject network = element.getAsJsonObject();
			if (id.equals(network.get("id"))) {
				return network;
			}
		}
		throw new AssertionError("Missing network " + id);
	}

	private static JsonObject findHub(JsonArray hubs, UUID id) {
		JsonElement idJson = UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, id).getOrThrow();
		for (JsonElement element : hubs) {
			JsonObject hub = element.getAsJsonObject();
			if (idJson.equals(hub.get("id"))) {
				return hub;
			}
		}
		throw new AssertionError("Missing hub " + id);
	}

	private static JsonArray getOrCreateArray(JsonObject object, String name) {
		if (object.has(name)) {
			return object.getAsJsonArray(name);
		}
		JsonArray array = new JsonArray();
		object.add(name, array);
		return array;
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
		DiskSummary original = new DiskSummary(100_000, 5_432);
		DiskSummary decoded = roundTrip(DiskSummary.CODEC, original);
		assertEquals(original, decoded);
	}

	@Test
	void hubRecordCodecRoundTripsBoundNetworkAndDiskSlots() {
		UUID id = UUID.randomUUID();
		UUID networkId = UUID.randomUUID();
		ItemStack disk = disk("disk_tier_2");
		UUID diskId = UUID.randomUUID();
		disk.set(ModComponents.DISK_ID, diskId);

		JsonObject encodedInput = new JsonObject();
		encodedInput.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, id).getOrThrow());
		encodedInput.add("bound_network", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, networkId).getOrThrow());
		JsonArray disks = new JsonArray();
		disks.add(diskEntry(3, disk));
		encodedInput.add("disks", disks);

		HubRecord decoded = HubRecord.CODEC.parse(JsonOps.INSTANCE, encodedInput).getOrThrow();
		assertEquals(id, decoded.id());
		assertEquals(networkId, decoded.boundNetwork());
		assertEquals(List.of(3), List.copyOf(decoded.installedDiskSlots().keySet()));
		assertEquals(diskId, decoded.installedDiskSlots().get(3).get(ModComponents.DISK_ID));

		HubRecord nbtDecoded = roundTrip(HubRecord.CODEC, decoded);
		assertEquals(decoded.id(), nbtDecoded.id());
		assertEquals(decoded.boundNetwork(), nbtDecoded.boundNetwork());
		assertNull(nbtDecoded.location());
		assertEquals(1, nbtDecoded.diskEntries().size());
		assertEquals(3, nbtDecoded.diskEntries().get(0).slot());

		EndpointLocation location = new EndpointLocation(
			Identifier.fromNamespaceAndPath("minecraft", "overworld"),
			new BlockPos(12, 64, -30)
		);
		HubRecord withLocation = new HubRecord(id, networkId, location);
		HubRecord decodedLocation = roundTrip(HubRecord.CODEC, withLocation);
		assertEquals(location, decodedLocation.location());
	}

	@Test
	void accessPointLocationRecordsRoundTripAndSanitize() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = store.createNetwork(owner).id();
		UUID otherNetwork = store.createNetwork(owner).id();
		UUID hub = UUID.randomUUID();
		store.ensureHub(hub);
		store.bindHub(hub, network);
		EndpointLocation hubLocation = new EndpointLocation(
			Identifier.fromNamespaceAndPath("minecraft", "overworld"),
			new BlockPos(10, 64, -20)
		);
		assertTrue(store.updateHubLocation(hub, hubLocation));
		assertFalse(store.updateHubLocation(hub, hubLocation));
		EndpointLocation accessPointLocation = new EndpointLocation(
			Identifier.fromNamespaceAndPath("minecraft", "the_nether"),
			new BlockPos(1, 2, 3)
		);
		assertTrue(store.setAccessPointBinding(accessPointLocation, network));
		assertFalse(store.setAccessPointBinding(accessPointLocation, network));
		assertEquals(
			List.of(new AccessPointRecord(accessPointLocation, network)),
			store.accessPointsForNetwork(network)
		);

		DiskStore decoded = roundTrip(DiskStore.CODEC, store);
		assertEquals(hubLocation, decoded.getHub(hub).location());
		assertEquals(
			List.of(new AccessPointRecord(accessPointLocation, network)),
			decoded.accessPointsForNetwork(network)
		);

		JsonObject root = DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow().getAsJsonObject();
		JsonArray accessPoints = new JsonArray();
		accessPoints.add(AccessPointRecord.CODEC.encodeStart(
			JsonOps.INSTANCE,
			new AccessPointRecord(accessPointLocation, network)
		).getOrThrow());
		accessPoints.add(AccessPointRecord.CODEC.encodeStart(
			JsonOps.INSTANCE,
			new AccessPointRecord(accessPointLocation, otherNetwork)
		).getOrThrow());
		EndpointLocation staleLocation = new EndpointLocation(
			Identifier.fromNamespaceAndPath("minecraft", "the_end"),
			new BlockPos(4, 5, 6)
		);
		accessPoints.add(AccessPointRecord.CODEC.encodeStart(
			JsonOps.INSTANCE,
			new AccessPointRecord(staleLocation, UUID.randomUUID())
		).getOrThrow());
		root.add("access_points", accessPoints);
		DiskStore sanitized = DiskStore.CODEC.parse(JsonOps.INSTANCE, root).getOrThrow();
		assertEquals(
			List.of(new AccessPointRecord(accessPointLocation, network)),
			sanitized.accessPointsForNetwork(network)
		);
		assertTrue(sanitized.accessPointsForNetwork(otherNetwork).isEmpty());
	}

	@Test
	void networkRecordCodecRoundTripsOptionalFieldsAccess() {
		UUID id = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		UUID friend = UUID.randomUUID();

		JsonObject encodedInput = new JsonObject();
		encodedInput.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, id).getOrThrow());
		encodedInput.add("owner", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, owner).getOrThrow());
		encodedInput.addProperty("name", "Base Ops");
		JsonObject access = new JsonObject();
		access.addProperty(friend.toString(), "full");
		access.addProperty(owner.toString(), "full");
		encodedInput.add("access", access);
		// Old worlds may still have a disks field; it is ignored by the codec.
		JsonArray legacyDisks = new JsonArray();
		legacyDisks.add(diskEntry(3, disk("disk_tier_2")));
		encodedInput.add("disks", legacyDisks);

		NetworkRecord decoded = NetworkRecord.CODEC.parse(JsonOps.INSTANCE, encodedInput).getOrThrow();
		assertEquals(id, decoded.id());
		assertEquals(owner, decoded.owner());
		assertEquals("Base Ops", decoded.name());
		assertEquals(Map.of(friend, NetworkRole.FULL), decoded.access());
		assertTrue(decoded.isOwnedBy(owner));
		assertFalse(decoded.isOwnedBy(friend));

		NetworkRecord nbtDecoded = roundTrip(NetworkRecord.CODEC, decoded);
		assertEquals(decoded.id(), nbtDecoded.id());
		assertEquals(decoded.owner(), nbtDecoded.owner());
		assertEquals(decoded.name(), nbtDecoded.name());
		assertEquals(decoded.access(), nbtDecoded.access());

		JsonObject encodedAgain = NetworkRecord.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow().getAsJsonObject();
		assertTrue(encodedAgain.getAsJsonObject("access").has(friend.toString()));
		assertFalse(encodedAgain.getAsJsonObject("access").has(owner.toString()));
		assertFalse(encodedAgain.has("disks"));
	}

	@Test
	void networkRecordCodecOmitsAbsentOptionalFieldsAndRejectsUnknownRoles() {
		UUID id = UUID.randomUUID();
		NetworkRecord minimal = new NetworkRecord(id, null);
		JsonObject encoded = NetworkRecord.CODEC.encodeStart(JsonOps.INSTANCE, minimal).getOrThrow().getAsJsonObject();
		assertTrue(encoded.has("id"));
		assertFalse(encoded.has("owner"));
		assertFalse(encoded.has("name"));
		assertFalse(encoded.has("access"));
		assertFalse(encoded.has("disks"));

		NetworkRecord decoded = NetworkRecord.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		assertEquals(id, decoded.id());
		assertNull(decoded.owner());
		assertNull(decoded.name());
		assertTrue(decoded.access().isEmpty());

		JsonObject invalid = new JsonObject();
		invalid.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, id).getOrThrow());
		JsonObject access = new JsonObject();
		access.addProperty(UUID.randomUUID().toString(), "admin");
		invalid.add("access", access);
		DataResult<NetworkRecord> result = NetworkRecord.CODEC.parse(JsonOps.INSTANCE, invalid);
		assertTrue(result.error().isPresent());
	}

	@Test
	void diskStoreCodecRoundTripKeepsHubsNetworksAndContents() {
		DiskStore store = new DiskStore();
		UUID firstNetwork = UUID.randomUUID();
		UUID secondNetwork = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		store.getOrCreateNetwork(firstNetwork, owner);
		store.getOrCreateNetwork(secondNetwork, owner);
		UUID firstHub = UUID.randomUUID();
		UUID secondHub = UUID.randomUUID();
		store.ensureHub(firstHub);
		store.ensureHub(secondHub);
		store.bindHub(firstHub, firstNetwork);
		store.bindHub(secondHub, secondNetwork);
		List<ItemStack> firstDisks = List.of(disk("disk_tier_1"), disk("disk_tier_2"));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(firstHub, 0, firstDisks.get(0)));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(firstHub, 2, firstDisks.get(1)));
		ItemStack secondDisk = disk("disk_tier_3");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(secondHub, 4, secondDisk));

		store.deposit(firstNetwork, new ItemStack(Items.STONE), 1_250);
		store.deposit(firstNetwork, new ItemStack(Items.DIRT), 64);
		store.deposit(secondNetwork, new ItemStack(Items.IRON_INGOT), 30_000);

		DiskStore decoded = roundTrip(DiskStore.CODEC, store);
		assertEquals(3, decoded.recordCount());
		assertEquals(2, decoded.networkCount());
		assertEquals(2, decoded.hubCount());
		assertEquals(2, decoded.installedDisks(firstNetwork).size());
		assertEquals(1, decoded.installedDisks(secondNetwork).size());
		assertEquals(List.of(0, 2), List.copyOf(decoded.installedDiskSlots(firstHub).keySet()));
		assertEquals(List.of(4), List.copyOf(decoded.installedDiskSlots(secondHub).keySet()));
		assertEquals(owner, decoded.getNetwork(firstNetwork).owner());
		assertEquals(owner, decoded.getNetwork(secondNetwork).owner());
		assertEquals(firstNetwork, decoded.getHub(firstHub).boundNetwork());
		assertEquals(secondNetwork, decoded.getHub(secondHub).boundNetwork());
		assertTrue(decoded.isOwnedBy(firstNetwork, owner));
		assertTrue(decoded.isInstalled(firstDisks.get(0).get(ModComponents.DISK_ID)));
		assertTrue(decoded.isInstalled(secondDisk.get(ModComponents.DISK_ID)));
		assertEquals(secondHub, decoded.getInstalledHub(secondDisk.get(ModComponents.DISK_ID)));
		assertEquals(secondNetwork, decoded.getInstalledNetwork(secondDisk.get(ModComponents.DISK_ID)));

		assertEquals(1_000, decoded.getRecord(firstDisks.get(0).get(ModComponents.DISK_ID)).storedCount());
		assertEquals(250, decoded.getRecord(firstDisks.get(1).get(ModComponents.DISK_ID)).countOf(new ItemStack(Items.STONE)));
		assertEquals(64, decoded.getRecord(firstDisks.get(1).get(ModComponents.DISK_ID)).countOf(new ItemStack(Items.DIRT)));
		assertEquals(25_000, decoded.getRecord(secondDisk.get(ModComponents.DISK_ID)).capacity());
		assertEquals(25_000, decoded.getRecord(secondDisk.get(ModComponents.DISK_ID)).storedCount());

		List<AggregatedEntry> aggregate = decoded.aggregate(firstNetwork);
		assertEquals(2, aggregate.size());
		assertEquals(1_250, aggregate.get(0).count());
		assertEquals(64, aggregate.get(1).count());
		assertEquals(new NetworkSummary(6_000, 1_314), decoded.summary(firstNetwork));
	}

	@Test
	void missingFieldsDecodeToEmptyStore() {
		DiskStore decoded = DiskStore.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
		assertEquals(0, decoded.recordCount());
		assertEquals(0, decoded.networkCount());
		assertEquals(0, decoded.hubCount());
	}

	@Test
	void corruptedAndStaleEntriesAreSanitized() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		UUID otherNetwork = UUID.randomUUID();
		UUID orphanNetwork = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		store.getOrCreateNetwork(network, owner);
		store.getOrCreateNetwork(otherNetwork, owner);
		store.getOrCreateNetwork(orphanNetwork, owner);

		UUID networkHub = UUID.randomUUID();
		UUID otherHub = UUID.randomUUID();
		UUID orphanHub = UUID.randomUUID();
		store.ensureHub(networkHub);
		store.ensureHub(otherHub);
		store.ensureHub(orphanHub);
		store.bindHub(networkHub, network);
		store.bindHub(otherHub, otherNetwork);
		store.bindHub(orphanHub, orphanNetwork);

		ItemStack firstDisk = disk("disk_tier_1");
		ItemStack secondDisk = disk("disk_tier_1");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(networkHub, 0, firstDisk));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(networkHub, 1, secondDisk));
		UUID firstId = firstDisk.get(ModComponents.DISK_ID);
		UUID secondId = secondDisk.get(ModComponents.DISK_ID);
		store.deposit(network, new ItemStack(Items.STONE), 800);
		store.deposit(network, new ItemStack(Items.DIRT), 300);

		ItemStack orphanDisk = disk("disk_tier_2");
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(orphanHub, 0, orphanDisk));
		UUID orphanId = orphanDisk.get(ModComponents.DISK_ID);
		store.deposit(orphanNetwork, new ItemStack(Items.IRON_INGOT), 60);
		ItemStack orphanStack = store.removeDisk(orphanHub, 0);
		assertNotNull(orphanStack);

		JsonElement encoded = DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow();
		JsonObject root = encoded.getAsJsonObject();
		JsonArray diskEntries = root.getAsJsonArray("disks");
		JsonArray networkEntries = root.getAsJsonArray("networks");
		JsonArray hubEntries = root.getAsJsonArray("hubs");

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

		// A duplicate network id with different metadata is ignored and the first entry wins.
		JsonElement networkIdJson = UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, network).getOrThrow();
		JsonObject originalNetwork = findNetwork(networkEntries, networkIdJson);
		JsonObject duplicateNetwork = originalNetwork.deepCopy().getAsJsonObject();
		duplicateNetwork.add("owner", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		duplicateNetwork.addProperty("name", "Should Not Win");
		networkEntries.add(duplicateNetwork);

		// A disk UUID already installed in the first hub is skipped in the second hub.
		JsonObject otherHubObject = findHub(hubEntries, otherHub);
		JsonArray otherHubDisks = getOrCreateArray(otherHubObject, "disks");
		otherHubDisks.add(diskEntry(0, firstDisk));

		// Existing orphan record is reused, slot duplicates first win, invalid stacks drop,
		// a missing record is created empty, and a missing disk id is assigned.
		JsonObject orphanHubObject = findHub(hubEntries, orphanHub);
		JsonArray orphanDisks = getOrCreateArray(orphanHubObject, "disks");
		orphanDisks.add(diskEntry(2, orphanStack));

		UUID missingRecordId = UUID.randomUUID();
		ItemStack missingRecordDisk = disk("disk_tier_2");
		missingRecordDisk.set(ModComponents.DISK_ID, missingRecordId);
		orphanDisks.add(diskEntry(3, missingRecordDisk));

		JsonObject duplicateSlot = diskEntry(3, disk("disk_tier_5"));
		orphanDisks.add(duplicateSlot);

		orphanDisks.add(diskEntry(4, disk("disk_tier_3")));
		orphanDisks.add(diskEntry(5, new ItemStack(Items.STONE)));

		// A hub bound to a missing network is unbound on load.
		JsonObject orphanHubDuplicate = new JsonObject();
		orphanHubDuplicate.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		orphanHubDuplicate.add(
			"bound_network",
			UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, UUID.randomUUID()).getOrThrow()
		);
		hubEntries.add(orphanHubDuplicate);

		DataResult<DiskStore> result = DiskStore.CODEC.parse(JsonOps.INSTANCE, root);
		List<String> errors = new ArrayList<>();
		DiskStore decoded = result.resultOrPartial(errors::add)
			.orElseThrow(() -> new AssertionError("Store should decode partially: " + errors));
		assertFalse(errors.isEmpty(), "Malformed disk entry should be reported");

		assertEquals(5, decoded.recordCount());
		assertEquals(1_000, decoded.getRecord(firstId).capacity());
		assertEquals(1_000, decoded.getRecord(firstId).storedCount());
		assertEquals(100, decoded.getRecord(secondId).storedCount());
		assertEquals(60, decoded.getRecord(orphanId).storedCount());
		assertEquals(5_000, decoded.getRecord(missingRecordId).capacity());
		assertEquals(0, decoded.getRecord(missingRecordId).storedCount());

		assertEquals(3, decoded.networkCount());
		assertEquals(4, decoded.hubCount());
		assertTrue(decoded.boundHubIds(network).contains(networkHub));
		assertEquals(owner, decoded.getNetwork(network).owner());
		assertNull(decoded.getNetwork(network).name());
		assertEquals(List.of(0, 1), List.copyOf(decoded.installedDiskSlots(networkHub).keySet()));
		assertEquals(networkHub, decoded.getInstalledHub(firstId));
		assertEquals(network, decoded.getInstalledNetwork(firstId));
		assertEquals(networkHub, decoded.getInstalledHub(secondId));
		assertTrue(decoded.installedDisks(otherNetwork).isEmpty());
		assertTrue(decoded.installedDiskSlots(orphanHub).containsKey(2));
		assertEquals(orphanId, decoded.installedDiskAt(orphanHub, 2).get(ModComponents.DISK_ID));
		assertEquals(missingRecordId, decoded.installedDiskAt(orphanHub, 3).get(ModComponents.DISK_ID));
		assertFalse(decoded.installedDiskSlots(orphanHub).containsKey(5));
		assertEquals(3, decoded.installedDiskSlots(orphanHub).size());

		ItemStack assignedDisk = decoded.installedDiskAt(orphanHub, 4);
		assertNotNull(assignedDisk);
		UUID assignedId = assignedDisk.get(ModComponents.DISK_ID);
		assertNotNull(assignedId);
		assertEquals(orphanHub, decoded.getInstalledHub(assignedId));
		assertEquals(orphanNetwork, decoded.getInstalledNetwork(assignedId));
		assertNotNull(decoded.getRecord(assignedId));
		assertEquals(25_000, decoded.getRecord(assignedId).capacity());
		assertEquals(0, decoded.getRecord(assignedId).storedCount());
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
