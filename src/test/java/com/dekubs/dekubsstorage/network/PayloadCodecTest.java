package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.menu.WirelessTerminalOpenData;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.sound.SoundCue;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.EndpointType;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PayloadCodecTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack namedStone() {
		ItemStack stack = new ItemStack(Items.STONE, 5);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("Special Stone"));
		return stack;
	}

	private static ItemStack diskStack() {
		ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_2").item());
		disk.set(ModComponents.DISK_ID, UUID.fromString("12345678-1234-5678-9abc-123456789abc"));
		disk.set(ModComponents.DISK_SUMMARY, new DiskSummary(5_000, 321));
		return disk;
	}

	@Test
	void openDataRoundTrip() {
		UUID hubId = UUID.randomUUID();
		UUID networkId = UUID.randomUUID();
		StorageHubStatePayload.DiskBayEntry diskEntry = new StorageHubStatePayload.DiskBayEntry(
			3,
			diskStack().get(ModComponents.DISK_ID),
			diskStack(),
			321,
			5_000
		);
		StorageHubOpenData bound = new StorageHubOpenData(
			new BlockPos(12, 64, -30),
			hubId,
			networkId,
			"Base Ops",
			false,
			List.of(diskEntry)
		);
		StorageHubOpenData decodedBound = TestBuffers.roundTrip(StorageHubOpenData.STREAM_CODEC, bound);
		assertEquals(bound.pos(), decodedBound.pos());
		assertEquals(bound.hubId(), decodedBound.hubId());
		assertEquals(bound.networkId(), decodedBound.networkId());
		assertEquals(bound.networkName(), decodedBound.networkName());
		assertEquals(bound.unbound(), decodedBound.unbound());
		assertEquals(1, decodedBound.diskEntries().size());
		assertEquals(diskEntry.slot(), decodedBound.diskEntries().get(0).slot());
		assertEquals(diskEntry.diskId(), decodedBound.diskEntries().get(0).diskId());
		assertEquals(diskEntry.stored(), decodedBound.diskEntries().get(0).stored());
		assertEquals(diskEntry.capacity(), decodedBound.diskEntries().get(0).capacity());
		assertTrue(ItemStack.isSameItemSameComponents(diskEntry.stack(), decodedBound.diskEntries().get(0).stack()));
		StorageHubOpenData unbound = new StorageHubOpenData(
			new BlockPos(12, 64, -30),
			hubId,
			null,
			null,
			true,
			List.of(diskEntry)
		);
		StorageHubOpenData decodedUnbound = TestBuffers.roundTrip(StorageHubOpenData.STREAM_CODEC, unbound);
		assertEquals(unbound.pos(), decodedUnbound.pos());
		assertEquals(unbound.hubId(), decodedUnbound.hubId());
		assertNull(decodedUnbound.networkId());
		assertNull(decodedUnbound.networkName());
		assertTrue(decodedUnbound.unbound());
		assertEquals(1, decodedUnbound.diskEntries().size());

		WirelessTerminalOpenData terminal = new WirelessTerminalOpenData(UUID.randomUUID(), 40);
		assertEquals(terminal, TestBuffers.roundTrip(WirelessTerminalOpenData.STREAM_CODEC, terminal));

		WirelessAccessPointOpenData accessPoint = new WirelessAccessPointOpenData(
			new BlockPos(1, 2, 3),
			UUID.randomUUID(),
			"Base Ops",
			true,
			namedStone()
		);
		WirelessAccessPointOpenData decodedAccessPoint = TestBuffers.roundTrip(
			WirelessAccessPointOpenData.STREAM_CODEC,
			accessPoint
		);
		assertEquals(accessPoint.pos(), decodedAccessPoint.pos());
		assertEquals(accessPoint.boundNetwork(), decodedAccessPoint.boundNetwork());
		assertEquals(accessPoint.cachedNetworkName(), decodedAccessPoint.cachedNetworkName());
		assertEquals(accessPoint.canManageBinding(), decodedAccessPoint.canManageBinding());
		assertTrue(ItemStack.isSameItemSameComponents(accessPoint.filter(), decodedAccessPoint.filter()));
		WirelessAccessPointOpenData unboundAccessPoint = new WirelessAccessPointOpenData(
			BlockPos.ZERO,
			null,
			null,
			true,
			ItemStack.EMPTY
		);
		assertEquals(unboundAccessPoint, TestBuffers.roundTrip(WirelessAccessPointOpenData.STREAM_CODEC, unboundAccessPoint));
	}

	@Test
	void accessPointFilterPayloadsRoundTrip() {
		BlockPos pos = new BlockPos(-4, 70, 12);
		ItemStack filter = namedStone().copyWithCount(1);
		SetAccessPointFilterPayload set = new SetAccessPointFilterPayload(pos, filter);
		SetAccessPointFilterPayload decodedSet = TestBuffers.roundTrip(SetAccessPointFilterPayload.STREAM_CODEC, set);
		assertEquals(pos, decodedSet.pos());
		assertEquals(1, decodedSet.filter().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(filter, decodedSet.filter()));
		SetAccessPointFilterPayload clear = new SetAccessPointFilterPayload(pos, ItemStack.EMPTY);
		SetAccessPointFilterPayload decodedClear = TestBuffers.roundTrip(SetAccessPointFilterPayload.STREAM_CODEC, clear);
		assertEquals(pos, decodedClear.pos());
		assertTrue(decodedClear.filter().isEmpty());

		AccessPointFilterPayload sync = new AccessPointFilterPayload(pos, filter);
		AccessPointFilterPayload decodedSync = TestBuffers.roundTrip(AccessPointFilterPayload.STREAM_CODEC, sync);
		assertEquals(pos, decodedSync.pos());
		assertEquals(1, decodedSync.filter().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(filter, decodedSync.filter()));
		AccessPointFilterPayload syncClear = new AccessPointFilterPayload(pos, ItemStack.EMPTY);
		AccessPointFilterPayload decodedSyncClear = TestBuffers.roundTrip(AccessPointFilterPayload.STREAM_CODEC, syncClear);
		assertTrue(decodedSyncClear.filter().isEmpty());
	}

	@Test
	void clientRequestPayloadsRoundTrip() {
		UUID network = UUID.randomUUID();
		UUID hub = UUID.randomUUID();
		StorageStateRequestPayload terminalRequest = new StorageStateRequestPayload(
			network, null, 7, "stone", 1, StorageSort.COUNT_DESC
		);
		assertEquals(terminalRequest, TestBuffers.roundTrip(StorageStateRequestPayload.STREAM_CODEC, terminalRequest));
		StorageStateRequestPayload hubRequest = new StorageStateRequestPayload(null, hub, 8, "", 0, StorageSort.NAME_ASC);
		assertEquals(hubRequest, TestBuffers.roundTrip(StorageStateRequestPayload.STREAM_CODEC, hubRequest));
		StorageGridChunkRequestPayload chunkRequest = new StorageGridChunkRequestPayload(
			network, 11, "stone", StorageSort.COUNT_DESC, StorageHubLimits.GRID_CHUNK_SIZE * 2
		);
		assertEquals(chunkRequest, TestBuffers.roundTrip(StorageGridChunkRequestPayload.STREAM_CODEC, chunkRequest));

		TakeItemPayload take = new TakeItemPayload(network, namedStone(), 64, TakeMode.CURSOR);
		TakeItemPayload decodedTake = TestBuffers.roundTrip(TakeItemPayload.STREAM_CODEC, take);
		assertEquals(network, decodedTake.networkId());
		assertEquals(64, decodedTake.amount());
		assertEquals(TakeMode.CURSOR, decodedTake.mode());
		assertEquals(5, decodedTake.key().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(take.key(), decodedTake.key()));

		TakeItemPayload quickMove = new TakeItemPayload(network, namedStone(), 32, TakeMode.QUICK_MOVE);
		TakeItemPayload decodedQuickMove = TestBuffers.roundTrip(TakeItemPayload.STREAM_CODEC, quickMove);
		assertEquals(network, decodedQuickMove.networkId());
		assertEquals(32, decodedQuickMove.amount());
		assertEquals(TakeMode.QUICK_MOVE, decodedQuickMove.mode());
		assertTrue(ItemStack.isSameItemSameComponents(quickMove.key(), decodedQuickMove.key()));

		DepositCarriedPayload deposit = new DepositCarriedPayload(network, 37);
		assertEquals(deposit, TestBuffers.roundTrip(DepositCarriedPayload.STREAM_CODEC, deposit));

		DepositInventoryPayload depositInventory = new DepositInventoryPayload(network, 0x2A);
		assertEquals(depositInventory, TestBuffers.roundTrip(DepositInventoryPayload.STREAM_CODEC, depositInventory));

		assertEquals(StorageError.NOT_BOUND, StorageError.fromId(StorageError.NOT_BOUND.ordinal()));

		InstallDiskPayload install = new InstallDiskPayload(hub, 19);
		assertEquals(install, TestBuffers.roundTrip(InstallDiskPayload.STREAM_CODEC, install));

		UUID removeDiskId = UUID.randomUUID();
		RemoveDiskPayload remove = new RemoveDiskPayload(hub, removeDiskId, TakeMode.CURSOR);
		assertEquals(remove, TestBuffers.roundTrip(RemoveDiskPayload.STREAM_CODEC, remove));
		RemoveDiskPayload quickRemove = new RemoveDiskPayload(hub, removeDiskId, TakeMode.QUICK_MOVE);
		assertEquals(quickRemove, TestBuffers.roundTrip(RemoveDiskPayload.STREAM_CODEC, quickRemove));

		FillRecipePayload fill = new FillRecipePayload(network, Identifier.fromNamespaceAndPath("minecraft", "stick"), false);
		assertEquals(fill, TestBuffers.roundTrip(FillRecipePayload.STREAM_CODEC, fill));
		FillRecipePayload fillMax = new FillRecipePayload(network, Identifier.fromNamespaceAndPath("minecraft", "gold_block"), true);
		assertEquals(fillMax, TestBuffers.roundTrip(FillRecipePayload.STREAM_CODEC, fillMax));
		FillRecipePayload unboundFill = new FillRecipePayload(null, Identifier.fromNamespaceAndPath("minecraft", "stick"), false);
		assertEquals(unboundFill, TestBuffers.roundTrip(FillRecipePayload.STREAM_CODEC, unboundFill));

		StorageViewerRequestPayload viewerRequest = new StorageViewerRequestPayload(network, 9, 3);
		assertEquals(viewerRequest, TestBuffers.roundTrip(StorageViewerRequestPayload.STREAM_CODEC, viewerRequest));

		ShareListRequestPayload shareListRequest = new ShareListRequestPayload(network);
		assertEquals(shareListRequest, TestBuffers.roundTrip(ShareListRequestPayload.STREAM_CODEC, shareListRequest));
		assertEquals(
			OpenTerminalPayload.INSTANCE,
			TestBuffers.roundTrip(OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload.INSTANCE)
		);
		ShareAddPayload shareAdd = new ShareAddPayload(network, "FriendOne");
		assertEquals(shareAdd, TestBuffers.roundTrip(ShareAddPayload.STREAM_CODEC, shareAdd));
		UUID sharedPlayer = UUID.randomUUID();
		ShareRemovePayload shareRemove = new ShareRemovePayload(network, sharedPlayer);
		assertEquals(shareRemove, TestBuffers.roundTrip(ShareRemovePayload.STREAM_CODEC, shareRemove));
		ShareListPayload shareList = new ShareListPayload(
			network,
			"Base Ops",
			List.of(new ShareListPayload.ShareEntry(sharedPlayer, "FriendOne")),
			StorageError.NONE
		);
		assertEquals(shareList, TestBuffers.roundTrip(ShareListPayload.STREAM_CODEC, shareList));

		RenameNetworkPayload rename = new RenameNetworkPayload(network, "Field Team");
		assertEquals(rename, TestBuffers.roundTrip(RenameNetworkPayload.STREAM_CODEC, rename));

		NetworkPickerListRequestPayload pickerRequest = new NetworkPickerListRequestPayload(3);
		assertEquals(pickerRequest, TestBuffers.roundTrip(NetworkPickerListRequestPayload.STREAM_CODEC, pickerRequest));
		PickerSelectPayload select = new PickerSelectPayload(PickerTarget.TERMINAL, new BlockPos(1, 2, 3), 40, network);
		assertEquals(select, TestBuffers.roundTrip(PickerSelectPayload.STREAM_CODEC, select));
		PickerCreatePayload create = new PickerCreatePayload(PickerTarget.WAP, new BlockPos(4, 5, 6), -1);
		assertEquals(create, TestBuffers.roundTrip(PickerCreatePayload.STREAM_CODEC, create));
		PickerDisconnectPayload disconnect = new PickerDisconnectPayload(PickerTarget.HUB, new BlockPos(7, 8, 9), -1);
		assertEquals(disconnect, TestBuffers.roundTrip(PickerDisconnectPayload.STREAM_CODEC, disconnect));
		OpenNetworkPickerPayload openBound = new OpenNetworkPickerPayload(
			PickerTarget.TERMINAL, BlockPos.ZERO, 3, network, "Base Ops"
		);
		assertEquals(openBound, TestBuffers.roundTrip(OpenNetworkPickerPayload.STREAM_CODEC, openBound));
		OpenNetworkPickerPayload openUnbound = new OpenNetworkPickerPayload(
			PickerTarget.TERMINAL, BlockPos.ZERO, 3, null, null
		);
		assertEquals(openUnbound, TestBuffers.roundTrip(OpenNetworkPickerPayload.STREAM_CODEC, openUnbound));
		PickerResultPayload pickerResult = new PickerResultPayload(StorageError.NOT_OWNER);
		assertEquals(pickerResult, TestBuffers.roundTrip(PickerResultPayload.STREAM_CODEC, pickerResult));
	}

	@Test
	void serverPayloadsRoundTripWithNestedEntries() {
		UUID network = UUID.randomUUID();
		UUID hub = UUID.randomUUID();
		UUID diskId = UUID.randomUUID();
		StorageHubStatePayload state = new StorageHubStatePayload(
			hub,
			network,
			"Base Ops",
			false,
			4,
			"special",
			StorageSort.COUNT_DESC,
			2,
			3,
			46,
			1_234L,
			25_000L,
			true,
			true,
			true,
			List.of(new StorageHubStatePayload.DiskBayEntry(19, diskId, diskStack(), 321, 5_000))
		);
		StorageHubStatePayload decoded = TestBuffers.roundTrip(StorageHubStatePayload.STREAM_CODEC, state);
		assertEquals(hub, decoded.hubId());
		assertEquals(network, decoded.networkId());
		assertEquals("Base Ops", decoded.networkName());
		assertFalse(decoded.unbound());
		assertEquals(4, decoded.requestId());
		assertEquals("special", decoded.query());
		assertEquals(StorageSort.COUNT_DESC, decoded.sort());
		assertEquals(2, decoded.diskPage());
		assertEquals(3, decoded.diskPages());
		assertEquals(46, decoded.totalEntries());
		assertEquals(1_234L, decoded.usedCapacity());
		assertEquals(25_000L, decoded.totalCapacity());
		assertTrue(decoded.canManageShares());
		assertTrue(decoded.canManageDiskBay());
		assertTrue(decoded.canChangeNetwork());
		assertEquals(1, decoded.diskEntries().size());
		StorageHubStatePayload.DiskBayEntry decodedDisk = decoded.diskEntries().get(0);
		assertEquals(19, decodedDisk.slot());
		assertEquals(diskId, decodedDisk.diskId());
		assertEquals(321, decodedDisk.stored());
		assertEquals(5_000, decodedDisk.capacity());
		assertTrue(ItemStack.isSameItemSameComponents(diskStack(), decodedDisk.stack()));

		StorageHubStatePayload unboundState = new StorageHubStatePayload(
			hub,
			null,
			null,
			true,
			5,
			"",
			StorageSort.NAME_ASC,
			0,
			1,
			0,
			0L,
			0L,
			false,
			true,
			true,
			List.of()
		);
		StorageHubStatePayload decodedUnbound = TestBuffers.roundTrip(StorageHubStatePayload.STREAM_CODEC, unboundState);
		assertNull(decodedUnbound.networkId());
		assertNull(decodedUnbound.networkName());
		assertTrue(decodedUnbound.unbound());
		assertEquals(hub, decodedUnbound.hubId());

		StorageGridChunkPayload chunk = new StorageGridChunkPayload(
			network,
			12,
			"special",
			StorageSort.COUNT_DESC,
			StorageHubLimits.GRID_CHUNK_SIZE,
			300,
			List.of(new StorageHubStatePayload.GridEntry(namedStone(), 1_234L))
		);
		StorageGridChunkPayload decodedChunk = TestBuffers.roundTrip(StorageGridChunkPayload.STREAM_CODEC, chunk);
		assertEquals(network, decodedChunk.networkId());
		assertEquals(12, decodedChunk.requestId());
		assertEquals("special", decodedChunk.query());
		assertEquals(StorageSort.COUNT_DESC, decodedChunk.sort());
		assertEquals(StorageHubLimits.GRID_CHUNK_SIZE, decodedChunk.startIndex());
		assertEquals(300, decodedChunk.totalEntries());
		assertEquals(1, decodedChunk.entries().size());
		assertEquals(1_234L, decodedChunk.entries().get(0).count());
		assertTrue(ItemStack.isSameItemSameComponents(namedStone(), decodedChunk.entries().get(0).key()));

		List<NetworkPickerEntry> pickerEntries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.PICKER_PAGE_SIZE; i++) {
			pickerEntries.add(new NetworkPickerEntry(
				UUID.randomUUID(),
				"Network " + i,
				i == 0 ? "owner" : "full",
				NetworkColor.values()[i % NetworkColor.values().length]
			));
		}
		NetworkPickerListPayload pickerList = new NetworkPickerListPayload(1, 3, 22, pickerEntries);
		assertEquals(pickerList, TestBuffers.roundTrip(NetworkPickerListPayload.STREAM_CODEC, pickerList));
		NetworkNamesPayload names = new NetworkNamesPayload(List.of(
			new NetworkNamesPayload.NetworkNameEntry(network, "Field Team", NetworkColor.CYAN),
			new NetworkNamesPayload.NetworkNameEntry(UUID.randomUUID(), "", NetworkColor.DEFAULT)
		));
		assertEquals(names, TestBuffers.roundTrip(NetworkNamesPayload.STREAM_CODEC, names));

		List<ManagerListPayload.ManagerEntry> managerEntries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.MANAGER_PAGE_SIZE; i++) {
			managerEntries.add(new ManagerListPayload.ManagerEntry(
				UUID.randomUUID(),
				"Managed " + i,
				NetworkColor.values()[i % NetworkColor.values().length],
				i == 0 ? "owner" : "full",
				i,
				i * 2,
				1_000L + i,
				25_000L + i
			));
		}
		ManagerListPayload managerList = new ManagerListPayload(1, 3, 22, managerEntries);
		assertEquals(managerList, TestBuffers.roundTrip(ManagerListPayload.STREAM_CODEC, managerList));
		assertEquals(new ManagerListRequestPayload(2), TestBuffers.roundTrip(ManagerListRequestPayload.STREAM_CODEC, new ManagerListRequestPayload(2)));
		List<ManagerEndpointsPayload.ManagerEndpointEntry> endpointEntries = List.of(
			new ManagerEndpointsPayload.ManagerEndpointEntry(
				EndpointType.STORAGE_HUB,
				new EndpointLocation(Identifier.fromNamespaceAndPath("minecraft", "overworld"), new BlockPos(12, 64, -30)),
				3
			),
			new ManagerEndpointsPayload.ManagerEndpointEntry(
				EndpointType.WIRELESS_ACCESS_POINT,
				new EndpointLocation(Identifier.fromNamespaceAndPath("example", "sky"), new BlockPos(-4, 100, 7)),
				0
			)
		);
		ManagerEndpointsPayload endpoints = new ManagerEndpointsPayload(
			network, 1, 2, 7, endpointEntries, StorageError.NONE
		);
		assertEquals(endpoints, TestBuffers.roundTrip(ManagerEndpointsPayload.STREAM_CODEC, endpoints));
		assertEquals(
			new ManagerEndpointsRequestPayload(network, 1),
			TestBuffers.roundTrip(ManagerEndpointsRequestPayload.STREAM_CODEC, new ManagerEndpointsRequestPayload(network, 1))
		);
		assertEquals(EndpointType.STORAGE_HUB, EndpointType.fromId(-1));
		assertEquals(EndpointType.WIRELESS_ACCESS_POINT, EndpointType.fromId(EndpointType.WIRELESS_ACCESS_POINT.id()));
		assertEquals(new ManagerColorPayload(network, NetworkColor.RED), TestBuffers.roundTrip(ManagerColorPayload.STREAM_CODEC, new ManagerColorPayload(network, NetworkColor.RED)));
		assertEquals(new ManagerDeletePayload(network), TestBuffers.roundTrip(ManagerDeletePayload.STREAM_CODEC, new ManagerDeletePayload(network)));
		assertEquals(new ManagerResultPayload(StorageError.NETWORK_HAS_DISKS), TestBuffers.roundTrip(ManagerResultPayload.STREAM_CODEC, new ManagerResultPayload(StorageError.NETWORK_HAS_DISKS)));
		assertEquals(ManagerCreatePayload.INSTANCE, TestBuffers.roundTrip(ManagerCreatePayload.STREAM_CODEC, ManagerCreatePayload.INSTANCE));

		StorageViewerPagePayload viewerPage = new StorageViewerPagePayload(
			network,
			9,
			3,
			5,
			300,
			1_234L,
			25_000L,
			List.of(new StorageHubStatePayload.GridEntry(namedStone(), 1_234L))
		);
		StorageViewerPagePayload decodedViewerPage = TestBuffers.roundTrip(
			StorageViewerPagePayload.STREAM_CODEC,
			viewerPage
		);
		assertEquals(network, decodedViewerPage.networkId());
		assertEquals(9, decodedViewerPage.requestId());
		assertEquals(3, decodedViewerPage.page());
		assertEquals(5, decodedViewerPage.totalPages());
		assertEquals(300, decodedViewerPage.totalEntries());
		assertEquals(1_234L, decodedViewerPage.usedCapacity());
		assertEquals(25_000L, decodedViewerPage.totalCapacity());
		assertEquals(1, decodedViewerPage.entries().size());
		assertEquals(1_234L, decodedViewerPage.entries().get(0).count());
		assertTrue(ItemStack.isSameItemSameComponents(namedStone(), decodedViewerPage.entries().get(0).key()));

		for (StorageError error : StorageError.values()) {
			ActionResultPayload result = new ActionResultPayload(network, hub, error == StorageError.NONE, error);
			assertEquals(result, TestBuffers.roundTrip(ActionResultPayload.STREAM_CODEC, result));
		}
		ActionResultPayload hubOnly = new ActionResultPayload(null, hub, false, StorageError.NOT_OWNER);
		assertEquals(hubOnly, TestBuffers.roundTrip(ActionResultPayload.STREAM_CODEC, hubOnly));
	}

	@Test
	void oversizedQueryFailsDecode() {
		UUID network = UUID.randomUUID();
		ByteBuf raw = Unpooled.buffer();
		try {
			RegistryFriendlyByteBuf buffer = TestBuffers.wrap(raw);
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.of(network));
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.empty());
			ByteBufCodecs.VAR_INT.encode(buffer, 1);
			buffer.writeUtf("a".repeat(StorageHubLimits.MAX_QUERY_LENGTH + 1), 32_767);
			ByteBufCodecs.VAR_INT.encode(buffer, 0);
			StorageSort.STREAM_CODEC.encode(buffer, StorageSort.NAME_ASC);
			byte[] bytes = new byte[raw.readableBytes()];
			raw.getBytes(raw.readerIndex(), bytes);
			assertThrows(DecoderException.class, () -> TestBuffers.decode(StorageStateRequestPayload.STREAM_CODEC, bytes));
		} finally {
			raw.release();
		}
		StorageStateRequestPayload tooLong = new StorageStateRequestPayload(
			network,
			null,
			1,
			"a".repeat(StorageHubLimits.MAX_QUERY_LENGTH + 1),
			0,
			StorageSort.NAME_ASC
		);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(StorageStateRequestPayload.STREAM_CODEC, tooLong));
	}

	@Test
	void oversizedGridAndDiskListsFailDecode() {
		UUID network = UUID.randomUUID();
		UUID hub = UUID.randomUUID();
		byte[] diskTooLarge = statePrefix(hub, network, 19);
		assertThrows(DecoderException.class, () -> TestBuffers.decode(StorageHubStatePayload.STREAM_CODEC, diskTooLarge));

		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.GRID_CHUNK_SIZE + 1; i++) {
			entries.add(new StorageHubStatePayload.GridEntry(new ItemStack(Items.STONE), 1L));
		}
		StorageGridChunkPayload tooManyChunkEntries = new StorageGridChunkPayload(
			network, 1, "", StorageSort.NAME_ASC, 0, 100, entries
		);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(StorageGridChunkPayload.STREAM_CODEC, tooManyChunkEntries));

		List<NetworkPickerEntry> tooManyPicker = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.PICKER_PAGE_SIZE + 1; i++) {
			tooManyPicker.add(new NetworkPickerEntry(UUID.randomUUID(), "N" + i, "owner", NetworkColor.DEFAULT));
		}
		NetworkPickerListPayload tooManyRows = new NetworkPickerListPayload(0, 2, 9, tooManyPicker);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(NetworkPickerListPayload.STREAM_CODEC, tooManyRows));

		List<ManagerListPayload.ManagerEntry> tooManyManager = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.MANAGER_PAGE_SIZE + 1; i++) {
			tooManyManager.add(new ManagerListPayload.ManagerEntry(
				UUID.randomUUID(), "M" + i, NetworkColor.DEFAULT, "owner", 0, 0, 0L, 0L
			));
		}
		ManagerListPayload tooManyManagerRows = new ManagerListPayload(0, 2, 9, tooManyManager);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(ManagerListPayload.STREAM_CODEC, tooManyManagerRows));

		List<ManagerEndpointsPayload.ManagerEndpointEntry> tooManyEndpoints = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.MANAGER_ENDPOINT_PAGE_SIZE + 1; i++) {
			tooManyEndpoints.add(new ManagerEndpointsPayload.ManagerEndpointEntry(
				EndpointType.STORAGE_HUB,
				new EndpointLocation(Identifier.fromNamespaceAndPath("minecraft", "overworld"), new BlockPos(i, 64, 0)),
				0
			));
		}
		ManagerEndpointsPayload tooManyEndpointRows = new ManagerEndpointsPayload(
			network, 0, 2, 9, tooManyEndpoints, StorageError.NONE
		);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(ManagerEndpointsPayload.STREAM_CODEC, tooManyEndpointRows));
	}

	private static byte[] statePrefix(UUID hub, UUID network, int diskCount) {
		ByteBuf raw = Unpooled.buffer();
		try {
			RegistryFriendlyByteBuf buffer = TestBuffers.wrap(raw);
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.of(hub));
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.of(network));
			PayloadCodecs.OPTIONAL_NETWORK_NAME.encode(buffer, Optional.empty());
			ByteBufCodecs.BOOL.encode(buffer, false);
			ByteBufCodecs.VAR_INT.encode(buffer, 1);
			ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_QUERY_LENGTH).encode(buffer, "");
			StorageSort.STREAM_CODEC.encode(buffer, StorageSort.NAME_ASC);
			ByteBufCodecs.VAR_INT.encode(buffer, 0);
			ByteBufCodecs.VAR_INT.encode(buffer, 0);
			ByteBufCodecs.VAR_INT.encode(buffer, 0);
			ByteBufCodecs.VAR_LONG.encode(buffer, 0L);
			ByteBufCodecs.VAR_LONG.encode(buffer, 0L);
			ByteBufCodecs.BOOL.encode(buffer, false);
			ByteBufCodecs.BOOL.encode(buffer, false);
			ByteBufCodecs.BOOL.encode(buffer, false);
			buffer.writeVarInt(diskCount);
			byte[] bytes = new byte[raw.readableBytes()];
			raw.getBytes(raw.readerIndex(), bytes);
			return bytes;
		} finally {
			raw.release();
		}
	}

	@Test
	void invalidSortAndErrorIdsFallBackSafely() {
		for (int id : new int[] {-1, 4, 999}) {
			ByteBuf raw = Unpooled.buffer();
			try {
				RegistryFriendlyByteBuf buffer = TestBuffers.wrap(raw);
				buffer.writeVarInt(id);
				assertSame(StorageSort.NAME_ASC, StorageSort.STREAM_CODEC.decode(buffer));
			} finally {
				raw.release();
			}
			ByteBuf errorRaw = Unpooled.buffer();
			try {
				RegistryFriendlyByteBuf buffer = TestBuffers.wrap(errorRaw);
				buffer.writeVarInt(id < 0 ? -1 : 999);
				assertSame(StorageError.INVALID_REQUEST, StorageError.STREAM_CODEC.decode(buffer));
			} finally {
				errorRaw.release();
			}
			ByteBuf modeRaw = Unpooled.buffer();
			try {
				RegistryFriendlyByteBuf buffer = TestBuffers.wrap(modeRaw);
				buffer.writeVarInt(id < 0 ? -1 : 999);
				assertSame(TakeMode.CURSOR, TakeMode.STREAM_CODEC.decode(buffer));
				buffer.writeVarInt(id);
				assertSame(PickerTarget.HUB, PickerTarget.STREAM_CODEC.decode(buffer));
			} finally {
				modeRaw.release();
			}
		}
	}

	@Test
	void depositInventoryMaskHandlesBoundsAndHotbar() {
		assertEquals(0, DepositInventoryPayload.normalizeSkippedMask(0));
		assertEquals((1 << StorageHubLimits.MAIN_INVENTORY_SIZE) - 1, DepositInventoryPayload.normalizeSkippedMask(-1));
		assertTrue(DepositInventoryPayload.isSkipped(1, 0));
		assertFalse(DepositInventoryPayload.isSkipped(1, 1));
		assertTrue(DepositInventoryPayload.isSkipped(0, -1));
		assertTrue(DepositInventoryPayload.isSkipped(0, StorageHubLimits.MAIN_INVENTORY_SIZE));
		int mask = DepositInventoryPayload.maskForInventorySlots(List.of(8, 9, 10, 35, 36, 40));
		assertEquals(1 | (1 << 1) | (1 << 26), mask);
		assertEquals(0, DepositInventoryPayload.maskForInventorySlots(List.of(0, 8, 36, 40)));
	}

	@Test
	void allSortModesRoundTripAndFallBackSafely() {
		for (StorageSort sort : StorageSort.values()) {
			StorageStateRequestPayload request = new StorageStateRequestPayload(
				UUID.randomUUID(), null, 1, "", 0, sort
			);
			assertEquals(request, TestBuffers.roundTrip(StorageStateRequestPayload.STREAM_CODEC, request));
		}
		StorageSort current = StorageHubLimits.DEFAULT_SORT;
		for (StorageSort expected : new StorageSort[] {
			StorageSort.NAME_ASC,
			StorageSort.NAME_DESC,
			StorageSort.COUNT_DESC,
			StorageSort.COUNT_ASC
		}) {
			assertSame(expected, current);
			current = current.next();
		}
		assertSame(StorageSort.NAME_ASC, current);
		assertSame(StorageSort.NAME_DESC, StorageSort.fromId(StorageSort.NAME_DESC.id()));
		assertSame(StorageSort.COUNT_ASC, StorageSort.fromId(StorageSort.COUNT_ASC.id()));
	}

	@Test
	void itemKeyCodecsRoundTripWithComponents() {
		ItemStack disk = diskStack();
		ItemStack decodedDisk = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, disk);
		assertTrue(ItemStack.isSameItemSameComponents(disk, decodedDisk));
		assertEquals(disk.get(ModComponents.DISK_ID), decodedDisk.get(ModComponents.DISK_ID));
		assertEquals(disk.get(ModComponents.DISK_SUMMARY), decodedDisk.get(ModComponents.DISK_SUMMARY));

		ItemStack enchanted = TestBuffers.enchantedStack(Items.DIAMOND_SWORD);
		ItemStack decodedEnchanted = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, enchanted);
		assertTrue(ItemStack.isSameItemSameComponents(enchanted, decodedEnchanted));
		assertFalse(decodedEnchanted.get(DataComponents.ENCHANTMENTS).isEmpty());

		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special Rock"));
		ItemStack decodedNamed = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, named);
		assertTrue(ItemStack.isSameItemSameComponents(named, decodedNamed));
		assertEquals("Special Rock", decodedNamed.getHoverName().getString());
	}

	@Test
	void soundCuePayloadsRoundTrip() {
		for (SoundCue cue : SoundCue.values()) {
			PlaySoundCuePayload payload = new PlaySoundCuePayload(cue);
			assertEquals(cue, TestBuffers.roundTrip(PlaySoundCuePayload.STREAM_CODEC, payload).cue());
		}
	}

	@Test
	void serverConfigPayloadsRoundTrip() {
		ServerConfigPayload readOnly = new ServerConfigPayload(64, true, 5, false);
		assertEquals(readOnly, TestBuffers.roundTrip(ServerConfigPayload.STREAM_CODEC, readOnly));
		ServerConfigPayload editable = new ServerConfigPayload(1, false, 200, true);
		assertEquals(editable, TestBuffers.roundTrip(ServerConfigPayload.STREAM_CODEC, editable));

		ServerConfigUpdatePayload update = new ServerConfigUpdatePayload(32, false, 40);
		assertEquals(update, TestBuffers.roundTrip(ServerConfigUpdatePayload.STREAM_CODEC, update));
		assertEquals(
			ServerConfigRequestPayload.INSTANCE,
			TestBuffers.roundTrip(ServerConfigRequestPayload.STREAM_CODEC, ServerConfigRequestPayload.INSTANCE)
		);
	}
}
