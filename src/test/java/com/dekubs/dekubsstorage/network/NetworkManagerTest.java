package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.EndpointType;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NetworkManagerTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	@Test
	void paletteUsesStableDyeKeysAndSafeFallbacks() {
		assertEquals(16, NetworkColor.values().length);
		assertEquals(
			List.of(
				"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
				"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
			),
			List.of(NetworkColor.values()).stream().map(NetworkColor::key).toList()
		);
		assertEquals(NetworkColor.RED, NetworkColor.byKey("RED", NetworkColor.DEFAULT));
		assertEquals(NetworkColor.LIGHT_BLUE, NetworkColor.byKey(" light_blue ", NetworkColor.DEFAULT));
		assertEquals(NetworkColor.DEFAULT, NetworkColor.byKey("chartreuse", NetworkColor.DEFAULT));
		assertEquals(NetworkColor.DEFAULT, NetworkColor.byKey(null, NetworkColor.DEFAULT));
		assertEquals(NetworkColor.DEFAULT, NetworkColor.fromId(-1));
		assertEquals(NetworkColor.DEFAULT, NetworkColor.fromId(999));
		assertEquals(NetworkColor.RED, NetworkColor.fromId(NetworkColor.RED.id()));
		assertEquals(0xB02E26, NetworkColor.RED.rgb());
		assertEquals("gui.dekubs_storage.color.light_blue", NetworkColor.LIGHT_BLUE.translationKey());
	}

	@Test
	void networkColorCodecDefaultsMissingAndInvalidValuesToWhite() {
		UUID id = UUID.randomUUID();
		JsonObject absentColor = new JsonObject();
		absentColor.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, id).getOrThrow());
		NetworkRecord fromAbsent = NetworkRecord.CODEC.parse(JsonOps.INSTANCE, absentColor).getOrThrow();
		assertEquals(NetworkColor.WHITE, fromAbsent.color());

		JsonObject invalidColor = absentColor.deepCopy();
		invalidColor.addProperty("color", "chartreuse");
		NetworkRecord fromInvalid = NetworkRecord.CODEC.parse(JsonOps.INSTANCE, invalidColor).getOrThrow();
		assertEquals(NetworkColor.DEFAULT, fromInvalid.color());

		DiskStore store = new DiskStore();
		UUID networkId = store.createNetwork(UUID.randomUUID()).id();
		assertTrue(store.setNetworkColor(networkId, NetworkColor.CYAN));
		assertTrue(store.setNetworkColor(networkId, NetworkColor.CYAN));
		assertEquals(NetworkColor.CYAN, store.getNetwork(networkId).color());
		DiskStore decoded = DiskStore.CODEC.parse(
			JsonOps.INSTANCE,
			DiskStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()
		).getOrThrow();
		assertNotNull(decoded.getNetwork(networkId));
		assertEquals(NetworkColor.CYAN, decoded.getNetwork(networkId).color());
	}

	@Test
	void managerPageSortsClampsAndReportsMetrics() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID friend = UUID.randomUUID();
		UUID otherOwner = UUID.randomUUID();
		List<UUID> networks = new java.util.ArrayList<>();
		for (int index = 0; index < 10; index++) {
			UUID id = store.createNetwork(owner).id();
			store.renameNetwork(id, "Net " + String.format("%02d", 9 - index));
			networks.add(id);
		}
		UUID inaccessible = store.createNetwork(otherOwner).id();
		store.renameNetwork(inaccessible, "Hidden");
		UUID shared = networks.get(4);
		assertTrue(store.grantNetworkAccess(shared, friend, NetworkRole.FULL));

		UUID first = networks.get(0);
		store.renameNetwork(first, "alpha");
		UUID hub = UUID.randomUUID();
		store.ensureHub(hub);
		store.bindHub(hub, first);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hub, 0, new ItemStack(DiskTiers.byId("disk_tier_1").item())));
		assertEquals(12, store.deposit(first, new ItemStack(Items.STONE), 12));

		ManagerListPayload pageZero = NetworkManagerService.buildPage(store, owner, 0);
		assertEquals(0, pageZero.page());
		assertEquals(2, pageZero.totalPages());
		assertEquals(10, pageZero.totalEntries());
		assertEquals(8, pageZero.entries().size());
		assertEquals("alpha", pageZero.entries().get(0).name());
		ManagerListPayload.ManagerEntry firstEntry = pageZero.entries().get(0);
		assertEquals(first, firstEntry.networkId());
		assertEquals("owner", firstEntry.role());
		assertEquals(1, firstEntry.hubCount());
		assertEquals(1, firstEntry.diskCount());
		assertEquals(12L, firstEntry.stored());
		assertEquals(1_000L, firstEntry.capacity());

		ManagerListPayload clamped = NetworkManagerService.buildPage(store, owner, 99);
		assertEquals(1, clamped.page());
		assertEquals(2, clamped.entries().size());
		assertTrue(clamped.entries().stream().noneMatch(entry -> entry.networkId().equals(inaccessible)));

		ManagerListPayload friendList = NetworkManagerService.buildPage(store, friend, 0);
		assertEquals(1, friendList.totalEntries());
		assertEquals(1, friendList.entries().size());
		assertEquals(shared, friendList.entries().get(0).networkId());
		assertEquals("full", friendList.entries().get(0).role());

		assertEquals(1, store.installedDiskCount(first));
		assertEquals(List.of(hub), store.removeNetwork(first));
		assertEquals(0, store.installedDiskCount(first));
		assertEquals(null, store.getNetwork(first));
	}

	@Test
	void managerEndpointsPageSortsClampsAndClearsWithNetwork() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID network = store.createNetwork(owner).id();
		Identifier overworld = Identifier.fromNamespaceAndPath("minecraft", "overworld");
		Identifier nether = Identifier.fromNamespaceAndPath("minecraft", "the_nether");

		UUID hubA = UUID.randomUUID();
		store.ensureHub(hubA);
		store.bindHub(hubA, network);
		store.updateHubLocation(hubA, new EndpointLocation(overworld, new BlockPos(10, 64, 5)));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubA, 0, new ItemStack(DiskTiers.byId("disk_tier_1").item())));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubA, 1, new ItemStack(DiskTiers.byId("disk_tier_2").item())));
		UUID hubB = UUID.randomUUID();
		store.ensureHub(hubB);
		store.bindHub(hubB, network);
		store.updateHubLocation(hubB, new EndpointLocation(overworld, new BlockPos(-3, 70, 2)));
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubB, 0, new ItemStack(DiskTiers.byId("disk_tier_1").item())));
		UUID hubWithoutLocation = UUID.randomUUID();
		store.ensureHub(hubWithoutLocation);
		store.bindHub(hubWithoutLocation, network);

		EndpointLocation apNether = new EndpointLocation(nether, new BlockPos(1, 2, 3));
		EndpointLocation apOverworldA = new EndpointLocation(overworld, new BlockPos(10, 64, 4));
		EndpointLocation apOverworldB = new EndpointLocation(overworld, new BlockPos(4, 64, 4));
		assertTrue(store.setAccessPointBinding(apNether, network));
		assertTrue(store.setAccessPointBinding(apOverworldA, network));
		assertTrue(store.setAccessPointBinding(apOverworldB, network));

		ManagerEndpointsPayload pageZero = NetworkManagerService.buildEndpointsPage(store, network, 0);
		assertEquals(network, pageZero.networkId());
		assertEquals(StorageError.NONE, pageZero.error());
		assertEquals(0, pageZero.page());
		assertEquals(1, pageZero.totalPages());
		assertEquals(5, pageZero.totalEntries());
		assertEquals(5, pageZero.entries().size());
		assertEquals(
			List.of(
				new ManagerEndpointsPayload.ManagerEndpointEntry(
					EndpointType.STORAGE_HUB,
					new EndpointLocation(overworld, new BlockPos(-3, 70, 2)),
					1
				),
				new ManagerEndpointsPayload.ManagerEndpointEntry(
					EndpointType.WIRELESS_ACCESS_POINT,
					apOverworldB,
					0
				),
				new ManagerEndpointsPayload.ManagerEndpointEntry(
					EndpointType.WIRELESS_ACCESS_POINT,
					apOverworldA,
					0
				),
				new ManagerEndpointsPayload.ManagerEndpointEntry(
					EndpointType.STORAGE_HUB,
					new EndpointLocation(overworld, new BlockPos(10, 64, 5)),
					2
				),
				new ManagerEndpointsPayload.ManagerEndpointEntry(
					EndpointType.WIRELESS_ACCESS_POINT,
					apNether,
					0
				)
			),
			pageZero.entries()
		);

		UUID extraHub = UUID.randomUUID();
		store.ensureHub(extraHub);
		store.bindHub(extraHub, network);
		store.updateHubLocation(extraHub, new EndpointLocation(nether, new BlockPos(5, 80, 0)));
		ManagerEndpointsPayload secondPage = NetworkManagerService.buildEndpointsPage(store, network, 99);
		assertEquals(1, secondPage.page());
		assertEquals(2, secondPage.totalPages());
		assertEquals(6, secondPage.totalEntries());
		assertEquals(1, secondPage.entries().size());
		assertEquals(EndpointType.STORAGE_HUB, secondPage.entries().get(0).type());
		assertEquals(new EndpointLocation(nether, new BlockPos(5, 80, 0)), secondPage.entries().get(0).location());
		assertEquals(0, secondPage.entries().get(0).diskCount());

		assertTrue(store.removeAccessPoint(apOverworldB));
		assertFalse(store.removeAccessPoint(apOverworldB));
		assertTrue(store.setAccessPointBinding(apOverworldB, network));

		store.removeNetwork(network);
		assertFalse(store.setAccessPointBinding(apOverworldB, network));
		store.getOrCreateNetwork(network, owner);
		assertTrue(store.accessPointsForNetwork(network).isEmpty());
		assertEquals(StorageError.DISCONNECTED, NetworkManagerService.buildEndpointsPage(store, UUID.randomUUID(), 0).error());
	}
}
