package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.menu.WirelessTerminalOpenData;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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
		StorageHubOpenData original = new StorageHubOpenData(new BlockPos(12, 64, -30), UUID.randomUUID());
		StorageHubOpenData decoded = TestBuffers.roundTrip(StorageHubOpenData.STREAM_CODEC, original);
		assertEquals(original, decoded);

		WirelessTerminalOpenData terminal = new WirelessTerminalOpenData(UUID.randomUUID());
		assertEquals(terminal, TestBuffers.roundTrip(WirelessTerminalOpenData.STREAM_CODEC, terminal));

		WirelessAccessPointOpenData accessPoint = new WirelessAccessPointOpenData(UUID.randomUUID(), "Base Ops");
		assertEquals(accessPoint, TestBuffers.roundTrip(WirelessAccessPointOpenData.STREAM_CODEC, accessPoint));
		WirelessAccessPointOpenData unbound = new WirelessAccessPointOpenData(null, null);
		assertEquals(unbound, TestBuffers.roundTrip(WirelessAccessPointOpenData.STREAM_CODEC, unbound));
	}

	@Test
	void clientRequestPayloadsRoundTrip() {
		UUID network = UUID.randomUUID();
		StorageStateRequestPayload request = new StorageStateRequestPayload(network, 7, "stone", 2, 1, StorageSort.COUNT_DESC);
		assertEquals(request, TestBuffers.roundTrip(StorageStateRequestPayload.STREAM_CODEC, request));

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

		InstallDiskPayload install = new InstallDiskPayload(network, 19);
		assertEquals(install, TestBuffers.roundTrip(InstallDiskPayload.STREAM_CODEC, install));

		UUID removeDiskId = UUID.randomUUID();
		RemoveDiskPayload remove = new RemoveDiskPayload(network, removeDiskId, TakeMode.CURSOR);
		assertEquals(remove, TestBuffers.roundTrip(RemoveDiskPayload.STREAM_CODEC, remove));
		RemoveDiskPayload quickRemove = new RemoveDiskPayload(network, removeDiskId, TakeMode.QUICK_MOVE);
		assertEquals(quickRemove, TestBuffers.roundTrip(RemoveDiskPayload.STREAM_CODEC, quickRemove));

		FillRecipePayload fill = new FillRecipePayload(network, Identifier.fromNamespaceAndPath("minecraft", "stick"), false);
		assertEquals(fill, TestBuffers.roundTrip(FillRecipePayload.STREAM_CODEC, fill));
		FillRecipePayload fillMax = new FillRecipePayload(network, Identifier.fromNamespaceAndPath("minecraft", "gold_block"), true);
		assertEquals(fillMax, TestBuffers.roundTrip(FillRecipePayload.STREAM_CODEC, fillMax));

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
		NetworkNamesPayload names = new NetworkNamesPayload(List.of(
			new NetworkNamesPayload.NetworkNameEntry(network, "Field Team"),
			new NetworkNamesPayload.NetworkNameEntry(UUID.randomUUID(), "")
		));
		assertEquals(names, TestBuffers.roundTrip(NetworkNamesPayload.STREAM_CODEC, names));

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
	}

	@Test
	void serverPayloadsRoundTripWithNestedEntries() {
		UUID network = UUID.randomUUID();
		UUID diskId = UUID.randomUUID();
		StorageHubStatePayload state = new StorageHubStatePayload(
			network,
			4,
			"special",
			StorageSort.COUNT_DESC,
			1,
			2,
			3,
			46,
			1_234L,
			25_000L,
			true,
			List.of(new StorageHubStatePayload.GridEntry(namedStone(), 1_234L)),
			List.of(new StorageHubStatePayload.DiskBayEntry(19, diskId, diskStack(), 321, 5_000))
		);
		StorageHubStatePayload decoded = TestBuffers.roundTrip(StorageHubStatePayload.STREAM_CODEC, state);
		assertEquals(network, decoded.networkId());
		assertEquals(4, decoded.requestId());
		assertEquals("special", decoded.query());
		assertEquals(StorageSort.COUNT_DESC, decoded.sort());
		assertEquals(1, decoded.gridPage());
		assertEquals(2, decoded.diskPage());
		assertEquals(3, decoded.diskPages());
		assertEquals(46, decoded.totalEntries());
		assertEquals(1_234L, decoded.usedCapacity());
		assertEquals(25_000L, decoded.totalCapacity());
		assertTrue(decoded.canManageShares());
		assertEquals(1, decoded.entries().size());
		assertEquals(1_234L, decoded.entries().get(0).count());
		assertTrue(ItemStack.isSameItemSameComponents(namedStone(), decoded.entries().get(0).key()));
		assertEquals(1, decoded.diskEntries().size());
		StorageHubStatePayload.DiskBayEntry decodedDisk = decoded.diskEntries().get(0);
		assertEquals(19, decodedDisk.slot());
		assertEquals(diskId, decodedDisk.diskId());
		assertEquals(321, decodedDisk.stored());
		assertEquals(5_000, decodedDisk.capacity());
		assertTrue(ItemStack.isSameItemSameComponents(diskStack(), decodedDisk.stack()));

		for (StorageError error : StorageError.values()) {
			ActionResultPayload result = new ActionResultPayload(network, error == StorageError.NONE, error);
			assertEquals(result, TestBuffers.roundTrip(ActionResultPayload.STREAM_CODEC, result));
		}
	}

	@Test
	void oversizedQueryFailsDecode() {
		UUID network = UUID.randomUUID();
		ByteBuf raw = Unpooled.buffer();
		try {
			RegistryFriendlyByteBuf buffer = TestBuffers.wrap(raw);
			buffer.writeUUID(network);
			buffer.writeVarInt(1);
			buffer.writeUtf("a".repeat(StorageHubLimits.MAX_QUERY_LENGTH + 1), 32_767);
			buffer.writeVarInt(0);
			buffer.writeVarInt(0);
			buffer.writeVarInt(0);
			byte[] bytes = new byte[raw.readableBytes()];
			raw.getBytes(raw.readerIndex(), bytes);
			assertThrows(DecoderException.class, () -> TestBuffers.decode(StorageStateRequestPayload.STREAM_CODEC, bytes));
		} finally {
			raw.release();
		}
		StorageStateRequestPayload tooLong = new StorageStateRequestPayload(
			network,
			1,
			"a".repeat(StorageHubLimits.MAX_QUERY_LENGTH + 1),
			0,
			0,
			StorageSort.NAME_ASC
		);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(StorageStateRequestPayload.STREAM_CODEC, tooLong));
	}

	@Test
	void oversizedGridAndDiskListsFailDecode() {
		UUID network = UUID.randomUUID();
		byte[] gridTooLarge = statePrefix(network, 46, 0);
		assertThrows(DecoderException.class, () -> TestBuffers.decode(StorageHubStatePayload.STREAM_CODEC, gridTooLarge));
		byte[] diskTooLarge = statePrefix(network, 0, 19);
		assertThrows(DecoderException.class, () -> TestBuffers.decode(StorageHubStatePayload.STREAM_CODEC, diskTooLarge));

		List<StorageHubStatePayload.GridEntry> entries = new java.util.ArrayList<>();
		for (int i = 0; i < StorageHubLimits.GRID_PAGE_SIZE + 1; i++) {
			entries.add(new StorageHubStatePayload.GridEntry(new ItemStack(Items.STONE), 1L));
		}
		StorageHubStatePayload tooManyGrid = new StorageHubStatePayload(
			network, 1, "", StorageSort.NAME_ASC, 0, 0, 1, 46, 0L, 0L, false, entries, List.of()
		);
		assertThrows(EncoderException.class, () -> TestBuffers.encode(StorageHubStatePayload.STREAM_CODEC, tooManyGrid));
	}

	private static byte[] statePrefix(UUID network, int entryCount, int diskCount) {
		ByteBuf raw = Unpooled.buffer();
		try {
			RegistryFriendlyByteBuf buffer = TestBuffers.wrap(raw);
			buffer.writeUUID(network);
			buffer.writeVarInt(1);
			buffer.writeUtf("");
			buffer.writeVarInt(StorageSort.NAME_ASC.id());
			buffer.writeVarInt(0);
			buffer.writeVarInt(0);
			buffer.writeVarInt(0);
			buffer.writeVarInt(0);
			buffer.writeVarLong(0L);
			buffer.writeVarLong(0L);
			buffer.writeBoolean(false);
			buffer.writeVarInt(entryCount);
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
				UUID.randomUUID(), 1, "", 0, 0, sort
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
}
